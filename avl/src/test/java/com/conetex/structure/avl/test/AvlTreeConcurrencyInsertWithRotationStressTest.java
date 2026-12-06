package com.conetex.structure.avl.test;

import com.conetex.structure.avl.AvlTree;
import com.conetex.structure.avl.analysis.AvlTreeConcurrencyRotationAnalyse;
import org.junit.jupiter.api.Test;

import java.util.IdentityHashMap;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Random;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.ThreadLocalRandom;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

import static com.conetex.structure.avl.analysis.AvlTreeConcurrencyRotationAnalyse.countBalanceErrors;
import static org.junit.jupiter.api.Assertions.assertTrue;

class AvlTreeConcurrencyInsertWithRotationStressTest {

    private static final int DEFAULT_INSERT_THREADS = 8;
    private static final int DEFAULT_UNBALANCE_THREADS = 6;
    private static final int DEFAULT_REBALANCE_THREADS = 3;
    private static final int DEFAULT_PREFILL_KEY_COUNT = 250_000;
    private static final int DEFAULT_OPERATIONS_PER_INSERT_THREAD = 500_000;
    private static final long DEFAULT_TIMEOUT_SECONDS = 360;

    public static final boolean PRINT_DEBUG_INFOS = false;

    @Test
    void scenarioDefault() throws InterruptedException {
        int insertThreads = Integer.getInteger("avl.insert.threads", DEFAULT_INSERT_THREADS);
        int unbalanceThreads = Integer.getInteger("avl.unbalance.threads", DEFAULT_UNBALANCE_THREADS);
        int rebalanceThreads = Integer.getInteger("avl.rebalance.threads", DEFAULT_REBALANCE_THREADS);
        int operationsInsertPerThread = Integer.getInteger("avl.stress.operations", DEFAULT_OPERATIONS_PER_INSERT_THREAD);
        int prefillKeyCount = Integer.getInteger("avl.stress.prefill", DEFAULT_PREFILL_KEY_COUNT);
        long timeoutSeconds = Long.getLong("avl.stress.timeout.seconds", DEFAULT_TIMEOUT_SECONDS);

        boolean skipRepairState = InstrumentedAvlTreeSupport.getSkipRepair();
        InstrumentedAvlTreeSupport.setSkipRepair(true);
        try {
            runStressTest(insertThreads, unbalanceThreads, rebalanceThreads, operationsInsertPerThread, prefillKeyCount, timeoutSeconds);
        } finally {
            InstrumentedAvlTreeSupport.setSkipRepair(skipRepairState);
        }
    }

    @Test
    void scenarioUnbalanceOnly() throws InterruptedException {
        int insertThreads = 0;
        int unbalanceThreads = 64;
        int rebalanceThreads = 0;
        int operationsInsertPerThread = 1_000_000;
        int prefillKeyCount = 500_000;
        long timeoutSeconds = 120;
        runStressTest(insertThreads, unbalanceThreads, rebalanceThreads, operationsInsertPerThread, prefillKeyCount, timeoutSeconds);
    }

    //@Test
    @SuppressWarnings("unused")
    void scenarioInsertUnbalance() throws InterruptedException {
        int insertThreads = 8;
        int unbalanceThreads = 12;
        int rebalanceThreads = 0;
        int operationsInsertPerThread = 1_000_000;
        int prefillKeyCount = 500_000;
        long timeoutSeconds = 360;
        runStressTest(insertThreads, unbalanceThreads, rebalanceThreads, operationsInsertPerThread, prefillKeyCount, timeoutSeconds);
    }

    @Test
    void scenarioInsertUnbalanceRebalance() throws InterruptedException {
        int insertThreads = 8;
        int unbalanceThreads = 6;
        int rebalanceThreads = 3;
        int operationsInsertPerThread = 500_000;
        int prefillKeyCount = 250_000;
        long timeoutSeconds = 360;
        runStressTest(insertThreads, unbalanceThreads, rebalanceThreads, operationsInsertPerThread, prefillKeyCount, timeoutSeconds);
    }

    void runStressTest(int insertThreads, int unbalanceThreads, int rebalanceThreads,
                       int operationsInsertPerThread, int prefillKeyCount, long timeoutSeconds) throws InterruptedException {
        InstrumentedAvlTreeSupport.setSkipRepair(true);
        // deliberately unbalanced trees, relies on heal-on-pass
        InstrumentedAvlTreeSupport.setConservativeRepair(true);
        try {
            runStressTestImpl(insertThreads, unbalanceThreads, rebalanceThreads, operationsInsertPerThread, prefillKeyCount, timeoutSeconds);
        } finally {
            InstrumentedAvlTreeSupport.setSkipRepair(false);
            InstrumentedAvlTreeSupport.setConservativeRepair(false);
        }
    }

