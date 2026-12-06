package com.conetex.structure.avl.analysis;

import com.conetex.structure.avl.*;
import com.conetex.structure.avl.benchmark.AvlTreeValidator;
import com.conetex.structure.avl.test.ExecutorTestSupport;
import com.conetex.structure.avl.test.InstrumentedAvlTreeSupport;
import org.junit.jupiter.api.MethodOrderer;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;

import org.junit.jupiter.api.TestMethodOrder;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.AfterEach;

import java.lang.reflect.Field;
import java.util.*;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicLong;

import static com.conetex.structure.avl.AvlTreePrinter.printNodes;
import static org.junit.jupiter.api.Assertions.*;


/**
 * Test for repairWithWriteLocks under multithreading conditions.
 * <p>
 * Strategy:
 * 1. Build unbalanced tree with skipRepair=true (inserts without triggering repairs)
 * 2. Launch multiple threads that walk the tree and call repairWithWriteLocks on random nodes
 * 3. Verify no deadlocks occur and BST properties are maintained
 */
/*
TODO

rotateLeftLocked, rotateRightLocked, rotateLeftRightLocked, rotateRightLeftLocked in class Node.
Can you find the usages of these methods (rebalanceRightHeavyLocked, rebalanceLeftHeavyLocked, rebalanceAtLocked, repairWithWriteLocks) up to the initial caller insertWithWriteLocksRecursiveNew?
Looking at this call chain: are there rotation decisions that are based on height information taken from nodes that are not protected by a write lock?
Please answer as briefly as possible.
---
Yes, partially:
The immediate decision whether and which rotation is executed is based on write-locked nodes (current, left/right and their children).
After the rotation, however, rebalanceAtLocked() reads heights with
Math.max(heightOf(parent.left()), heightOf(parent.right()))
The uninvolved sibling node is not necessarily write-locked. This influences whether repairWithWriteLocks() continues upwards or stops.
So: rotation selection is protected; the continuation decision after a rotation is not fully protected.
===



A clever AI said: whether to continue must also depend on the parent - not only on "I already did something".
Thought again from my side ("I only take care of my own business; if everyone does that, everything is taken care of"):
by rotating, do I possibly skip balance needs of others?
 */
/**
 * Long-running analysis, skipped in a normal {@code mvn test}. It only runs with
 * {@code -Danalysis.rotation=true}. Direct invocation (repository root, PowerShell):
 *
 * <pre>
 * mvn -q test "-Dtest=AvlTreeConcurrencyRotationAnalyse" "-Danalysis.rotation=true"
 * </pre>
 *
 * <p>A single method: {@code "-Dtest=AvlTreeConcurrencyRotationAnalyse#methodName"}.
 * In an IDE run configuration add {@code -Danalysis.rotation=true} as VM option.</p>
 */
@EnabledIfSystemProperty(named = "analysis.rotation", matches = "true")
@TestMethodOrder(MethodOrderer.MethodName.class)
public class AvlTreeConcurrencyRotationAnalyse {

    public static final int NUM_OF_INSERTS = 20000;
    public static final int NUM_OF_THREADS = 124;
    public static final int NUM_OF_TRANCHES_MULTI = 4;

    public static final boolean PRINT_DEBUG_INFOS = false;

    /*
    big scenario
    public static final int NUM_OF_INSERTS = 2000000;
    public static final int NUM_OF_THREADS = 256;
    public static final int NUM_OF_TRANCHES_MULTI = 8;

    public static final boolean PRINT_DEBUG_INFOS = false;
    */

    @BeforeEach
    void setUp() {
        // Ensure global state is clean before each test
        InstrumentedAvlTreeSupport.setSkipRepair(false);
        InstrumentedAvlTreeSupport.resetRotationCounters();
    }

    @AfterEach
    void tearDown() {
        // Ensure global state is clean after each test
        InstrumentedAvlTreeSupport.setSkipRepair(false);
    }

    /**
     * Functional interface for node repair strategies.
     * Allows different repair implementations to be passed to systematic repair tests.
     */
    @FunctionalInterface
    interface NodeRepairStrategy {
        /**
         * Apply repair strategy to a single node.
         *
         * @param node The node to repair
         * @param tree The tree containing the node
         */
        void repairNode(AvlTree.Node<Integer, String> node,
                        AvlMap<Integer, String> tree);
    }

    /**
     * Repair strategy: Repair all nodes
     */
    static NodeRepairStrategy allNodesStrategy() {
        return (node, tree) -> InstrumentedAvlTreeSupport.TestMap.repairNodeForTest(node);
    }

    /**
     * Repair strategy: Repair only leaf nodes (nodes without children)
     */
    static NodeRepairStrategy leafNodesOnlyStrategy() {
        return (node, tree) -> {
            if (node.left() == null && node.right() == null) {
                InstrumentedAvlTreeSupport.TestMap.repairNodeForTest(node);
            }
        };
    }


    /**
     * Random node selector with height-based probability strategy.
     * <p>
     * Strategy:
     * - Starts at tree root
     * - At each node: only call repair if height==1 AND left==null AND right==null (true leaf)
     * - Otherwise: randomly descend left or right (coin toss)
     * - Guarantees repair only on true leaf nodes
     */

    static class RandomNodeSelector {
        private final Random random;
        private final double repairProbability;
        private int repairCallsCount = 0;
        private int nodesVisitedCount = 0;
        private StringBuilder debugLog = new StringBuilder();

        RandomNodeSelector(long seed, double repairProbability) {
            this.random = new Random(seed);
            this.repairProbability = repairProbability;
        }

        /**
         * Selects a random node and calls repairWithWriteLocks on it.
         */
        void selectAndRepair(InstrumentedAvlTreeSupport.TestMap<Integer, String> tree) {
            repairCallsCount = 0;
            nodesVisitedCount = 0;
            debugLog = new StringBuilder();

            AvlTree.AbstractNode<Integer, String> root = tree.getInternalRootForTest();
            if (root == null) {
                return; // Empty tree
            }

            traverseAndRepair(tree, root);
        }

        /**
         * Recursively traverses tree and eventually calls repairWithWriteLocks on a leaf node.
         * <p>
         * Strategy:
         * - If node has no children: 100% call repair
         * - Otherwise: 25% chance to call repair, 75% chance to descend to a child
         */
        private void traverseAndRepair(AvlMap<Integer, String> tree, AvlTree.AbstractNode<Integer, String> currentNode) {
            if (currentNode == null) {
                return;
            }

            nodesVisitedCount++;
            int nodeHeight = currentNode.height();
            AvlTree.AbstractNode<Integer, String> leftChild = currentNode.left();
            AvlTree.AbstractNode<Integer, String> rightChild = currentNode.right();

            debugLog.append("  Node visited: height=").append(nodeHeight)
                    .append(" left=").append(leftChild != null)
                    .append(" right=").append(rightChild != null).append("\n");

            // If this is a true leaf (no children): always repair
            if (leftChild == null && rightChild == null) {
                InstrumentedAvlTreeSupport.TestMap.repairNodeForTest(currentNode);
                repairCallsCount++;
                debugLog.append("    -> REPAIR called (leaf node 100%)\n");
            } else {
                // Non-leaf node: 25% chance repair, 75% chance descend
                double rng = random.nextDouble();
                if (rng < repairProbability) {
                    InstrumentedAvlTreeSupport.TestMap.repairNodeForTest(currentNode);
                    repairCallsCount++;
                    debugLog.append("    -> REPAIR called (" + repairProbability + "% prob)\n");
                } else {
                    // Descend to a child (75% prob)
                    boolean goLeft = random.nextBoolean();
                    AvlTree.AbstractNode<Integer, String> child = goLeft ? leftChild : rightChild;
                    if (child == null) {
                        child = goLeft ? rightChild : leftChild;
                    }
                    if (child != null) {
                        traverseAndRepair(tree, child);
                    }
                }
            }
        }

        int getRepairCallsCount() {
            return repairCallsCount;
        }

        int getNodesVisitedCount() {
            return nodesVisitedCount;
        }

        String getDebugLog() {
            return debugLog.toString();
        }
    }

    /**
     * Validates that BST properties are maintained (no sort errors).
     */
    static void validateBSTProperties(AvlMap<Integer, String> tree) {
        List<Integer> sortedKeys = new ArrayList<>();
        for (AvlTree.Entry<Integer, String> entry : tree) {
            sortedKeys.add(entry.key());
        }

        // Verify sorted
        for (int i = 1; i < sortedKeys.size(); i++) {
            assertTrue(sortedKeys.get(i - 1) < sortedKeys.get(i),
                    "BST violation: " + sortedKeys.get(i - 1) + " should be < " + sortedKeys.get(i));
        }
    }

    @Test
    void repairOnRandomNodes() throws InterruptedException {
        final int numInserts = 20000;
        final int numThreadsForRepair = 124;
        final int repairsPerThread = numInserts / numThreadsForRepair;
        final int maxNumOfIterations = 512;
        runParallelRepairOnRandomNodes(numInserts, numThreadsForRepair, repairsPerThread, maxNumOfIterations, true, 1, 0.25);
        runParallelRepairOnRandomNodes(numInserts, numThreadsForRepair, repairsPerThread, maxNumOfIterations, true, 1, 0.75);
    }

