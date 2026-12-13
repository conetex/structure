package com.conetex.structure.avl.benchmark;

import com.conetex.structure.avl.*;
import com.conetex.structure.avl.test.ExecutorTestSupport;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;

import java.util.Collections;
import java.util.Map;
import java.util.SplittableRandom;
import java.util.TreeMap;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicLong;
import java.util.function.BiConsumer;
import java.util.function.Consumer;
import java.util.function.Function;
/**
 * Long-running comparison of {@code AvlMap} with other concurrent maps.
 *
 * <p>Skipped in a normal {@code mvn test}. It only runs when the system property
 * {@code benchmark.implementations=true} is set. Direct invocation (repository root, PowerShell):</p>
 *
 * <pre>
 * mvn -q test "-Dtest=AvlTreeImplementationsPerformance" "-Dbenchmark.implementations=true"
 * </pre>
 *
 * <p>In an IDE run configuration add {@code -Dbenchmark.implementations=true} as VM option.</p>
 */
@EnabledIfSystemProperty(named = "benchmark.implementations", matches = "true")
public class AvlTreeImplementationsPerformance {

    private static final int OPERATIONS_OVERALL = 4_000_000;

    static final long baseSeed = 12345L;
    private static final AtomicLong SORT_CHECKSUM = new AtomicLong();

    /**
     * WARNING: the ORDER of the workloads is significant!
     *
     * <p>Within one contention/parallelism combination the maps are created once and then handed from
     * workload to workload in declaration order. A workload with {@code reusePreviousMap == true} runs on
     * the map content left behind by its predecessor (e.g. "heavy update" relies on the map filled by
     * "heavy create", "read only" relies on a populated map). A workload with
     * {@code reusePreviousMap == false} gets freshly created, empty maps. The first workload always
     * starts on empty maps. Reordering, inserting or removing workloads silently changes what every
     * following workload measures - check the flags whenever you touch this enum.</p>
     */
    enum Workload {
//        READ_HEAVY("a) Heavy Read (90% Read, 8% Write, 2% Delete)", 90, 8),
        //TMPCHANGED_THIS_ORIGINAL: WRITE_HEAVY_NO_DELETE("b) Heavy Insert (10% Read, 90% Create/Update, 0% Delete)", 10, 90),
        WRITE_HEAVY_NO_DELETE          ("Heavy create (0% Read, 100% Create/Update, 0% Delete of " + OPERATIONS_OVERALL + " operations)", 0, 100, true),
        WRITE_HEAVY_NO_DELETE_PREFILLED("Heavy update (0% Read, 100% Create/Update, 0% Delete of " + OPERATIONS_OVERALL + " operations)", 0, 100),
        DELETE_INSERT_50_50            ("Balanced delete/insert (0% Read, 50% Create/Update, 50% Delete of " + OPERATIONS_OVERALL + " operations)", 0, 50),
        DELETE_100                      ("Heavy delete (0% Read, 0% Create/Update, 100% Delete of " + OPERATIONS_OVERALL + " operations)", 0, 0),
        // Read only runs on the map populated by the workloads above.
//        READ_ONLY                      ("Read only (100% Read, 0% Create/Update, 0% Delete of " + OPERATIONS_OVERALL + " operations)", 100, 0, true),
        // Must stay LAST: starts on fresh maps, so reads and inserts compete on a growing tree.
        READ_INSERT_50_50              ("Read/Insert (50% Read, 50% Create/Update, 0% Delete of " + OPERATIONS_OVERALL + " operations)", 50, 50),
//        WRITE_HEAVY_WITH_DELETE_90("Heavy Delete (5% Read, 5% Create/Update, 90% Delete of " + OPERATIONS_OVERALL + " operations)", 5, 5),
//        BALANCED_DELETE_50("Balanced (25% Read, 25% Create/Update, 50% Delete of " + OPERATIONS_OVERALL + " operations)", 25, 25)
        ;
        final String name; final int readPct, writePct; final boolean sort;
        Workload(String name, int r, int w) {
            this(name, r, w, false);
        }
        Workload(String name, int r, int w, boolean sort) {
            this.name = name; this.readPct = r; this.writePct = w; this.sort = sort;
        }
    }