        @SuppressWarnings("resource")
    void runStressTestImpl(int insertThreads, int unbalanceThreads, int rebalanceThreads,
                       int operationsInsertPerThread, int prefillKeyCount, long timeoutSeconds) throws InterruptedException {
            if (insertThreads < 0 || unbalanceThreads < 0 || rebalanceThreads < 0
                    || operationsInsertPerThread < 0 || timeoutSeconds <= 0) {
                throw new IllegalArgumentException("Thread counts, operation count, and timeout must be positive");
            }
            if (insertThreads + unbalanceThreads + rebalanceThreads == 0) {
                throw new IllegalArgumentException("At least one worker thread is required");
            }

            RotationStressTreeSupport.StressMap<Integer, String> map = new RotationStressTreeSupport.StressMap<>();
            List<List<AvlTree.Node<Integer, String>>> nodeListsPerUnbalanceThread = new ArrayList<>();
            for (int i = 0; i < unbalanceThreads; i++) {
                nodeListsPerUnbalanceThread.add(Collections.synchronizedList(new ArrayList<>()));
            }
            List<List<AvlTree.Node<Integer, String>>> nodeListsPerRebalanceThread = new ArrayList<>();
            for (int i = 0; i < rebalanceThreads; i++) {
                nodeListsPerRebalanceThread.add(Collections.synchronizedList(new ArrayList<>()));
            }
            Set<AvlTree.Node<Integer, String>> distributedNodes = ConcurrentHashMap.newKeySet();
            AtomicInteger nextNodeList = new AtomicInteger();
            Set<AvlTree.Node<Integer, String>> distributedRebalanceNodes = ConcurrentHashMap.newKeySet();
            AtomicInteger nextRebalanceNodeList = new AtomicInteger();

            List<Integer> prefillKeys = new ArrayList<>(prefillKeyCount);
            for (int key = 0; key < prefillKeyCount; key++) {
                prefillKeys.add(key);
            }
            Collections.shuffle(prefillKeys, new Random(42));
            for (int key : prefillKeys) {
                map.insertIntoTree(key, "seed-" + key);
                addNodeToNodeLists(map, key, nodeListsPerUnbalanceThread, distributedNodes, nextNodeList);
                addNodeToNodeLists(map, key, nodeListsPerRebalanceThread,
                        distributedRebalanceNodes, nextRebalanceNodeList);
            }

            InstrumentedAvlTreeSupport.resetRotationCounters();
            int workerCount = insertThreads + unbalanceThreads + rebalanceThreads;
            final int keyRange = Math.max(Math.multiplyExact(Math.multiplyExact(insertThreads, operationsInsertPerThread), 2), 16);
            CountDownLatch start = new CountDownLatch(1);
            AtomicInteger remainingInsertThreads = new AtomicInteger(insertThreads);
            ConcurrentLinkedQueue<Throwable> failures = new ConcurrentLinkedQueue<>();
            ExecutorService executor = Executors.newFixedThreadPool(workerCount);

            for (int threadId = 0; threadId < insertThreads; threadId++) {
                final int id = threadId;
                executor.submit(() -> {
                    try {
                        start.await();
                        ThreadLocalRandom random = ThreadLocalRandom.current();
                        for (int i = 0; i < operationsInsertPerThread; i++) {
                            if (Thread.currentThread().isInterrupted()) {
                                System.err.println("insert Thread.currentThread().isInterrupted() " + Thread.currentThread());
                                break;
                            }
                            int key = random.nextInt(keyRange);
                            map.insert(key,
                                    () -> "insert-" + id + "-" + key,
                                    existing -> existing);
                            addNodeToNodeLists(map, key, nodeListsPerUnbalanceThread, distributedNodes, nextNodeList);
                            addNodeToNodeLists(map, key, nodeListsPerRebalanceThread,
                                    distributedRebalanceNodes, nextRebalanceNodeList);
                        }
                        System.out.println("insert Thread done " + Thread.currentThread());
                    } catch (Throwable failure) {
                        System.err.println("failure-Message: " + failure.getMessage());
                        failures.add(failure);
                    } finally {
                        remainingInsertThreads.decrementAndGet();
                    }
                });
            }

            for (int threadId = 0; threadId < unbalanceThreads; threadId++) {
                final int id = threadId;
                executor.submit(() -> {
                    try {
                        start.await();
                        ThreadLocalRandom random = ThreadLocalRandom.current();
                        List<AvlTree.Node<Integer, String>> nodeList = nodeListsPerUnbalanceThread.get(id);
                        int iteration = 0;
                        int cursor = 0;
                        AtomicInteger remainingInsertThreadsThreadForDec = new AtomicInteger(operationsInsertPerThread);
                        AtomicInteger remainingInsertThreadsThread = remainingInsertThreads;
                        if (insertThreads == 0) {
                            remainingInsertThreadsThread = remainingInsertThreadsThreadForDec;
                        }
                        while (remainingInsertThreadsThread.get() > 0) {
                            if (Thread.currentThread().isInterrupted()) {
                                System.err.println("unbalance Thread.currentThread().isInterrupted() " + Thread.currentThread());
                                break;
                            }
                            remainingInsertThreadsThreadForDec.decrementAndGet();
                            AvlTree.Node<Integer, String> node = null;
                            synchronized (nodeList) {
                                if (!nodeList.isEmpty()) {
                                    if (cursor >= nodeList.size()) {
                                        if (PRINT_DEBUG_INFOS) {
                                            System.out.println("unbalance stress " + Thread.currentThread() + " on " + nodeList.size() + " nodes - iteration " + (iteration++));
                                        }
                                        cursor = 0;
                                    }
                                    node = nodeList.get(cursor++);
                                }
                            }
                            if (node != null && node.parent instanceof AvlTree.Node<?, ?> || node.parent instanceof RotationStressTreeSupport.StressNode<?, ?>) {
                                ((RotationStressTreeSupport.StressNode<Integer, String>) node).unbalanceRepairWithWriteLocks(node,
                                        random.nextBoolean(), random.nextBoolean());
                            } else {
                                Thread.yield();
                            }
                        }
                        System.out.println("unbalance Thread done " + Thread.currentThread());
                    } catch (Throwable failure) {
                        System.err.println("failure-Message: " + failure.getMessage());
                        failures.add(failure);
                    }
                });
            }

            for (int threadId = 0; threadId < rebalanceThreads; threadId++) {
                final int id = threadId;
                executor.submit(() -> {
                    try {
                        start.await();
                        List<AvlTree.Node<Integer, String>> nodeList =
                                nodeListsPerRebalanceThread.get(id);
                        int cursor = 0;
                        AtomicInteger fallbackRemaining = new AtomicInteger(operationsInsertPerThread);
                        AtomicInteger remaining = insertThreads == 0
                                ? fallbackRemaining : remainingInsertThreads;
                        while (remaining.get() > 0) {
                            if (Thread.currentThread().isInterrupted()) {
                                System.err.println("rebalance Thread.currentThread().isInterrupted() " + Thread.currentThread());
                                break;
                            }
                            if (insertThreads == 0) {
                                fallbackRemaining.decrementAndGet();
                            }
                            AvlTree.Node<Integer, String> node = null;
                            synchronized (nodeList) {
                                if (!nodeList.isEmpty()) {
                                    if (cursor >= nodeList.size()) {
                                        cursor = 0;
                                    }
                                    node = nodeList.get(cursor++);
                                }
                            }
                            if (node != null && node.parent instanceof AvlTree.Node<?, ?>) {
                                node.rebalanceRepairWithWriteLocksImpl(node);
                            } else {
                                Thread.yield();
                            }
                        }
                        System.out.println("rebalance Thread done " + Thread.currentThread());
                    } catch (Throwable failure) {
                        System.err.println("failure-Message: " + failure.getMessage());
                        failures.add(failure);
                    }
                });
            }

            executor.shutdown();
            start.countDown();
            boolean finished = executor.awaitTermination(timeoutSeconds, TimeUnit.SECONDS);
            if (!finished) {
                executor.shutdownNow();
                finished = executor.awaitTermination(30, TimeUnit.SECONDS);
            }

            assertTrue(finished, "Worker threads are still running after cancellation; tree will not be validated");

            AtomicInteger balanceAfter = countBalanceErrors(map);
            List<AvlTreeConcurrencyRotationAnalyse.IterationStats> rotationStats = new ArrayList<>();
            rotationStats.add(new AvlTreeConcurrencyRotationAnalyse.IterationStats(
                    1,
                    InstrumentedAvlTreeSupport.getRotateLeftLockedCount(),
                    InstrumentedAvlTreeSupport.getRotateRightLockedCount(),
                    InstrumentedAvlTreeSupport.getRotateLeftRightLockedCount(),
                    InstrumentedAvlTreeSupport.getRotateRightLeftLockedCount(),
                    balanceAfter.get()));
            AvlTreeConcurrencyRotationAnalyse.printStatisticsTable(rotationStats);
            // Check only the global BST ordering; imbalance and stale height metadata are allowed.
            validateTree(map);
            assertTrue(failures.isEmpty(), () -> "Worker failed: " + failures.peek());
        }

