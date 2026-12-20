package com.conetex.structure.avl.test.stress;

import com.conetex.structure.avl.AvlMap;
import com.conetex.structure.avl.AvlTraversal;
import com.conetex.structure.avl.benchmark.AvlTreeValidator;
import com.conetex.structure.avl.test.ExecutorTestSupport;
import com.conetex.structure.avl.test.InstrumentedAvlTreeSupport;
import org.junit.jupiter.api.MethodOrderer;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestMethodOrder;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;

import java.util.*;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

import static com.conetex.structure.avl.test.AvlTreeConcurrencyInsertTest.*;
import static org.junit.jupiter.api.Assertions.*;

/**
 * Long-running test, skipped in a normal {@code mvn test}. It only runs with
 * {@code -Dtest.stress=true}. Direct invocation (repository root, PowerShell):
 *
 * <pre>
 * mvn -q test "-Dtest.stress=true"
 * </pre>
 *
 * <p>In an IDE run configuration add {@code -Dtest.stress=true} as VM option.</p>
 */

@EnabledIfSystemProperty(named = "test.stress", matches = "true")
@TestMethodOrder(MethodOrderer.MethodName.class)
public class InsertStressTest {

    @Test
    void a0_concurrentMapInsertSharedQueueHighParallelFast2() throws InterruptedException {
        // Many threads, fast inserts, maximum parallelism in the same subtree
        concurrentMapInsertSharedQueuePerf(8, 8000, 1L, 0L);
    }

    @Test
    void a2_concurrentMapInsertSharedQueueHighParallelFast3() throws InterruptedException {
        // Many threads, fast inserts, maximum parallelism in the same subtree
        concurrentMapInsertSharedQueuePerf(32, 16000, 1L, 0L);
    }

    @Test
    void concurrentMapInsertPerfMediumParallelSpeed2() throws InterruptedException {
        concurrentMapInsertPerf(16,  1600, 25_000L);
    }

    @Test //runs to long, but that is expected
    void concurrentMapInsertPerfNoParallelSpeed4() throws InterruptedException {
        concurrentMapInsertPerf(1, 25600, 2_500_000L);
    }

    @Test //runs to long, but that is expected
    void concurrentMapInsertPerfNoParallelSpeed3() throws InterruptedException {
        concurrentMapInsertPerf(1, 25600, 250_000L);
    }

    @Test //runs to long, but that is expected
    void concurrentMapInsertPerfNoParallelSpeed2() throws InterruptedException {
        concurrentMapInsertPerf(1, 25600, 25_000L);
    }

    @Test
    void concurrentMapInsertAlternatingWaitHighParallel() throws InterruptedException {
        concurrentMapInsertAlternatingWaitPerf(128, 1000, 25_000L, 0L);
    }

    @Test
    void concurrentMapInsertAlternatingWaitHighParallelMediumDifference() throws InterruptedException {
        concurrentMapInsertAlternatingWaitPerf(128, 1000, 25_000L, 5_000L);
    }

    @Test //its slow as expected
    void sequentialRoundRobinInsertKeepsAllKeysSlow() {
        sequentialRoundRobinInsertKeepsAllKeys(25_000L);
    }

    @Test
    void a2_concurrentMapInsertSharedQueueHighParallelFast3b() throws InterruptedException {
        // Many threads, fast inserts, maximum parallelism in the same subtree
        concurrentMapInsertSharedQueuePerf(32, 16000, 1L, 0L);
    }

    @Test
    void concurrentMapInsertPerfMediumParallelSpeed4() throws InterruptedException {
        concurrentMapInsertPerf(16,  1600, 2_500_000L);
    }

    @Test
    void concurrentMapInsertPerfMediumParallelSpeed3() throws InterruptedException {
        concurrentMapInsertPerf(16,  1600, 250_000L);
    }

    @Test
    void concurrentMapInsertAlternatingWaitMediumParallel() throws InterruptedException {
        concurrentMapInsertAlternatingWaitPerf(8, 1600, 8_000L, 0L);
    }