    enum Parallelism {
        //STRESS("Stress Parallel (124 Threads)", 124),
        HEAVY("Heavy Parallel (64 Threads)", 64),
        //NORMAL("Normal Parallel (32 Threads)", 32),
        LOW("Normal Parallel (24 Threads)", 24),
        //LOWER("Low Parallel (16 Threads)", 16),
        //SUPER_LOW("Low Parallel (8 Threads)", 8),
        NO("No Parallel (1 Thread)", 1)
        ;
        final String name; final int threads;
        Parallelism(String name, int t) { this.name = name; this.threads = t; }
    }

    enum Contention {
        SUPER_HIGH("High Collision", 0.1), // ops2rangeFactor 0.1 leads to heavy update: 10% create
        //HIGH("High Collision 30% create (ops2rangeFactor 0.32)", 0.32),
        //MIDDLE("Middle Collision 50% create (ops2rangeFactor 0.6)", 0.6),
        //LOW("Low Collision 70% create (ops2rangeFactor 1.3)", 1.3),
        SUPER_LOW("Low Collision", 6.0), // ops2rangeFactor 6 leads to heavy create: 90% create
        ;
        final String name; final double keyRange2operationsFactor;
        Contention(String name, double kr) { this.name = name; this.keyRange2operationsFactor = kr; }
    }

    enum PreFill {
        NONE("prepopulation (0%)", 0.0),
//        MEDIUM("prepopulation (50%)", 0.5),
        HIGH("prepopulation (100%)", 1.0)
        ;
        final String name; final double factor;
        PreFill(String name, double f) { this.name = name; this.factor = f; }
    }

    @Test
    public void runBenchmarkSuite() throws InterruptedException {
        System.out.println("====== BENCHMARK SUITE ======");

        for (Contention c : Contention.values()) {

            System.out.println("=== " + c.name + " ===");

            for (Parallelism p : Parallelism.values()) {

                System.out.println("--- " + p.name + " ---");

                // instantiate the maps
                Map<Integer, String> cslm = new ConcurrentSkipListMap<>();
                Map<Integer, String> syncTree = Collections.synchronizedMap(new TreeMap<>());
                Map<Integer, String> jdkChm = new ConcurrentHashMap<>();
                Map<Integer, String> eclipseChm = new org.eclipse.collections.impl.map.mutable.ConcurrentHashMap<>();
                AvlMap<Integer, String> avlTree = new AvlMap<>();

                for (Workload w : Workload.values()) {

                    int avlTreeSizePre = avlTree.size();
                    int cslmSizePre = cslm.size();
                    int syncTreeSizePre = syncTree.size();
                    int jdkChmSizePre = jdkChm.size();
                    int eclipseChmSizePre = eclipseChm.size();

                    // measure
                    long tCslm = measure("CSLM", p.threads, c.keyRange2operationsFactor, w, cslm::get, cslm::put, cslm::remove);
                    long tSyncTree = measure("SyncTree", p.threads, c.keyRange2operationsFactor, w, syncTree::get, syncTree::put, syncTree::remove);
                    long tJdkChm = measure("JdkCHM", p.threads, c.keyRange2operationsFactor, w, jdkChm::get, jdkChm::put, jdkChm::remove);
                    long tEclipseChm = measure("EclipseCHM", p.threads, c.keyRange2operationsFactor, w, eclipseChm::get, eclipseChm::put, eclipseChm::remove);
                    long tAvlTree = measure("MyAVL", p.threads, c.keyRange2operationsFactor, w, avlTree::findInTree, avlTree::insertIntoTree, avlTree::deleteFromTree);

                    int avlTreeSizePost = avlTree.size();
                    int cslmSizePost = cslm.size();
                    int syncTreeSizePost = syncTree.size();
                    int jdkChmSizePost = jdkChm.size();
                    int eclipseChmSizePost = eclipseChm.size();
                    System.out.printf("=> CSLM: %,6dms | AVL: %,6dms | SyncTree: %,6dms | JdkCHM: %,6dms | EclipseCHM: %,6dms |   sizes: %,9d %,9d %,9d %,9d %,9d",
                            tCslm, tAvlTree, tSyncTree, tJdkChm, tEclipseChm,
                            cslmSizePost, avlTreeSizePost, syncTreeSizePost, jdkChmSizePost, eclipseChmSizePost);
                    System.out.printf("      [SCENARIO] %s | %s | %s", w.name, p.name, c.name);
                    System.out.printf(" | prefill: %,9d %,9d %,9d %,9d %,9d   ",
                            cslmSizePre, avlTreeSizePre, syncTreeSizePre, jdkChmSizePre, eclipseChmSizePre);
                    System.out.printf("%n");

                    if (w.sort) {
                        long tSortCslm = measureSortedTraversal(cslm, true);
                        long tSortAvlTree = 0;
                        long tSortSyncTree = measureSortedTraversal(syncTree, true);
                        long tSortJdkChm = measureSortedTraversal(jdkChm, false);
                        long tSortEclipseChm = measureSortedTraversal(eclipseChm, false);
                        System.out.printf("=> CSLM: %,6dms | AVL: %,6dms | SyncTree: %,6dms | JdkCHM: %,6dms | EclipseCHM: %,6dms |  SORTED: %,9d %,9d %,9d %,9d %,9d",
                                tSortCslm, tSortAvlTree, tSortSyncTree, tSortJdkChm, tSortEclipseChm,
                                cslmSizePost, avlTreeSizePost, syncTreeSizePost, jdkChmSizePost, eclipseChmSizePost);
                        System.out.printf("      [SCENARIO] Sort (single thread traversal in sorted order)%n");
                    }

                    AvlTreeValidator.validateTree(avlTree);

                }
            }
        }
    }