    @Test
    void repairOnRandomNodesInvalidHeights() throws InterruptedException {
        final int numInserts = 20000;
        final int numThreadsForRepair = 124;
        final int repairsPerThread = numInserts / numThreadsForRepair;
        final int maxNumOfIterations = 512;
        runParallelRepairOnRandomNodes(numInserts, numThreadsForRepair, repairsPerThread, maxNumOfIterations, false, 1, 0.25);
        runParallelRepairOnRandomNodes(numInserts, numThreadsForRepair, repairsPerThread, maxNumOfIterations, false, 1, 0.75);
    }

    void runParallelRepairOnRandomNodes(
            int numInserts,
            int numThreadsForRepair,
            int repairsPerThread,
            int maxNumOfIterations,
            boolean doCalculateHeights,
            long initialSeed,
            double repairProbability
    ) throws InterruptedException {

        System.out.println("\n=== Test: Unbalanced Tree with Concurrent Repairs! at max " + maxNumOfIterations + " times: run " + numThreadsForRepair + " threads (each repairing " + repairsPerThread + " random ~" + repairProbability*100 + "% parent-nodes / ~" + (1 -repairProbability)*100 + "% leaf-nodes) on a tree sized " + numInserts + " === ");


        final InstrumentedAvlTreeSupport.TestMap<Integer, String> tree = new InstrumentedAvlTreeSupport.TestMap<>();


        // Phase 1: Build unbalanced tree with skipRepair=true
        //System.out.println("Phase 1: Building unbalanced tree (skipRepair=true)...");
        List<Integer> keys = phase1(numInserts, tree, "tree", doCalculateHeights);
/*
        // Create random insertion order (shuffled keys)
        List<Integer> keys = new ArrayList<>();
        for (int i = 0; i < numInserts; i++) {
            keys.add(i);
        }
        Collections.shuffle(keys, new Random(42)); // Deterministic shuffle for reproducibility

        // Insert with skipRepair enabled
        AvlTree.Node.setSkipRepair(true);
        try {
            for (int key : keys) {
                tree.insertIntoTree(key, "value_" + key);
            }
            System.out.println("  Inserted " + numInserts + " items in random order without rebalancing");
        } finally {
            AvlTree.Node.setSkipRepair(false);
        }

        // Verify skipRepair flag is disabled
        assertFalse(AvlTree.Node.getSkipRepair(), "skipRepair flag must be FALSE before repair phase");
        System.out.println("  skipRepair flag verified: " + AvlTree.Node.getSkipRepair());

        // Verify tree is built
        int treeSize = 0;
        for (@SuppressWarnings("unused") AvlTree.Entry<Integer, String> entry : tree) {
            treeSize++;
        }
        assertEquals(numInserts, treeSize, "Expected " + numInserts + " items in tree");
        System.out.println("  Tree size verified: " + treeSize);

        // Recalculate heights for all nodes (since we skipped repair which normally does this)
        System.out.println("Recalculating node heights...");
        int heightsRecalculated = recalculateHeights(tree);
        System.out.println("  Heights recalculated for " + heightsRecalculated + " nodes");
*/
        // Phase 2-4: Iterate repair/validate/count-errors multiple times
        // Statistics collection for summary table
        List<IterationStats> iterationStats = new ArrayList<>();

        // Add initial pre-repair stats row (iteration = -1) using balance errors from tree after phase1

        AtomicInteger initialBalance = countBalanceErrors(tree);
        int initialErrorCount = initialBalance.get();
        iterationStats.add(new IterationStats(-1, 0, 0, 0, 0, initialErrorCount));

        System.out.println("\nPhase 2 (Launching " + numThreadsForRepair + " threads for concurrent repairs) + Phase 3 (Validating BST properties) + Phase 4 (Counting AVL balance errors) in a LOOP:");

        AtomicInteger balanceErrorCount = new AtomicInteger(-1);
        int balanceErrorCountInt = -1;
        for (int iteration = 0; iteration < maxNumOfIterations && balanceErrorCount.get() != 0; iteration++) {
            final int currentIteration = iteration;
            //System.out.println("\n=== ITERATION " + (iteration + 1) + "/" + maxNumOfIterations + " ===");

            // Phase 2: Concurrent repairs with random node selection
            //System.out.println("Phase 2: Launching " + numThreadsForRepair + " threads for concurrent repairs...");
            AtomicLong totalRepairCalls = new AtomicLong(0);
            AtomicInteger threadsCompleted = new AtomicInteger(0);

            // Reset rotation counters before phase 2
            InstrumentedAvlTreeSupport.resetRotationCounters();

            ExecutorService executor = Executors.newFixedThreadPool(numThreadsForRepair);

            List<java.util.concurrent.Future<?>> futures = new ArrayList<>();
            for (int t = 0; t < numThreadsForRepair; t++) {
                final int threadId = t;
                futures.add(executor.submit(() -> {
                    try {
                        long threadRepairCalls = 0;
                        for (int repair = 0; repair < repairsPerThread; repair++) {
                            RandomNodeSelector selector = new RandomNodeSelector(initialSeed + threadId * 1000L + repair + currentIteration * 100000L, repairProbability);
                            selector.selectAndRepair(tree);
                            long c = selector.getRepairCallsCount();
                            totalRepairCalls.addAndGet(c);
                            threadRepairCalls += c;
                        }
                        threadsCompleted.incrementAndGet();
                    } catch (Exception e) {
                        System.err.println("  Thread " + threadId + " error: " + e.getMessage());
                        e.printStackTrace();
                    }
                }));
            }

            // Wait for all futures with timeout to detect hangs
            executor.shutdown();
            boolean hadTimeout = false;
            for (java.util.concurrent.Future<?> f : futures) {
                try {
                    f.get(120, TimeUnit.SECONDS);
                } catch (java.util.concurrent.TimeoutException te) {
                    hadTimeout = true;
                    System.err.println("A worker future timed out - possible deadlock. Dumping thread stacks and cancelling remaining tasks.");
                    // Dump all thread stacks for debugging
                    Map<Thread, StackTraceElement[]> stacks = Thread.getAllStackTraces();
                    for (Map.Entry<Thread, StackTraceElement[]> entry : stacks.entrySet()) {
                        Thread th = entry.getKey();
                        System.err.println("--- Thread: " + th.getName() + " (id=" + th.getId() + ") state=" + th.getState());
                        for (StackTraceElement ste : entry.getValue()) {
                            System.err.println("    at " + ste.toString());
                        }
                    }
                    executor.shutdownNow();
                    break;
                } catch (Exception e) {
                    System.err.println("Worker future failed: " + e.getMessage());
                }
            }
            boolean finished = ExecutorTestSupport.shutdownAndAwaitTermination(
                    executor, hadTimeout ? 0 : 120, TimeUnit.SECONDS);
            assertTrue(finished, "Repair workers remain active after cancellation; tree will not be validated");
            assertFalse(hadTimeout, "Test timed out - possible deadlock!");

            //System.out.println("  Threads completed: " + threadsCompleted.get() + "/" + numThreadsForRepair);
            //System.out.println("  Total repair calls: " + totalRepairCalls.get());

            // Log rotation statistics from Phase 2
            //System.out.println("  Rotation statistics:");
            //System.out.println("    rotateLeftLocked: " + InstrumentedAvlTreeSupport.getRotateLeftLockedCount());
            //System.out.println("    rotateRightLocked: " + InstrumentedAvlTreeSupport.getRotateRightLockedCount());
            //System.out.println("    rotateLeftRightLocked: " + InstrumentedAvlTreeSupport.getRotateLeftRightLockedCount());
            //System.out.println("    rotateRightLeftLocked: " + InstrumentedAvlTreeSupport.getRotateRightLeftLockedCount());

            // Phase 3: Verify BST properties after all repairs
            //System.out.println("Phase 3: Validating BST properties...");
            validateBSTProperties(tree);
            //System.out.println("  BST validation passed - no sort errors!");

            // Phase 4: Count balance errors via validateNodeCountingErrors
            //System.out.println("Phase 4: Counting AVL balance errors...");
            int balanceErrorCountBeforeInt = balanceErrorCountInt;
            balanceErrorCount = countBalanceErrors(tree);
            balanceErrorCountInt = balanceErrorCount.get();
            System.out.println("iteration " + (iteration + 1) + "/" + maxNumOfIterations + ":  Balance errors found: " + balanceErrorCountInt);
            if (balanceErrorCountBeforeInt < balanceErrorCountInt && balanceErrorCountBeforeInt >= 0) {
                System.err.println("iteration " + (iteration + 1) + "/" + maxNumOfIterations + ":  Balance errors found: " + balanceErrorCountInt + ". that is more than before " + balanceErrorCountBeforeInt);
            }

            // Collect iteration statistics
            iterationStats.add(new IterationStats(
                    iteration + 1,
                    InstrumentedAvlTreeSupport.getRotateLeftLockedCount(),
                    InstrumentedAvlTreeSupport.getRotateRightLockedCount(),
                    InstrumentedAvlTreeSupport.getRotateLeftRightLockedCount(),
                    InstrumentedAvlTreeSupport.getRotateRightLeftLockedCount(),
                    balanceErrorCount.get()
            ));
        }

        // Print summary statistics in table format
        printStatisticsTable(iterationStats);

        //System.out.println("=== Test PASSED ===\n");
    }

    public static AtomicInteger countBalanceErrors(InstrumentedAvlTreeSupport.TestMap<Integer, String> tree) {
        return countBalanceErrors(tree, false);
    }