    @Test
    void concurrentMapInsertAlternatingWaitMediumParallel2() throws InterruptedException {
        concurrentMapInsertAlternatingWaitPerf(16, 1600, 25_000L, 0L);
    }

    @Test
    void a0_concurrentMapInsertSharedQueueHighParallelFast2b() throws InterruptedException {
        // Many threads, fast inserts, maximum parallelism in the same subtree
        concurrentMapInsertSharedQueuePerf(8, 8000, 1L, 0L);
    }

    @Test
    void a1_concurrentMapInsertSharedQueueHighParallelFastMulti3() throws InterruptedException {
        // Multiple threads, fast inserts, maximum parallelism in the same subtree
        concurrentMapInsertSharedQueuePerf(64, 64000, 0L, 0L);
        concurrentMapInsertSharedQueuePerf(64, 64000, 0L, 0L);
        concurrentMapInsertSharedQueuePerf(64, 64000, 0L, 0L);
        concurrentMapInsertSharedQueuePerf(64, 64000, 0L, 0L);
        concurrentMapInsertSharedQueuePerf(64, 64000, 0L, 0L);
        concurrentMapInsertSharedQueuePerf(64, 64000, 0L, 0L);

        concurrentMapInsertSharedQueuePerf(64, 32000, 0L, 0L);
        concurrentMapInsertSharedQueuePerf(64, 32000, 0L, 0L);
        concurrentMapInsertSharedQueuePerf(64, 32000, 0L, 0L);
        concurrentMapInsertSharedQueuePerf(64, 32000, 0L, 0L);
        concurrentMapInsertSharedQueuePerf(64, 32000, 0L, 0L);
        concurrentMapInsertSharedQueuePerf(64, 32000, 0L, 0L);

        concurrentMapInsertSharedQueuePerf(64, 16000, 0L, 0L);
        concurrentMapInsertSharedQueuePerf(64, 16000, 0L, 0L);
        concurrentMapInsertSharedQueuePerf(64, 16000, 0L, 0L);
        concurrentMapInsertSharedQueuePerf(64, 16000, 0L, 0L);
        concurrentMapInsertSharedQueuePerf(64, 16000, 0L, 0L);
        concurrentMapInsertSharedQueuePerf(64, 16000, 0L, 0L);

        concurrentMapInsertSharedQueuePerf(64, 8000, 0L, 0L);
        concurrentMapInsertSharedQueuePerf(64, 8000, 0L, 0L);
        concurrentMapInsertSharedQueuePerf(64, 8000, 0L, 0L);
        concurrentMapInsertSharedQueuePerf(64, 8000, 0L, 0L);
        concurrentMapInsertSharedQueuePerf(64, 8000, 0L, 0L);
        concurrentMapInsertSharedQueuePerf(64, 8000, 0L, 0L);

        concurrentMapInsertSharedQueuePerf(128, 64000, 0L, 0L);
        concurrentMapInsertSharedQueuePerf(128, 64000, 0L, 0L);
        concurrentMapInsertSharedQueuePerf(128, 64000, 0L, 0L);
        concurrentMapInsertSharedQueuePerf(128, 64000, 0L, 0L);
        concurrentMapInsertSharedQueuePerf(128, 64000, 0L, 0L);
        concurrentMapInsertSharedQueuePerf(128, 64000, 0L, 0L);

        concurrentMapInsertSharedQueuePerf(128, 32000, 0L, 0L);
        concurrentMapInsertSharedQueuePerf(128, 32000, 0L, 0L);
        concurrentMapInsertSharedQueuePerf(128, 32000, 0L, 0L);
        concurrentMapInsertSharedQueuePerf(128, 32000, 0L, 0L);
        concurrentMapInsertSharedQueuePerf(128, 32000, 0L, 0L);
        concurrentMapInsertSharedQueuePerf(128, 32000, 0L, 0L);

        concurrentMapInsertSharedQueuePerf(128, 16000, 0L, 0L);
        concurrentMapInsertSharedQueuePerf(128, 16000, 0L, 0L);
        concurrentMapInsertSharedQueuePerf(128, 16000, 0L, 0L);
        concurrentMapInsertSharedQueuePerf(128, 16000, 0L, 0L);
        concurrentMapInsertSharedQueuePerf(128, 16000, 0L, 0L);
        concurrentMapInsertSharedQueuePerf(128, 16000, 0L, 0L);

        concurrentMapInsertSharedQueuePerf(128, 8000, 0L, 0L);
        concurrentMapInsertSharedQueuePerf(128, 8000, 0L, 0L);
        concurrentMapInsertSharedQueuePerf(128, 8000, 0L, 0L);
        concurrentMapInsertSharedQueuePerf(128, 8000, 0L, 0L);
        concurrentMapInsertSharedQueuePerf(128, 8000, 0L, 0L);
        concurrentMapInsertSharedQueuePerf(128, 8000, 0L, 0L);


    }