    private long measure(String name, int threads, double keyRange2operationsFactor, Workload w,
                         Function<Integer, ?> read, BiConsumer<Integer, String> write, Consumer<Integer> delete) throws InterruptedException {



        int operationsPerThread = OPERATIONS_OVERALL /  threads;

        int keyRange = (int) (OPERATIONS_OVERALL * keyRange2operationsFactor);

        CountDownLatch latch = new CountDownLatch(threads);
        long start = System.currentTimeMillis();
        ExecutorService ex = Executors.newFixedThreadPool(
                threads
                ,
                new ThreadFactory() {
                    private final AtomicInteger count = new AtomicInteger(1);

                    @Override
                    public Thread newThread(Runnable r) {
                        Thread t = new Thread(r);
                        t.setName(name + "-" + count.getAndIncrement());
                        return t;
                    }
                }
        );

        for (int i = 0; i < threads; i++) {
            final int threadIndex = i;
            ex.submit(() -> {
                SplittableRandom rnd = new SplittableRandom(baseSeed + threadIndex);
                try {
                    for (int j = 0; j < operationsPerThread; j++) {
                        int key = rnd.nextInt(keyRange);
                        int op = rnd.nextInt(100);
                        if (op < w.readPct) read.apply(key);
                        else if (op < w.readPct + w.writePct) write.accept(key, "v");
                        else delete.accept(key);
                    }
                } finally { latch.countDown(); }
            });
        }
        boolean tasksCompleted = latch.await(10, TimeUnit.MINUTES);
        boolean executorTerminated = ExecutorTestSupport.shutdownAndAwaitTermination(
                ex, tasksCompleted ? 30 : 0, TimeUnit.SECONDS);
        if (!tasksCompleted) {
            throw new AssertionError("Benchmark workers timed out");
        }
        if (!executorTerminated) {
            throw new AssertionError("Benchmark workers remain active after cancellation");
        }
        return System.currentTimeMillis() - start;
    }

    private long measureSortedTraversal(Map<Integer, String> map, boolean alreadySorted) {
        long start = System.nanoTime();
        long checksum = 0;
        Map<Integer, String> orderedMap = alreadySorted ? map : new TreeMap<>(map);
        for (Integer key : orderedMap.keySet()) {
            checksum += key;
        }
        long elapsedNanos = System.nanoTime() - start;
        SORT_CHECKSUM.addAndGet(checksum);
        return TimeUnit.NANOSECONDS.toMillis(elapsedNanos);
    }
}