    private static AtomicInteger countBalanceErrors(InstrumentedAvlTreeSupport.TestMap<Integer, String> tree, boolean printErrors) {
        AtomicInteger balanceErrorCount;
        balanceErrorCount = new AtomicInteger(0);
        AvlTree.AbstractNode<Integer, String> root = tree.getInternalRootForTest();
        if (root != null) {
            AvlTreeValidator.validateNodeCountingErrors(root, null, null, false, balanceErrorCount, printErrors);
        }
        return balanceErrorCount;
    }

    @Test
    void repairOnAllNodesMaxParallel() throws InterruptedException {
        runSystematicRepairTest(
                (node, tree) -> InstrumentedAvlTreeSupport.TestMap.repairNodeForTest(node)
                , NUM_OF_INSERTS, NUM_OF_THREADS, 1, "All Nodes", true);
    }

    @Test
    void repairOnAllNodesParallelInMultiTranches() throws InterruptedException {
        runSystematicRepairTest(
                (node, tree) -> InstrumentedAvlTreeSupport.TestMap.repairNodeForTest(node)
                , NUM_OF_INSERTS, NUM_OF_THREADS, NUM_OF_TRANCHES_MULTI, "All Nodes", true);
    }

    @Test
    void tmpSuitRepair1by1() throws InterruptedException {
        //repairOnOnlyChildLeafs1by1();
        //repairOnOnlyChildLeafs1by1InvalidHeights();

        //repairOnLeafs1by1();
        //repairOnLeafs1by1InvalidHeights();

        //repairOnAllNodes1by1();
        //repairOnAllNodes1by1InvalidHeights();
    }

    @Test
    void repairOnAllNodes1by1() throws InterruptedException {
        runSystematicRepairTest(
                (node, tree) -> InstrumentedAvlTreeSupport.TestMap.repairNodeForTest(node)
                , NUM_OF_INSERTS, NUM_OF_THREADS, NUM_OF_THREADS, "All Nodes", true);
    }

    @Test
    void repairOnAllNodesMaxParallelInvalidHeights() throws InterruptedException {
        runSystematicRepairTest(
                (node, tree) -> InstrumentedAvlTreeSupport.TestMap.repairNodeForTest(node)
                , NUM_OF_INSERTS, NUM_OF_THREADS, 1, "All Nodes", false);
    }

    @Test
    void repairOnAllNodesParallelInMultiTranchesInvalidHeights() throws InterruptedException {
        runSystematicRepairTest(
                (node, tree) -> InstrumentedAvlTreeSupport.TestMap.repairNodeForTest(node)
                , NUM_OF_INSERTS, NUM_OF_THREADS, NUM_OF_TRANCHES_MULTI, "All Nodes", false);
    }

    @Test
    void repairOnAllNodes1by1InvalidHeights() throws InterruptedException {
        runSystematicRepairTest(
                (node, tree) -> InstrumentedAvlTreeSupport.TestMap.repairNodeForTest(node)
                , NUM_OF_INSERTS, NUM_OF_THREADS, NUM_OF_THREADS, "All Nodes", false);
    }

    @Test
    void repairOnLeafsMaxParallel() throws InterruptedException {
        runSystematicRepairTest(
                (node, tree) -> {
                    if (node.left() == null && node.right() == null) {
                        InstrumentedAvlTreeSupport.TestMap.repairNodeForTest(node);
                    }
                }
                , NUM_OF_INSERTS, NUM_OF_THREADS, 1, "Leaf Nodes Only", true);
    }

    @Test
    void repairOnLeafsParallelInMultiTranches() throws InterruptedException {
        runSystematicRepairTest(
                (node, tree) -> {
                    if (node.left() == null && node.right() == null) {
                        InstrumentedAvlTreeSupport.TestMap.repairNodeForTest(node);
                    }
                }
                , NUM_OF_INSERTS, NUM_OF_THREADS, NUM_OF_TRANCHES_MULTI, "Leaf Nodes Only", true);
    }

    @Test
    void repairOnLeafs1by1() throws InterruptedException {
        runSystematicRepairTest(
                (node, tree) -> {
                    if (node.left() == null && node.right() == null) {
                        InstrumentedAvlTreeSupport.TestMap.repairNodeForTest(node);
                    }
                }
                , NUM_OF_INSERTS, NUM_OF_THREADS, NUM_OF_THREADS, "Leaf Nodes Only", true);
    }

    @Test
    void repairOnLeafsMaxParallelInvalidHeights() throws InterruptedException {
        runSystematicRepairTest(
                (node, tree) -> {
                    if (node.left() == null && node.right() == null) {
                        InstrumentedAvlTreeSupport.TestMap.repairNodeForTest(node);
                    }
                }
                , NUM_OF_INSERTS, NUM_OF_THREADS, 1, "Leaf Nodes Only", false);
    }

    @Test
    void repairOnLeafsParallelInMultiTranchesInvalidHeights() throws InterruptedException {
        runSystematicRepairTest(
                (node, tree) -> {
                    if (node.left() == null && node.right() == null) {
                        InstrumentedAvlTreeSupport.TestMap.repairNodeForTest(node);
                    }
                }
                , NUM_OF_INSERTS, NUM_OF_THREADS, NUM_OF_TRANCHES_MULTI, "Leaf Nodes Only", false);
    }

    @Test
    void repairOnLeafs1by1InvalidHeights() throws InterruptedException {
        runSystematicRepairTest(
                (node, tree) -> {
                    if (node.left() == null && node.right() == null) {
                        InstrumentedAvlTreeSupport.TestMap.repairNodeForTest(node);
                    }
                }
                , NUM_OF_INSERTS, NUM_OF_THREADS, NUM_OF_THREADS, "Leaf Nodes Only", false);
    }

    @Test
    void repairOnOnlyChildLeafsMaxParallel() throws InterruptedException {
        runSystematicRepairTest(
                (node, tree) -> {
                    if (node.left == null && node.right == null) {
                        if (node.parent.left() == null || node.parent.right() == null) {
                            InstrumentedAvlTreeSupport.TestMap.repairNodeForTest(node);
                        }
                    }
                }
                , NUM_OF_INSERTS, NUM_OF_THREADS, 1, "Only Child Leaf Nodes Only", true);
    }

    @Test
    void repairOnOnlyChildLeafsParallelInMultiTranches() throws InterruptedException {
        runSystematicRepairTest(
                (node, tree) -> {
                    if (node.left == null && node.right == null) {
                        if (node.parent.left() == null || node.parent.right() == null) {
                            InstrumentedAvlTreeSupport.TestMap.repairNodeForTest(node);
                        }
                    }
                }
                , NUM_OF_INSERTS, NUM_OF_THREADS, NUM_OF_TRANCHES_MULTI, "Only Child Leaf Nodes Only", true);
    }

    @Test
    void repairOnOnlyChildLeafs1by1() throws InterruptedException {
        runSystematicRepairTest(
                (node, tree) -> {
                    if (node.left == null && node.right == null) {
                        if (node.parent.left() == null || node.parent.right() == null) {
                            InstrumentedAvlTreeSupport.TestMap.repairNodeForTest(node);
                        }
                    }
                }
                , NUM_OF_INSERTS, NUM_OF_THREADS, NUM_OF_THREADS, "Only Child Leaf Nodes Only", true);
    }

    @Test
    void repairOnOnlyChildLeafsMaxParallelInvalidHeights() throws InterruptedException {
        runSystematicRepairTest(
                (node, tree) -> {
                    if (node.left == null && node.right == null) {
                        if (node.parent.left() == null || node.parent.right() == null) {
                            InstrumentedAvlTreeSupport.TestMap.repairNodeForTest(node);
                        }
                    }
                }
                , NUM_OF_INSERTS, NUM_OF_THREADS, 1, "Only Child Leaf Nodes Only", false);
    }

    @Test
    void repairOnOnlyChildLeafsParallelInMultiTranchesInvalidHeights() throws InterruptedException {
        runSystematicRepairTest(
                (node, tree) -> {
                    if (node.left == null && node.right == null) {
                        if (node.parent.left() == null || node.parent.right() == null) {
                            InstrumentedAvlTreeSupport.TestMap.repairNodeForTest(node);
                        }
                    }
                }
                , NUM_OF_INSERTS, NUM_OF_THREADS, NUM_OF_TRANCHES_MULTI, "Only Child Leaf Nodes Only", false);
    }

    @Test
    void repairOnOnlyChildLeafs1by1InvalidHeights() throws InterruptedException {
        runSystematicRepairTest(
                (node, tree) -> {
                    if (node.left == null && node.right == null) {
                        if (node.parent.left() == null || node.parent.right() == null) {
                            InstrumentedAvlTreeSupport.TestMap.repairNodeForTest(node);
                        }
                    }
                }
                , NUM_OF_INSERTS, NUM_OF_THREADS, NUM_OF_THREADS, "Only Child Leaf Nodes Only", false);
    }