    @Test
    void concurrentMapInsertPerfHighParallelSpeed99MoreKeysBenchmark() throws InterruptedException {
        concurrentMapInsertPerf(128, 1000, 25_000L);
    }

    @Test
    void concurrentMapInsertWithSlowValueFactoryKeepsAllKeysAndNeverUpdates() throws InterruptedException {
        final Set<Integer> doneThreads = Collections.synchronizedSet(new TreeSet<>());
        final List<Throwable> failures = Collections.synchronizedList(new ArrayList<>());
        final AvlMap<Integer, String> map = new InstrumentedAvlTreeSupport.TestMap<>();

        int numThreads = 128;
        int keysPerThread = 1000;

        ExecutorService executor = Executors.newFixedThreadPool(numThreads);
        for (int threadId = 0; threadId < numThreads; threadId++) {
            final int id = threadId;
            executor.submit(() -> {
                try {
                    int startKey = id * keysPerThread;
                    int endKey = startKey + keysPerThread;
                    for (int key = startKey; key < endKey; key++) {
                        final int keyToInsert = key;
                        map.insertIntoTree(
                                keyToInsert,
                                () -> {
                                    java.util.concurrent.locks.LockSupport.parkNanos(25_000L);
                                    return id + "-value-" + keyToInsert;

                                },
                                existing -> {
                                    throw new AssertionError("duplicate/update path for unique key " + keyToInsert + ": " + existing);
                                }
                        );
                    }
                    doneThreads.add(id);
                }
                catch (Throwable failure) {
                    System.err.println("failure: " + failure.getMessage());
                    failures.add(failure);
                }
            });
        }

        assertTrue(ExecutorTestSupport.shutdownAndAwaitTermination(executor, 360, TimeUnit.SECONDS),
                "AvlTree slow-factory trap test timed out; workers remain active after cancellation");

        System.out.println("concurrentMapInsertWithSlowValueFactoryKeepsAllKeysAndNeverUpdates insert done");

        assertTrue(failures.isEmpty(), () -> "unexpected failure during slow-factory unique inserts: " + failures.get(0));
        assertEquals(numThreads, doneThreads.size(), "worker thread did not finish cleanly");

        int expectedSize = numThreads * keysPerThread;
        assertEquals(expectedSize, map.size(), "AvlTree lost or duplicated keys");

        System.err.println();
        for (int key = 0; key < expectedSize; key++) {
            if (map.findInTree(key) == null){
                System.err.print("mfr missing " + key);
                //List<AvlTree.Node<Integer, String>> list = new LinkedList<>();
                int finalKey = key;
                AvlTraversal.TreeSnapshotable.inOrder(
                        map.getRoot(),
                        key,
                        (current)->{
                            if(! current.key.equals(finalKey)){
                                System.err.println("... this is dead code ...");
                            }
                        }
                );

                System.err.println();
            }
        }
        for (int key = 0; key < expectedSize; key++) {
            assertNotNull(map.findInTree(key), "mfr missing " + key);
        }

        AvlTreeValidator.validateNode(map.getRoot(), null, null, false);
        AvlTreeValidator.validateTree(map);

    }

}