    private static void addNodeToNodeLists(
            RotationStressTreeSupport.StressMap<Integer, String> map,
            Integer key,
            List<List<AvlTree.Node<Integer, String>>> nodeListsPerThread,
            Set<AvlTree.Node<Integer, String>> distributedNodes,
            AtomicInteger nextNodeList) {
        if (nodeListsPerThread.isEmpty()) {
            return;
        }
        AvlTree.Node<Integer, String> node = findNodeByKeyInTree(map, key);
        if (node != null && distributedNodes.add(node)) {
            int listIndex = Math.floorMod(nextNodeList.getAndIncrement(), nodeListsPerThread.size());
            nodeListsPerThread.get(listIndex).add(node);
        }
    }

    private static AvlTree.Node<Integer, String> findNodeByKeyInTree(
            RotationStressTreeSupport.StressMap<Integer, String> tree, Integer key) {
        AvlTree.Node<Integer, String> current = tree.getInternalRootForTest();
        while (current != null && !current.isOverRoot()) {
            int comparison = key.compareTo(current.key());
            if (comparison < 0) {
                current = current.left;
            } else if (comparison > 0) {
                current = current.right;
            } else {
                return current;
            }
        }
        return null;
    }

    private static void validateTree(RotationStressTreeSupport.StressMap<Integer, String> map) {
        ArrayDeque<NodeBounds> pending = new ArrayDeque<>();
        IdentityHashMap<AvlTree.Node<Integer, String>, NodeBounds> visited = new IdentityHashMap<>();
        AvlTree.Node<Integer, String> root = map.getInternalRootForTest();
        if (root != null) {
            pending.push(new NodeBounds(root, null, null, null, "root"));
        }

        while (!pending.isEmpty()) {
            NodeBounds bounds = pending.pop();
            AvlTree.Node<Integer, String> node = bounds.node();

            NodeBounds firstVisit = visited.get(node);
            if (firstVisit != null) {
                System.err.println("firstVisit.node == node: " + (firstVisit.node == node));
                System.err.println("Repeated node identity: " + describeNode(node));
                System.err.println("First incoming link: " + describeNode(firstVisit.parent()) + "." + firstVisit.side());
                System.err.println("Repeated incoming link: " + describeNode(bounds.parent()) + "." + bounds.side());
                System.err.println("Stored parent pointer: " + describeNode(node.parent));
                System.err.println("Children: left=" + describeNode(node.left) + ", right=" + describeNode(node.right));
                System.err.println("BST structure contains a cycle or a shared node at key " + node.key);
            }
            visited.put(node, bounds);
            if (bounds.minimum() != null && node.key <= bounds.minimum()) {
                throw new AssertionError("BST ordering violation: key " + node.key + " is not greater than " + bounds.minimum());
            }
            if (bounds.maximum() != null && node.key >= bounds.maximum()) {
                throw new AssertionError("BST ordering violation: key " + node.key + " is not less than " + bounds.maximum());
            }
            if (firstVisit != null) {
                throw new AssertionError("BST structure contains a cycle or a shared node at key " + node.key);
            }

            if (node.left != null) {
                pending.push(new NodeBounds(node.left, bounds.minimum(), node.key, node, "left"));
            }
            if (node.right != null) {
                pending.push(new NodeBounds(node.right, node.key, bounds.maximum(), node, "right"));
            }
        }
    }

    private static String describeNode(AvlTree.AbstractNode<Integer, String> node) {
        if (node == null) {
            return "null";
        }
        return "key=" + node.key + "@" + Integer.toHexString(System.identityHashCode(node));
    }

    private record NodeBounds(
            AvlTree.Node<Integer, String> node,
            Integer minimum,
            Integer maximum,
            AvlTree.Node<Integer, String> parent,
            String side) {
    }
}