    /**
     * Generic systematic repair test that can be configured with different repair strategies.
     *
     * @param strategy     The repair strategy to apply to nodes
     * @param numInserts   Number of items to insert into the tree
     * @param numThreads   Number of threads to use for repairs
     * @param strategyName Description of the strategy for logging
     * @throws InterruptedException if thread operations fail
     */
    private void runSystematicRepairTest(NodeRepairStrategy strategy, int numInserts,
                                         int numThreads, int trancheCount, String strategyName, boolean doCalculateHeights) throws InterruptedException {
        System.out.println("\n=== Test: Systematic Repair (" + strategyName + ", " + numThreads + " threads in " + trancheCount + " tranches) on tree size " + numInserts + " === ");

        final InstrumentedAvlTreeSupport.TestMap<Integer, String> tree = new InstrumentedAvlTreeSupport.TestMap<>();

        List<Integer> keys = phase1(numInserts, tree, "tree", doCalculateHeights);

        // Phase 1b: Distribute keys fairly among threads and create node lists
        System.out.println("  Distributing keys to threads and creating node lists...");
        List<List<AvlTree.Node<Integer, String>>> nodeListsPerThread = new ArrayList<>();

        for (int t = 0; t < numThreads; t++) {
            nodeListsPerThread.add(new ArrayList<>());
        }

        // Distribute keys round-robin to threads
        for (int i = 0; i < keys.size(); i++) {
            int threadIndex = i % numThreads;
            Integer key = keys.get(i);
            int keyint = key.intValue();
            AvlTree.Node<Integer, String> node = findNodeByKeyInTree(tree, key);
            if(PRINT_DEBUG_INFOS) {
                if (keyint < 156364 && keyint > 156344) {
                    System.out.println("small example 1  key " + key + " is in tranche " + threadIndex + " at " + nodeListsPerThread.get(threadIndex).size());
                }
                if (keyint < 363 && keyint > 344) {
                    System.out.println("small example 2  key " + key + " is in tranche " + threadIndex + " at " + nodeListsPerThread.get(threadIndex).size());
                }
                if (keyint == 351) {
                    System.out.println(printNodes(node.parent, 9, "", "A", n -> String.valueOf(n.key) + "|" + n.height));
                }
            }
            if (node != null) {
                nodeListsPerThread.get(threadIndex).add(node);
            } else {
                System.err.println("  key " + key + " not found");
            }
        }

        // Verify distribution
        int totalNodesDistributed = 0;
        for (int t = 0; t < numThreads; t++) {
            int nodesForThread = nodeListsPerThread.get(t).size();
            totalNodesDistributed += nodesForThread;
        }
        assertEquals(numInserts, totalNodesDistributed, "All nodes should be distributed");

        // Count initial balance errors BEFORE repairs
        //System.out.println("\nCounting initial balance errors (before repairs)...");


        AtomicInteger balanceAfter = countBalanceErrors(tree);
        int balanceAfterCount = balanceAfter.get();

        //AtomicInteger initialBalanceErrors = countBalanceErrors(tree);
        //int initialErrorCount = initialBalanceErrors.get();
        //System.out.println("  Initial balance errors: " + initialErrorCount);

        // Prepare iteration stats list (will hold initial and per-tranche rows)
        List<IterationStats> iterationStats = new ArrayList<>();
        iterationStats.add(new IterationStats(-1, 0, 0, 0, 0, balanceAfterCount));


        // Determine tranche sizing
        if (trancheCount <= 0) {
            trancheCount = 1;
        }
        final int trancheSize = (numThreads + trancheCount - 1) / trancheCount; // ceil division

        //System.out.println("\nPhase 2: Launching repairs in " + trancheCount + " tranches (" + numThreads + " threads total) for strategy: " + strategyName);
        //Phase 2 (Launching 124 threads for concurrent repairs) + Phase 3 (Validating BST properties) + Phase 4 (Counting AVL balance errors) in a LOOP:
        System.out.println("\nPhase 2 (Launching " + numThreads + " threads for concurrent repairs) + Phase 3 (Validating BST properties) + Phase 4 (Counting AVL balance errors) in " + trancheCount + " TRANCHES:");


        //for (int trancheIndex = trancheCount - 1; trancheIndex > -1; trancheIndex--) {
        for (int trancheIndex = 0; trancheIndex < trancheCount; trancheIndex++) {

            // Reset rotation counters once before tranches (cumulative rotation counts)
            InstrumentedAvlTreeSupport.resetRotationCounters();

            int start = trancheIndex * trancheSize;
            if (start >= numThreads) break; // no more threads to schedule
            int end = Math.min(start + trancheSize, numThreads);

            //System.out.println("  Starting tranche " + trancheIndex + " (threads " + start + ".." + (end - 1) + ")...");

            ExecutorService trancheExecutor = Executors.newFixedThreadPool(Math.max(1, end - start));
            List<java.util.concurrent.Future<?>> trancheFutures = new ArrayList<>();

            //for (int t = end - 1; t >= start; t--) {
            for (int t = start; t < end; t++) {
                final int threadId = t;
                final List<AvlTree.Node<Integer, String>> nodesToRepair = nodeListsPerThread.get(t);
                trancheFutures.add(trancheExecutor.submit(() -> {
                    try {
                        for (AvlTree.Node<Integer, String> node : nodesToRepair) {
                            strategy.repairNode(node, tree);
                        }
                    } catch (Exception e) {
                        System.err.println("  Thread " + threadId + " error: " + e.getMessage());
                        e.printStackTrace();
                    }
                }));
            }

            trancheExecutor.shutdown();
            boolean trancheHadTimeout = false;
            for (java.util.concurrent.Future<?> f : trancheFutures) {
                try {
                    f.get(120, TimeUnit.SECONDS);
                } catch (java.util.concurrent.TimeoutException te) {
                    trancheHadTimeout = true;
                    System.err.println("A worker future in tranche timed out - possible deadlock.");
                    trancheExecutor.shutdownNow();
                    break;
                } catch (Exception e) {
                    System.err.println("Worker future failed: " + e.getMessage());
                }
            }
            boolean trancheFinished = ExecutorTestSupport.shutdownAndAwaitTermination(
                    trancheExecutor, trancheHadTimeout ? 0 : 120, TimeUnit.SECONDS);
            assertTrue(trancheFinished, "Tranche workers remain active after cancellation; tree will not be validated");
            assertFalse(trancheHadTimeout, "Test timed out - possible deadlock in tranche!");

            // After tranche finished: validate and count balance errors
            validateBSTProperties(tree);
            int balanceErrorCountBeforeInt = balanceAfterCount;
            balanceAfter = countBalanceErrors(tree);
            balanceAfterCount = balanceAfter.get();
            System.out.print("  Tranche " + trancheIndex + " (threads " + start + ".." + (end - 1) + "): ");
            System.out.print("BST properties validated.");
            System.out.println(" after tranche " + trancheIndex + ": Balance errors found: " + balanceAfterCount);
            if (balanceErrorCountBeforeInt < balanceAfterCount && balanceErrorCountBeforeInt >= 0) {
                System.err.println("  after tranche " + trancheIndex + ": Balance errors found: " + balanceAfterCount + ". that is more than before " + balanceErrorCountBeforeInt);
            }

            // Read rotation counters (cumulative)
            int rotL = InstrumentedAvlTreeSupport.getRotateLeftLockedCount();
            int rotR = InstrumentedAvlTreeSupport.getRotateRightLockedCount();
            int rotLR = InstrumentedAvlTreeSupport.getRotateLeftRightLockedCount();
            int rotRL = InstrumentedAvlTreeSupport.getRotateRightLeftLockedCount();

            iterationStats.add(new IterationStats(trancheIndex, rotL, rotR, rotLR, rotRL, balanceAfterCount));
        }

        // just for debugging
        countBalanceErrors(tree, PRINT_DEBUG_INFOS);

        // Print unified statistics table (includes Delta column)
        printStatisticsTable(iterationStats);

        //System.out.println("=== Test PASSED ===\n");
    }

    private static List<Integer> phase1(int numInserts, InstrumentedAvlTreeSupport.TestMap<Integer, String> tree, String treeName, boolean doCalculateHeights) {
        // Phase 1: Build unbalanced tree with skipRepair=true
        System.out.println("Phase 1: Building unbalanced " + treeName + " (skipRepair=true, doCalculateHeights=" + doCalculateHeights + ")...");

        // Create random insertion order (shuffled keys)
        List<Integer> keys = new ArrayList<>();
        for (int i = 0; i < numInserts; i++) {
            keys.add(i);
        }
        Collections.shuffle(keys, new Random(42)); // Deterministic shuffle for reproducibility

        // Insert with skipRepair enabled
        InstrumentedAvlTreeSupport.setSkipRepair(true);
        try {
            for (int key : keys) {
                tree.insertIntoTree(key, "value_" + key);
            }
        } finally {
            InstrumentedAvlTreeSupport.setSkipRepair(false);
        }

        // Verify skipRepair flag is disabled
        assertFalse(InstrumentedAvlTreeSupport.getSkipRepair(), "skipRepair flag must be FALSE before repair phase");

        // Verify tree is built
        int treeSize = 0;
        for (@SuppressWarnings("unused") AvlTree.Entry<Integer, String> entry : tree) {
            treeSize++;
        }
        assertEquals(numInserts, treeSize, "Expected " + numInserts + " items in tree");
        System.out.print("  Inserted " + numInserts + " items in random order without rebalancing");
        System.out.println("  Tree size verified: " + treeSize);

        // Recalculate heights for all nodes
        if (doCalculateHeights) {
            int heightsRecalculated = recalculateHeights(tree);
            System.out.print("  optional: Recalculating node heights...");
            System.out.println("  Heights recalculated for " + heightsRecalculated + " nodes");
        } else {
            System.out.print("  optional: SKIPPED Recalculating node heights...");
            System.out.println("  NO Heights recalculated. SO BALANCE ERRORS MIGHT BE 'JUST' WRONG HEIGHT INFOS");
        }
        AtomicInteger balanceErrorCount = countBalanceErrors(tree);
        int finalBalanceErrors = balanceErrorCount.get();
        System.out.println("  initial:  Balance errors found: " + balanceErrorCount.get());


        return keys;
    }

    public static class IterationStats {
        int iteration;
        int rotateLeft;
        int rotateRight;
        int rotateLeftRight;
        int rotateRightLeft;
        int balanceErrors;

        public IterationStats(int iteration, int rotateLeft, int rotateRight,
                       int rotateLeftRight, int rotateRightLeft, int balanceErrors) {
            this.iteration = iteration;
            this.rotateLeft = rotateLeft;
            this.rotateRight = rotateRight;
            this.rotateLeftRight = rotateLeftRight;
            this.rotateRightLeft = rotateRightLeft;
            this.balanceErrors = balanceErrors;
        }
    }

    /**
     * Recalculates heights for all nodes in the tree.
     * This is normally done during repair, but since we skip repair during insertion,
     * we need to recalculate heights before repair testing begins.
     */
    private static int recalculateHeights(InstrumentedAvlTreeSupport.TestMap<Integer, String> tree) {
        AvlTree.AbstractNode<Integer, String> root = tree.getInternalRootForTest();
        if (root == null) {
            return 0;
        }
        AtomicInteger counter = new AtomicInteger(0);
        recalculateHeightsRecursive(root, counter);
        return counter.get();
    }

    /**
     * Recursively recalculates heights bottom-up.
     */
    private static int recalculateHeightsRecursive(AvlTree.AbstractNode<Integer, String> node, AtomicInteger counter) {
        if (node == null) {
            return 0;
        }

        AvlTree.AbstractNode<Integer, String> left = node.left();
        AvlTree.AbstractNode<Integer, String> right = node.right();

        int leftHeight = recalculateHeightsRecursive(left, counter);
        int rightHeight = recalculateHeightsRecursive(right, counter);

        int newHeight = 1 + Math.max(leftHeight, rightHeight);

        // AvlSet height
        if (node instanceof InstrumentedAvlTreeSupport.TestNode<?, ?> testNode) {
            testNode.setHeightForTest(newHeight);
        } else if (node instanceof InstrumentedAvlTreeSupport.TestRootSentinel<?, ?> testRootSentinel) {
            testRootSentinel.setHeightForTest(newHeight);
        } else {
            throw new IllegalStateException(
                    "Expected instrumented AVL node, got " + node.getClass().getName());
        }
        /*try {
            Field heightField = node.getClass().getDeclaredField("height");
            heightField.setAccessible(true);
            heightField.setInt(node, newHeight);
        } catch (NoSuchFieldException | IllegalAccessException e) {
            System.err.println("Failed to set height via reflection: " + e.getMessage());
        }*/
        counter.incrementAndGet();

        return newHeight;
    }

    /**
     * Prints statistics table for all iterations in tabular format.
     * Shows every 10th iteration for readability.
     */
    public static void printStatisticsTable(List<IterationStats> stats) {
        if (stats.isEmpty()) {
            return;
        }

        System.out.println("\n___________________________________________________ STATISTICS ___________________________________________________");
        System.out.println(String.format("%-7s | %-12s | %-12s | %-12s | %-12s | %-12s | %-12s | %-12s",
                "Iter/Tr", "RotL", "RotR", "RotLR", "RotRL", "RotSum", "BalErr", "BalErrDelta"));
        System.out.println("--------|--------------|--------------|--------------|--------------|--------------|--------------|---------------");

        Integer lastPrintedBalanceErrors = null;
        for (int i = 0; i < stats.size(); i++) {
            IterationStats stat = stats.get(i);
            int totalRotations = stat.rotateLeft + stat.rotateRight + stat.rotateLeftRight + stat.rotateRightLeft;
            boolean hasRotations = totalRotations > 0;
            boolean balanceErrorChanged = (lastPrintedBalanceErrors == null) || (lastPrintedBalanceErrors.intValue() != stat.balanceErrors);

            // Print row if rotations occurred OR balance errors changed
            if (hasRotations || balanceErrorChanged) {
                String deltaStr;
                if (lastPrintedBalanceErrors == null) {
                    deltaStr = "-";
                } else {
                    int delta = stat.balanceErrors - lastPrintedBalanceErrors.intValue();
                    deltaStr = String.valueOf(delta);
                }

                System.out.println(String.format("%-7s | %-12s | %-12s | %-12s | %-12s | %-12s | %-12s | %-12s",
                        stat.iteration,
                        stat.rotateLeft,
                        stat.rotateRight,
                        stat.rotateLeftRight,
                        stat.rotateRightLeft,
                        totalRotations,
                        stat.balanceErrors,
                        deltaStr));

                lastPrintedBalanceErrors = Integer.valueOf(stat.balanceErrors);
            }
        }

        // Print footer with totals and overall delta (final - initial)
        int totalRotL = stats.stream().mapToInt(s -> s.rotateLeft).sum();
        int totalRotR = stats.stream().mapToInt(s -> s.rotateRight).sum();
        int totalRotLR = stats.stream().mapToInt(s -> s.rotateLeftRight).sum();
        int totalRotRL = stats.stream().mapToInt(s -> s.rotateRightLeft).sum();
        int totalRotations = totalRotL + totalRotR + totalRotLR + totalRotRL;
        int initialBalanceErrors = stats.isEmpty() ? 0 : stats.get(0).balanceErrors;
        int finalBalanceErrors = stats.isEmpty() ? 0 : stats.get(stats.size() - 1).balanceErrors;
        int totalDelta = finalBalanceErrors - initialBalanceErrors;

        System.out.println("--------|--------------|--------------|--------------|--------------|--------------|--------------|---------------");
        System.out.println(String.format("%-7s | %-12s | %-12s | %-12s | %-12s | %-12s | %-12s | %-12s",
                "TOTAL",
                totalRotL,
                totalRotR,
                totalRotLR,
                totalRotRL,
                totalRotations,
                finalBalanceErrors,
                totalDelta));
        System.out.println("Legend: Iter/Tr=Iteration/Tranche, RotL/R/LR/RL=Rotation counts, BalErr=Balance errors, BalErrDelta=BalErr change vs last printed");
        System.out.println("Note: Rows shown only if rotations occurred or balance errors changed");
        System.out.println();
    }

    /**
     * Finds and returns the Node with the given key in the tree.
     * Similar to tree lookup but returns the Node itself instead of the value.
     */
    private static AvlTree.Node<Integer, String> findNodeByKeyInTree(
            InstrumentedAvlTreeSupport.TestMap<Integer, String> tree, Integer key) {
        AvlTree.Node<Integer, String> current = tree.getInternalRootForTest();

        while (current != null && !current.isOverRoot()) {
            int cmp = key.compareTo(current.key());
            if (cmp < 0) {
                current = current.left;
            } else if (cmp > 0) {
                current = current.right;
            } else {
                return current; // Found the key
            }
        }

        return null; // Key not found
    }

    /*
key	tranche	at
156346	1	5000
156361	9	7256
156363	10	7084
156362	13	1505
156360	22	1998
156350	23	7806
156345	26	3880
156349	28	6683
156354	29	6531
156347	54	3304
156351	133	4323
156355	143	5615
156359	147	2555
156358	152	6110
156356	171	1751
156352	179	1779
156357	189	3458
156353	197	7378
156348	230	6840

    *
     */
    @Test
    void smallExample1() throws InterruptedException, NoSuchFieldException, IllegalAccessException {

        // Get reference to DEBUG_ROTATE field and save original value
        Field debugField = InstrumentedAvlTreeSupport.class.getDeclaredField("DEBUG_ROTATE");
        debugField.setAccessible(true);
        boolean originalDebug = debugField.getBoolean(null);

        try {
            // Enable debug mode for this test
            debugField.setBoolean(null, true);

            AvlMap<Integer, String> map = new AvlMap<>();
            Field rootField = AvlTree.AbstractTree.class.getDeclaredField("rootSentinel");
            rootField.setAccessible(true);
            AvlTree.RootSentinel<Integer, String> rootSentinel = (AvlTree.RootSentinel<Integer, String>) rootField.get(map);
            rootSentinel.right                                        = new AvlTree.MapNode<>(rootSentinel                                      , null, 44, "44", null, 8); AvlTree.Node<Integer, String> n99 = rootSentinel.right                                       ;
            rootSentinel.right.right                                  = new AvlTree.MapNode<>(rootSentinel.right                                , null, 62, "62", null, 7); AvlTree.Node<Integer, String> n4  = rootSentinel.right.right                                 ;
            rootSentinel.right.right.left                             = new AvlTree.MapNode<>(rootSentinel.right.right                          , null, 56, "56", null, 6); AvlTree.Node<Integer, String> n15 = rootSentinel.right.right.left                            ;
            rootSentinel.right.right.left.left                        = new AvlTree.MapNode<>(rootSentinel.right.right.left                     , null, 52, "52", null, 5); AvlTree.Node<Integer, String> n16 = rootSentinel.right.right.left.left                       ;
            rootSentinel.right.right.left.left.left                   = new AvlTree.MapNode<>(rootSentinel.right.right.left.left                , null, 47, "47", null, 4); AvlTree.Node<Integer, String> n10 = rootSentinel.right.right.left.left.left                  ;
            rootSentinel.right.right.left.left.left.left              = new AvlTree.MapNode<>(rootSentinel.right.right.left.left.left           , null, 45, "45", null, 2); AvlTree.Node<Integer, String> n7  = rootSentinel.right.right.left.left.left.left             ;
            rootSentinel.right.right.left.left.left.left.right        = new AvlTree.MapNode<>(rootSentinel.right.right.left.left.left.left      , null, 46, "46", null, 1); AvlTree.Node<Integer, String> n1  = rootSentinel.right.right.left.left.left.left.right       ;
            rootSentinel.right.right.left.left.left.right             = new AvlTree.MapNode<>(rootSentinel.right.right.left.left.left           , null, 51, "51", null, 3); AvlTree.Node<Integer, String> n11 = rootSentinel.right.right.left.left.left.right            ;
            rootSentinel.right.right.left.left.left.right.left        = new AvlTree.MapNode<>(rootSentinel.right.right.left.left.left.right     , null, 49, "49", null, 2); AvlTree.Node<Integer, String> n8  = rootSentinel.right.right.left.left.left.right.left       ;
            rootSentinel.right.right.left.left.left.right.left.left   = new AvlTree.MapNode<>(rootSentinel.right.right.left.left.left.right.left, null, 48, "48", null, 1); AvlTree.Node<Integer, String> n19 = rootSentinel.right.right.left.left.left.right.left.left  ;
            rootSentinel.right.right.left.left.left.right.left.right  = new AvlTree.MapNode<>(rootSentinel.right.right.left.left.left.right.left, null, 50, "50", null, 1); AvlTree.Node<Integer, String> n6  = rootSentinel.right.right.left.left.left.right.left.right ;
            rootSentinel.right.right.left.left.right                  = new AvlTree.MapNode<>(rootSentinel.right.right.left.left                , null, 55, "55", null, 3); AvlTree.Node<Integer, String> n12 = rootSentinel.right.right.left.left.right                 ;
            rootSentinel.right.right.left.left.right.left             = new AvlTree.MapNode<>(rootSentinel.right.right.left.left.right          , null, 54, "54", null, 2); AvlTree.Node<Integer, String> n9  = rootSentinel.right.right.left.left.right.left            ;
            rootSentinel.right.right.left.left.right.left.left        = new AvlTree.MapNode<>(rootSentinel.right.right.left.left.right.left     , null, 53, "53", null, 1); AvlTree.Node<Integer, String> n18 = rootSentinel.right.right.left.left.right.left.left       ;
            rootSentinel.right.right.left.right                       = new AvlTree.MapNode<>(rootSentinel.right.right.left                     , null, 60, "60", null, 4); AvlTree.Node<Integer, String> n5  = rootSentinel.right.right.left.right                      ;
            rootSentinel.right.right.left.right.left                  = new AvlTree.MapNode<>(rootSentinel.right.right.left.right               , null, 59, "59", null, 3); AvlTree.Node<Integer, String> n13 = rootSentinel.right.right.left.right.left                 ;
            rootSentinel.right.right.left.right.left.left             = new AvlTree.MapNode<>(rootSentinel.right.right.left.right.left          , null, 57, "57", null, 2); AvlTree.Node<Integer, String> n17 = rootSentinel.right.right.left.right.left.left            ;
            rootSentinel.right.right.left.right.left.left.right       = new AvlTree.MapNode<>(rootSentinel.right.right.left.right.left.left     , null, 58, "58", null, 1); AvlTree.Node<Integer, String> n14 = rootSentinel.right.right.left.right.left.left.right      ;
            rootSentinel.right.right.left.right.right                 = new AvlTree.MapNode<>(rootSentinel.right.right.left.right               , null, 61, "61", null, 1); AvlTree.Node<Integer, String> n2  = rootSentinel.right.right.left.right.right                ;
            rootSentinel.right.right.right                            = new AvlTree.MapNode<>(rootSentinel.right.right                          , null, 63, "63", null, 1); AvlTree.Node<Integer, String> n3  = rootSentinel.right.right.right                           ;

            String expectedCompactVisualizationOfInitialState =
                    """
                    44__________________________________
                    /                                   \\
                                              __________62
                                             /            \\
                                      ______56______      63
                                     /              \\     /\\
                            ________52____          60
                           /              \\        /  \\
                        __47______        55    __59  61
                       /          \\      / \\   /   \\  /\\
                      45        __51    54    57
                      / \\      /   \\   / \\    / \\
                        46    49      53        58
                        /\\   /  \\     /\\        /\\
                            48  50
                            /\\  /\\"""
                    ;

            String expectedNormalVisualizationOfInitialState =
                    """
                     44____________________________________________________
                    /                                                      \\
                                                           ________________62_
                                                          /                   \\
                                               __________56__________         63
                                              /                      \\       /  \\
                                _____________52_______              _60_
                               /                      \\            /    \\
                          ____47__________           _55      ____59    61
                         /                \\         /   \\    /      \\  /  \\
                        45_           ____51      _54       57_
                       /   \\         /      \\    /   \\     /   \\
                           46      _49_         53             58
                          /  \\    /    \\       /  \\           /  \\
                                 48    50
                                /  \\  /  \\"""
                    ;

            String compactNullNodeRepresentation = "";
            String compactHiddenSubtreeRepresentation = "A";

            String normalNullNodeRepresentation = " ";
            String normalHiddenSubtreeRepresentation = "...";

            String compactVisualizationOfInitialState = printNodes(rootSentinel.right, 9, compactNullNodeRepresentation, compactHiddenSubtreeRepresentation, n -> String.valueOf(n.key));
            assertEquals(expectedCompactVisualizationOfInitialState, compactVisualizationOfInitialState);

            String normalVisualizationOfInitialState = printNodes(rootSentinel.right, 9, normalNullNodeRepresentation, normalHiddenSubtreeRepresentation, n -> String.valueOf(n.key));
            assertEquals(expectedNormalVisualizationOfInitialState, normalVisualizationOfInitialState);

            String nullNodeRepresentationToUse = "";
            String hiddenSubtreeRepresentationToUse = "A";
            int maxDepth = 9;

            System.out.println("=========================================== initial ");
            System.out.println( printNodes(rootSentinel.right, maxDepth, nullNodeRepresentationToUse, hiddenSubtreeRepresentationToUse, n -> String.valueOf(n.key) + "|" + n.height) );
            System.out.println("=========================================== repair n1 " + n1.value());
            InstrumentedAvlTreeSupport.TestMap.repairNodeForTest(n1);
            System.out.println("=========================================== repair n2 " + n2.value());
            InstrumentedAvlTreeSupport.TestMap.repairNodeForTest(n2);
            System.out.println("=========================================== repair n3 " + n3.value());
            InstrumentedAvlTreeSupport.TestMap.repairNodeForTest(n3);
            System.out.println("=========================================== repair n4 " + n4.value());
            InstrumentedAvlTreeSupport.TestMap.repairNodeForTest(n4);
            System.out.println("=========================================== repair n5 " + n5.value());
            InstrumentedAvlTreeSupport.TestMap.repairNodeForTest(n5);
            System.out.println("=========================================== repair n6 " + n6.value());
            InstrumentedAvlTreeSupport.TestMap.repairNodeForTest(n6);
            System.out.println("=========================================== repair n7 " + n7.value());
            InstrumentedAvlTreeSupport.TestMap.repairNodeForTest(n7);
            System.out.println("=========================================== repair n8 " + n8.value());
            InstrumentedAvlTreeSupport.TestMap.repairNodeForTest(n8);
            System.out.println("=========================================== repair n9 " + n9.value());
            InstrumentedAvlTreeSupport.TestMap.repairNodeForTest(n9);
            System.out.println("=========================================== repair n10 " + n10.value());
            InstrumentedAvlTreeSupport.TestMap.repairNodeForTest(n10);
            System.out.println("=========================================== repair n11 " + n11.value());
            InstrumentedAvlTreeSupport.TestMap.repairNodeForTest(n11);
            System.out.println("=========================================== repair n12 " + n12.value());
            InstrumentedAvlTreeSupport.TestMap.repairNodeForTest(n12);
            System.out.println("=========================================== repair n13 " + n13.value());
            InstrumentedAvlTreeSupport.TestMap.repairNodeForTest(n13);
            System.out.println("=========================================== repair n14 " + n14.value());
            InstrumentedAvlTreeSupport.TestMap.repairNodeForTest(n14);
            System.out.println("=========================================== repair n15 " + n15.value());
            InstrumentedAvlTreeSupport.TestMap.repairNodeForTest(n15);
            System.out.println("=========================================== repair n16 " + n16.value());
            InstrumentedAvlTreeSupport.TestMap.repairNodeForTest(n16);
            System.out.println("=========================================== repair n17 " + n17.value());
            InstrumentedAvlTreeSupport.TestMap.repairNodeForTest(n17);
            System.out.println("=========================================== repair n18 " + n18.value());
            InstrumentedAvlTreeSupport.TestMap.repairNodeForTest(n18);
            System.out.println("=========================================== repair n19 " + n19.value());
            InstrumentedAvlTreeSupport.TestMap.repairNodeForTest(n19);

            System.out.println("=========================================== end ");
            System.out.println( printNodes(rootSentinel.right, maxDepth, nullNodeRepresentationToUse, hiddenSubtreeRepresentationToUse, n -> String.valueOf(n.key) + "|" + n.height) );

            System.out.println("=========================================== ");
            AvlTreeValidator.validateNode(map.getRoot(), null, null, false);
            //map.validateTree();

        } finally {
            // Restore original debug mode
            debugField.setBoolean(null, originalDebug);
        }

    }

    @Test
    void smallExample2() throws InterruptedException, NoSuchFieldException, IllegalAccessException {

        // Get reference to DEBUG_ROTATE field and save original value
        Field debugField = InstrumentedAvlTreeSupport.class.getDeclaredField("DEBUG_ROTATE");
        debugField.setAccessible(true);
        boolean originalDebug = debugField.getBoolean(null);

        try {
            // Enable debug mode for this test
            debugField.setBoolean(null, true);

            AvlMap<Integer, String> map = new AvlMap<>();
            Field rootField = AvlTree.AbstractTree.class.getDeclaredField("rootSentinel");
            rootField.setAccessible(true);
            AvlTree.RootSentinel<Integer, String> rootSentinel = (AvlTree.RootSentinel<Integer, String>) rootField.get(map);
            rootSentinel.right                                  = new AvlTree.MapNode<>(rootSentinel                                , null, 57, "57", null, 7); AvlTree.Node<Integer, String> n00  = rootSentinel.right                                     ;
            rootSentinel.right.right                            = new AvlTree.MapNode<>(rootSentinel.right                          , null, 58, "58", null, 4); AvlTree.Node<Integer, String> n13  = rootSentinel.right.right                               ;
            rootSentinel.right.right.right                      = new AvlTree.MapNode<>(rootSentinel.right.right                    , null, 59, "59", null, 3); AvlTree.Node<Integer, String> n08  = rootSentinel.right.right.right                         ;
            rootSentinel.right.right.right.right                = new AvlTree.MapNode<>(rootSentinel.right.right.right              , null, 61, "61", null, 2); AvlTree.Node<Integer, String> n03  = rootSentinel.right.right.right.right                   ;
            rootSentinel.right.right.right.right.right          = new AvlTree.MapNode<>(rootSentinel.right.right.right.right        , null, 62, "62", null, 1); AvlTree.Node<Integer, String> n16_62  = rootSentinel.right.right.right.right.right             ;
            rootSentinel.right.right.right.right.left           = new AvlTree.MapNode<>(rootSentinel.right.right.right.right        , null, 60, "60", null, 1); AvlTree.Node<Integer, String> n09_60  = rootSentinel.right.right.right.right.left              ;

            rootSentinel.right.left                             = new AvlTree.MapNode<>(rootSentinel.right                          , null, 51, "51", null, 6); AvlTree.Node<Integer, String> n07b = rootSentinel.right.left                                ;
            rootSentinel.right.left.right                       = new AvlTree.MapNode<>(rootSentinel.right.left                     , null, 52, "52", null, 4); AvlTree.Node<Integer, String> n05  = rootSentinel.right.left.right                          ;
            rootSentinel.right.left.right.right                 = new AvlTree.MapNode<>(rootSentinel.right.left.right               , null, 53, "53", null, 3); AvlTree.Node<Integer, String> n14  = rootSentinel.right.left.right.right                    ;
            rootSentinel.right.left.right.right.right           = new AvlTree.MapNode<>(rootSentinel.right.left.right.right         , null, 55, "55", null, 2); AvlTree.Node<Integer, String> n01  = rootSentinel.right.left.right.right.right              ;
            rootSentinel.right.left.right.right.right.right     = new AvlTree.MapNode<>(rootSentinel.right.left.right.right.right   , null, 56, "56", null, 1); AvlTree.Node<Integer, String> n12_56  = rootSentinel.right.left.right.right.right.right        ;
            rootSentinel.right.left.right.right.right.left      = new AvlTree.MapNode<>(rootSentinel.right.left.right.right.right   , null, 54, "54", null, 1); AvlTree.Node<Integer, String> n15_54  = rootSentinel.right.left.right.right.right.left         ;

            rootSentinel.right.left.left                        = new AvlTree.MapNode<>(rootSentinel.right.left                     , null, 50, "50", null, 5); AvlTree.Node<Integer, String> n06  = rootSentinel.right.left.left                           ;
            rootSentinel.right.left.left.left                   = new AvlTree.MapNode<>(rootSentinel.right.left.left                , null, 48, "48", null, 4); AvlTree.Node<Integer, String> n04  = rootSentinel.right.left.left.left                      ;
            rootSentinel.right.left.left.left.left              = new AvlTree.MapNode<>(rootSentinel.right.left.left.left           , null, 47, "47", null, 3); AvlTree.Node<Integer, String> n10  = rootSentinel.right.left.left.left.left                 ;
            rootSentinel.right.left.left.left.right             = new AvlTree.MapNode<>(rootSentinel.right.left.left.left           , null, 49, "49", null, 1); AvlTree.Node<Integer, String> n02_49  = rootSentinel.right.left.left.left.right                ;
            rootSentinel.right.left.left.left.left.left         = new AvlTree.MapNode<>(rootSentinel.right.left.left.left.left      , null, 46, "46", null, 2); AvlTree.Node<Integer, String> n11  = rootSentinel.right.left.left.left.left.left            ;
            rootSentinel.right.left.left.left.left.left.left    = new AvlTree.MapNode<>(rootSentinel.right.left.left.left.left.left , null, 45, "45", null, 1); AvlTree.Node<Integer, String> n07_45  = rootSentinel.right.left.left.left.left.left.left       ;



            String compactNullNodeRepresentation = "";
            String compactHiddenSubtreeRepresentation = "A";

            String normalNullNodeRepresentation = " ";
            String normalHiddenSubtreeRepresentation = "...";

            String compactVisualizationOfInitialState = printNodes(rootSentinel.right, 9, compactNullNodeRepresentation, compactHiddenSubtreeRepresentation, n -> String.valueOf(n.key));

            String normalVisualizationOfInitialState = printNodes(rootSentinel.right, 9, normalNullNodeRepresentation, normalHiddenSubtreeRepresentation, n -> String.valueOf(n.key));

            String nullNodeRepresentationToUse = "";
            String hiddenSubtreeRepresentationToUse = "A";
            int maxDepth = 9;

            System.out.println("=========================================== initial ");
            System.out.println( printNodes(rootSentinel.right, maxDepth, nullNodeRepresentationToUse, hiddenSubtreeRepresentationToUse, n -> String.valueOf(n.key) + "|" + n.height) );
            //System.out.println("=========================================== repair n0 " + n00.value());
            //map.repairNodeForTest(n00);
            //System.out.println("=========================================== repair n1 " + n01.value());
            //map.repairNodeForTest(n01);
            System.out.println("=========================================== leaf repair n2 " + n02_49.value());
            InstrumentedAvlTreeSupport.TestMap.repairNodeForTest(n02_49);
            //System.out.println("=========================================== repair n3 " + n03.value());
            //map.repairNodeForTest(n03);
           //System.out.println("=========================================== repair n4 " + n04.value());
           //map.repairNodeForTest(n04);
        //   System.out.println("=========================================== repair n5 " + n05.value());
        //   map.repairNodeForTest(n05);
           //System.out.println("=========================================== repair n6 " + n06.value());
           //map.repairNodeForTest(n06);
            System.out.println("=========================================== onlyChild repair n7 " + n07_45.value());
            InstrumentedAvlTreeSupport.TestMap.repairNodeForTest(n07_45);
        //   System.out.println("=========================================== repair n7b " + n07b.value());
        //   map.repairNodeForTest(n07b);
        //   System.out.println("=========================================== repair n8 " + n08.value());
        //   map.repairNodeForTest(n08);
         System.out.println("=========================================== leaf repair n9 " + n09_60.value());
         InstrumentedAvlTreeSupport.TestMap.repairNodeForTest(n09_60);
        //   System.out.println("=========================================== repair n10 " + n10.value());
        //   map.repairNodeForTest(n10);
        //   System.out.println("=========================================== repair n11 " + n11.value());
        //   map.repairNodeForTest(n11);
         System.out.println("=========================================== leaf repair n12 " + n12_56.value());
         InstrumentedAvlTreeSupport.TestMap.repairNodeForTest(n12_56);
        //   System.out.println("=========================================== repair n13 " + n13.value());
        //   map.repairNodeForTest(n13);
        //   System.out.println("=========================================== repair n14 " + n14.value());
        //   map.repairNodeForTest(n14);
         System.out.println("=========================================== leaf repair n15 " + n15_54.value());
         InstrumentedAvlTreeSupport.TestMap.repairNodeForTest(n15_54);
         System.out.println("=========================================== leaf repair n16 " + n16_62.value());
         InstrumentedAvlTreeSupport.TestMap.repairNodeForTest(n16_62);


            System.out.println("=========================================== end ");
            System.out.println( printNodes(rootSentinel.right, maxDepth, nullNodeRepresentationToUse, hiddenSubtreeRepresentationToUse, n -> String.valueOf(n.key) + "|" + n.height) );

            System.out.println("=========================================== ");

            AvlTreeValidator.validateNode(map.getRoot(), null, null, false);
            //map.validateTree();
        } finally {
            // Restore original debug mode
            debugField.setBoolean(null, originalDebug);
        }

    }

    @Test
    void smallExample2bkp() throws InterruptedException, NoSuchFieldException, IllegalAccessException {

        // Get reference to DEBUG_ROTATE field and save original value
        Field debugField = InstrumentedAvlTreeSupport.class.getDeclaredField("DEBUG_ROTATE");
        debugField.setAccessible(true);
        boolean originalDebug = debugField.getBoolean(null);

        try {
            // Enable debug mode for this test
            debugField.setBoolean(null, true);

            AvlMap<Integer, String> map = new AvlMap<>();
            Field rootField = AvlTree.AbstractTree.class.getDeclaredField("rootSentinel");
            rootField.setAccessible(true);
            AvlTree.RootSentinel<Integer, String> rootSentinel = (AvlTree.RootSentinel<Integer, String>) rootField.get(map);
            rootSentinel.right                                        = new AvlTree.MapNode<>(rootSentinel                                      , null, 44, "44", null, 8); AvlTree.Node<Integer, String> n99  = rootSentinel.right                                           ;
            rootSentinel.right.right                                  = new AvlTree.MapNode<>(rootSentinel.right                                , null, 57, "57", null, 7); AvlTree.Node<Integer, String> n00  = rootSentinel.right.right                                     ;
            rootSentinel.right.right.right                            = new AvlTree.MapNode<>(rootSentinel.right.right                          , null, 58, "58", null, 1); AvlTree.Node<Integer, String> n13  = rootSentinel.right.right.right                               ;
            rootSentinel.right.right.right.right                      = new AvlTree.MapNode<>(rootSentinel.right.right.right                    , null, 59, "59", null, 6); AvlTree.Node<Integer, String> n08  = rootSentinel.right.right.right.right                         ;
            rootSentinel.right.right.right.right.right                = new AvlTree.MapNode<>(rootSentinel.right.right.right.right              , null, 61, "61", null, 4); AvlTree.Node<Integer, String> n03  = rootSentinel.right.right.right.right.right                   ;
            rootSentinel.right.right.right.right.right.right          = new AvlTree.MapNode<>(rootSentinel.right.right.right.right.right        , null, 62, "62", null, 2); AvlTree.Node<Integer, String> n16  = rootSentinel.right.right.right.right.right.right             ;
            rootSentinel.right.right.right.right.right.left           = new AvlTree.MapNode<>(rootSentinel.right.right.right.right.right        , null, 60, "60", null, 2); AvlTree.Node<Integer, String> n09  = rootSentinel.right.right.right.right.right.left              ;

            rootSentinel.right.right.left                             = new AvlTree.MapNode<>(rootSentinel.right.right                          , null, 51, "51", null, 7); AvlTree.Node<Integer, String> n07b = rootSentinel.right.right.left                                ;
            rootSentinel.right.right.left.right                       = new AvlTree.MapNode<>(rootSentinel.right.right.left                     , null, 52, "52", null, 7); AvlTree.Node<Integer, String> n05  = rootSentinel.right.right.left.right                          ;
            rootSentinel.right.right.left.right.right                 = new AvlTree.MapNode<>(rootSentinel.right.right.left.right               , null, 53, "53", null, 1); AvlTree.Node<Integer, String> n14  = rootSentinel.right.right.left.right.right                    ;
            rootSentinel.right.right.left.right.right.right           = new AvlTree.MapNode<>(rootSentinel.right.right.left.right.right         , null, 55, "55", null, 6); AvlTree.Node<Integer, String> n01  = rootSentinel.right.right.left.right.right.right              ;
            rootSentinel.right.right.left.right.right.right.right     = new AvlTree.MapNode<>(rootSentinel.right.right.left.right.right.right   , null, 56, "56", null, 4); AvlTree.Node<Integer, String> n12  = rootSentinel.right.right.left.right.right.right.right        ;
            rootSentinel.right.right.left.right.right.right.left      = new AvlTree.MapNode<>(rootSentinel.right.right.left.right.right.right   , null, 54, "54", null, 2); AvlTree.Node<Integer, String> n15  = rootSentinel.right.right.left.right.right.right.left         ;

            rootSentinel.right.right.left.left                        = new AvlTree.MapNode<>(rootSentinel.right.right.left                     , null, 50, "50", null, 7); AvlTree.Node<Integer, String> n06  = rootSentinel.right.right.left.left                           ;
            rootSentinel.right.right.left.left.left                   = new AvlTree.MapNode<>(rootSentinel.right.right.left.left                , null, 48, "48", null, 1); AvlTree.Node<Integer, String> n04  = rootSentinel.right.right.left.left.left                      ;
            rootSentinel.right.right.left.left.left.left              = new AvlTree.MapNode<>(rootSentinel.right.right.left.left.left           , null, 47, "47", null, 6); AvlTree.Node<Integer, String> n10  = rootSentinel.right.right.left.left.left.left                 ;
            rootSentinel.right.right.left.left.left.right             = new AvlTree.MapNode<>(rootSentinel.right.right.left.left.left           , null, 49, "49", null, 6); AvlTree.Node<Integer, String> n02  = rootSentinel.right.right.left.left.left.right                ;
            rootSentinel.right.right.left.left.left.left.left         = new AvlTree.MapNode<>(rootSentinel.right.right.left.left.left.left      , null, 46, "46", null, 2); AvlTree.Node<Integer, String> n11  = rootSentinel.right.right.left.left.left.left.left            ;
            rootSentinel.right.right.left.left.left.left.left.left    = new AvlTree.MapNode<>(rootSentinel.right.right.left.left.left.left.left , null, 45, "45", null, 2); AvlTree.Node<Integer, String> n07  = rootSentinel.right.right.left.left.left.left.left.left       ;



            String compactNullNodeRepresentation = "";
            String compactHiddenSubtreeRepresentation = "A";

            String normalNullNodeRepresentation = " ";
            String normalHiddenSubtreeRepresentation = "...";

            String compactVisualizationOfInitialState = printNodes(rootSentinel.right, 9, compactNullNodeRepresentation, compactHiddenSubtreeRepresentation, n -> String.valueOf(n.key));

            String normalVisualizationOfInitialState = printNodes(rootSentinel.right, 9, normalNullNodeRepresentation, normalHiddenSubtreeRepresentation, n -> String.valueOf(n.key));

            String nullNodeRepresentationToUse = "";
            String hiddenSubtreeRepresentationToUse = "A";
            int maxDepth = 9;

            System.out.println("=========================================== initial ");
            System.out.println( printNodes(rootSentinel.right, maxDepth, nullNodeRepresentationToUse, hiddenSubtreeRepresentationToUse, n -> String.valueOf(n.key) + "|" + n.height) );
            System.out.println("=========================================== repair n0 " + n00.value());
            InstrumentedAvlTreeSupport.TestMap.repairNodeForTest(n00);
            System.out.println("=========================================== repair n1 " + n01.value());
            InstrumentedAvlTreeSupport.TestMap.repairNodeForTest(n01);
            System.out.println("=========================================== repair n2 " + n02.value());
            InstrumentedAvlTreeSupport.TestMap.repairNodeForTest(n02);
            System.out.println("=========================================== repair n3 " + n03.value());
            InstrumentedAvlTreeSupport.TestMap.repairNodeForTest(n03);
            System.out.println("=========================================== repair n4 " + n04.value());
            InstrumentedAvlTreeSupport.TestMap.repairNodeForTest(n04);
            System.out.println("=========================================== repair n5 " + n05.value());
            InstrumentedAvlTreeSupport.TestMap.repairNodeForTest(n05);
            System.out.println("=========================================== repair n6 " + n06.value());
            InstrumentedAvlTreeSupport.TestMap.repairNodeForTest(n06);
            System.out.println("=========================================== repair n7 " + n07.value());
            InstrumentedAvlTreeSupport.TestMap.repairNodeForTest(n07);
            System.out.println("=========================================== repair n7b " + n07b.value());
            InstrumentedAvlTreeSupport.TestMap.repairNodeForTest(n07b);
            System.out.println("=========================================== repair n8 " + n08.value());
            InstrumentedAvlTreeSupport.TestMap.repairNodeForTest(n08);
            System.out.println("=========================================== repair n9 " + n09.value());
            InstrumentedAvlTreeSupport.TestMap.repairNodeForTest(n09);
            System.out.println("=========================================== repair n10 " + n10.value());
            InstrumentedAvlTreeSupport.TestMap.repairNodeForTest(n10);
            System.out.println("=========================================== repair n11 " + n11.value());
            InstrumentedAvlTreeSupport.TestMap.repairNodeForTest(n11);
            System.out.println("=========================================== repair n12 " + n12.value());
            InstrumentedAvlTreeSupport.TestMap.repairNodeForTest(n12);
            System.out.println("=========================================== repair n13 " + n13.value());
            InstrumentedAvlTreeSupport.TestMap.repairNodeForTest(n13);
            System.out.println("=========================================== repair n14 " + n14.value());
            InstrumentedAvlTreeSupport.TestMap.repairNodeForTest(n14);
            System.out.println("=========================================== repair n15 " + n15.value());
            InstrumentedAvlTreeSupport.TestMap.repairNodeForTest(n15);
            System.out.println("=========================================== repair n16 " + n16.value());
            InstrumentedAvlTreeSupport.TestMap.repairNodeForTest(n16);


            System.out.println("=========================================== end ");
            System.out.println( printNodes(rootSentinel.right, maxDepth, nullNodeRepresentationToUse, hiddenSubtreeRepresentationToUse, n -> String.valueOf(n.key) + "|" + n.height) );

            System.out.println("so whats now");

        } finally {
            // Restore original debug mode
            debugField.setBoolean(null, originalDebug);
        }

    }





}


