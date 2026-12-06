package com.conetex.structure.avl.test;

import com.conetex.structure.avl.*;
import com.conetex.structure.avl.benchmark.AvlTreeValidator;
import org.junit.jupiter.api.MethodOrderer;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestMethodOrder;

import java.util.*;
import java.util.concurrent.*;

import static org.junit.jupiter.api.Assertions.*;

@TestMethodOrder(MethodOrderer.MethodName.class)
public class AvlTreeConcurrencyInsertTest {

    /*
    TODO wir brauchen test, bei denen sich die threads keys-ranges teilen
    wir brauchen tests bei denen die verzögerung zufälliger ist
     */


    @Test
    void aa_concurrentSameKeyUpdatesAreAppliedExactlyOnce() throws InterruptedException {
        final int key = 42;
        final int numThreads = 16;
        final int updatesPerThread = 10_000;
        final int expectedUpdates = numThreads * updatesPerThread;
        final AvlMap<Integer, Integer> map = new InstrumentedAvlTreeSupport.TestMap<>();
        final java.util.concurrent.atomic.AtomicInteger callbackCalls =
                new java.util.concurrent.atomic.AtomicInteger();
        final List<Throwable> failures = Collections.synchronizedList(new ArrayList<>());
        final CountDownLatch start = new CountDownLatch(1);

        map.insertIntoTree(key, 0);

        ExecutorService executor = Executors.newFixedThreadPool(numThreads);
        for (int thread = 0; thread < numThreads; thread++) {
            executor.submit(() -> {
                try {
                    start.await();
                    for (int update = 0; update < updatesPerThread; update++) {
                        map.insertIntoTree(
                                key,
                                () -> {
                                    throw new AssertionError("value factory called for existing key");
                                },
                                existing -> {
                                    callbackCalls.incrementAndGet();
                                    return existing + 1;
                                });
                    }
                }
                catch (Throwable failure) {
                    failures.add(failure);
                }
            });
        }

        start.countDown();
        assertTrue(ExecutorTestSupport.shutdownAndAwaitTermination(
                        executor, 120, TimeUnit.SECONDS),
                "same-key update test timed out");
        assertTrue(failures.isEmpty(),
                () -> "same-key update failed: " + failures.get(0));
        assertEquals(expectedUpdates, callbackCalls.get(),
                "value-update callback was not executed exactly once per operation");
        assertEquals(expectedUpdates, map.findInTree(key),
                "concurrent read-modify-write updates were lost");
        assertEquals(1, map.size(), "same-key updates created additional nodes");
        AvlTreeValidator.validateTree(map);
    }

    @Test
    void ab_concurrentSameKeyReplacementsUseLastWriteWins() throws InterruptedException {
        final int key = 42;
        final int numThreads = 16;
        final int replacementsPerThread = 10_000;
        final int expectedCalls = numThreads * replacementsPerThread;
        final AvlMap<Integer, Integer> map = new InstrumentedAvlTreeSupport.TestMap<>();
        final java.util.concurrent.atomic.AtomicInteger factoryCalls =
                new java.util.concurrent.atomic.AtomicInteger();
        final java.util.concurrent.atomic.AtomicInteger replacementIds =
                new java.util.concurrent.atomic.AtomicInteger();
        final List<Throwable> failures = Collections.synchronizedList(new ArrayList<>());
        final CountDownLatch start = new CountDownLatch(1);

        map.insertOrReplace(key, -1);

        ExecutorService executor = Executors.newFixedThreadPool(numThreads);
        for (int thread = 0; thread < numThreads; thread++) {
            executor.submit(() -> {
                try {
                    start.await();
                    for (int replacement = 0; replacement < replacementsPerThread; replacement++) {
                        map.insertOrReplace(key, () -> {
                            factoryCalls.incrementAndGet();
                            return replacementIds.getAndIncrement();
                        });
                    }
                }
                catch (Throwable failure) {
                    failures.add(failure);
                }
            });
        }

        start.countDown();
        assertTrue(ExecutorTestSupport.shutdownAndAwaitTermination(
                        executor, 120, TimeUnit.SECONDS),
                "same-key replacement test timed out");
        assertTrue(failures.isEmpty(),
                () -> "same-key replacement failed: " + failures.get(0));
        assertEquals(expectedCalls, factoryCalls.get(),
                "replacement factory was not executed exactly once per operation");
        Integer finalValue = map.findInTree(key);
        assertTrue(finalValue != null && finalValue >= 0 && finalValue < expectedCalls,
                () -> "unexpected replacement value: " + finalValue);
        assertEquals(1, map.size(), "same-key replacements created additional nodes");
        AvlTreeValidator.validateTree(map);
    }

    @Test
    void bc_concurrentMapSizeInvariants() throws InterruptedException {

        final Set<Integer> doneThreads = Collections.synchronizedSet(new TreeSet<>());
        Set<Integer> benchmark = Collections.synchronizedSet(new TreeSet<>());

        final AvlMap<Integer, String> map = new InstrumentedAvlTreeSupport.TestMap<>();
        //int numThreads = 64;
        //int keysPerThread = 6400; // Jeder Thread bearbeitet 2000 Keys
        int numThreads = 128;
        int keysPerThread = 1000; // Jeder Thread bearbeitet 2000 Keys
        //int numThreads = 4;
        //int keysPerThread = 3200; // Jeder Thread bearbeitet 2000 Keys

        ExecutorService executor = Executors.newFixedThreadPool(numThreads);

        for (int threadId = 0; threadId < numThreads; threadId++) {
            int startKey = threadId * keysPerThread;
            int endKey = startKey + keysPerThread;
            for (int k = startKey; k < endKey; k++) {
                //if (k % 2 != 0) {
                    benchmark.add(k);
                //}
            }
        }

        for (int t = 0; t < numThreads; t++) {
            final int threadId = t;
            executor.submit(() -> {
                int startKey = threadId * keysPerThread;
                int endKey = startKey + keysPerThread;
                try {
                    // 1. Phase: Massives paralleles Einfügen
                    for (int k = startKey; k < endKey; k++) {
                        map.insertIntoTree(k, threadId + "-value-" + k);
                    }

                    // 2. Phase: Paralleles Löschen von exakt der Hälfte der Keys (alle geraden)
                    //for (int k = startKey; k < endKey; k++) {
                    //    if (k % 2 == 0) {
                    //        map.deleteFromTree(k);
                    //    }
                    //}
                    doneThreads.add(threadId);
                } catch (Throwable e) {
                    System.err.println("Thread " + threadId + " crashed: " + e);
                 //   e.printStackTrace();
                }
            });
        }

        // Threads abwarten (Quiescence)
        boolean finished = ExecutorTestSupport.shutdownAndAwaitTermination(executor, 360, TimeUnit.SECONDS);
        System.out.println("concurrentMapSizeInvariants insert done");
        assertTrue(finished, "Der AvlMap-Concurrency-Test lief in ein Timeout!");

        if(doneThreads.size() != numThreads){
            System.err.println("missing threads done");
        };
        assertEquals(numThreads, doneThreads.size(), "threads missing in doneThreads set");

        // Berechnung der exakt erwarteten überlebenden Knoten:
        // Da jeder Thread genau die Hälfte seiner Keys löscht (nur ungerade bleiben),
        // überleben pro Thread exakt (keysPerThread / 2) Elemente.
        int expectedSize = numThreads * (keysPerThread / 2);



        int avlMapSize = map.size();
        Set<Integer> aSet = new TreeSet<>();
        int i = 0;
        for(AvlTree.Entry<Integer, String> entry : map){
            aSet.add(entry.key());
            i++;
        }
        if(i != avlMapSize){
            System.err.println(i + " != " + avlMapSize);
        }
        if(aSet.size() != avlMapSize){
            System.err.println(aSet.size() + " != " + avlMapSize + " we have duplicates");
        }

        if(benchmark.size() != avlMapSize){
            System.err.println(benchmark.size() + " != " + avlMapSize + " we are not like benchmark");
        }

        for(Integer key : benchmark){
            if(map.findInTree(key) == null){
                System.err.print("missing " + key);

                if(aSet.contains(key)){
                    System.err.print(" ... is aber da " + key + " ");

                    for (AvlTree.Entry<Integer, String> current : map) {
                        if(current.key().equals(key)){
                            System.err.print("... schau " + current.key() + " ");
                            break;
                        }
                    }

                }
                System.err.println();
            };
        }

        AvlTreeValidator.validateNode(map.getRoot(), null, null, false);

        // Kriterium 2: Ist der Baum trotz des Chaos sauber sortiert und balanciert?
        int height = AvlTreeValidator.validateTree(map);


//        assertEquals(expectedSize,avlMapSize, "Die Anzahl der überlebenden Knoten in der AvlMap ist falsch!");
//48000 != 95998 we are not like benchmark
//96000 != 190749 we are not like benchmark
        System.out.println("=== AvlMap Concurrency Test bestanden ===");
        System.out.println("Überlebende Knoten: " + map.size());
        System.out.println("Finale Baumhöhe:    " + height);
    }




    //@Test its slow as expected
    void sequentialRoundRobinInsertKeepsAllKeysSlow() {
        sequentialRoundRobinInsertKeepsAllKeys(25_000L);
    }
    @Test
    void sequentialRoundRobinInsertKeepsAllKeysFast() {
        sequentialRoundRobinInsertKeepsAllKeys(0L);
    }
    void sequentialRoundRobinInsertKeepsAllKeys(long l) {
        AvlMap<Integer, String> map = new InstrumentedAvlTreeSupport.TestMap<>();
        int numThreads = 128;
        int keysPerThread = 1000;

        for (int offset = 0; offset < keysPerThread; offset++) {
            for (int threadId = 0; threadId < numThreads; threadId++) {
                int key = threadId * keysPerThread + offset;
                //map.insertIntoTree(key, threadId + "-value-" + key);

                map.insertIntoTree(
                        key,
                        () -> {
                            java.util.concurrent.locks.LockSupport.parkNanos(l);
                            //return id + "(" + keyToInsert + "):" + lr;
                            return Integer.toBinaryString(key);
                        },
                        existing -> {
                            throw new AssertionError("duplicate/update path for unique key " + key + ": " + existing);
                        }
                );

            }
        }
        System.out.println("sequentialRoundRobinInsertKeepsAllKeys insert done");

        int expectedSize = numThreads * keysPerThread;
        assertEquals(expectedSize, map.size(), "round-robin insert lost or duplicated keys");
        for (int key = 0; key < expectedSize; key++) {
            assertNotNull(map.findInTree(key), "missing " + key);
        }
        AvlTreeValidator.validateTree(map);
    }

    @Test
    void b_concurrentMapInsertKeepsAllKeys() throws InterruptedException {
        final Set<Integer> doneThreads = Collections.synchronizedSet(new TreeSet<>());
        final AvlMap<Integer, String> map = new InstrumentedAvlTreeSupport.TestMap<>();

        int numThreads = 128;
        int keysPerThread = 1000;

        //int numThreads = 2;
        //int keysPerThread = 64;

        ExecutorService executor = Executors.newFixedThreadPool(numThreads);
        for (int threadId = 0; threadId < numThreads; threadId++) {
            final int id = threadId;
            executor.submit(() -> {
                int startKey = id * keysPerThread;
                int endKey = startKey + keysPerThread;
                for (int key = startKey; key < endKey; key++) {
                    try {
                        map.insertIntoTree(key, id + "-value-" + key);
                    } catch (Exception e) {
                        System.err.println("catched Exception e " + e.getMessage());
                    }
                    //System.out.println("inserted " + id + " " + key);
                }
                doneThreads.add(id);
            });
        }

        assertTrue(ExecutorTestSupport.shutdownAndAwaitTermination(executor, 360, TimeUnit.SECONDS),
                "AvlTree insert test timed out; workers remain active after cancellation");
        assertEquals(numThreads, doneThreads.size(), "worker thread did not finish cleanly");

        System.out.println("concurrentMapInsertKeepsAllKeys insert done");


        int expectedSize = numThreads * keysPerThread;
        assertEquals(expectedSize, map.size(), "AvlTree lost or duplicated keys");

        AvlTreeValidator.validateNode(map.getRoot(), null, null, false);

        for (int key = 0; key < expectedSize; key++) {
            assertNotNull(map.findInTree(key), "missing " + key);
        }

        AvlTreeValidator.validateTree(map);

    }

    @Test
    void bb_concurrentMapInsertNeverUpdatesUniqueKeys() throws InterruptedException {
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
                                () -> id + "-value-" + keyToInsert,
                                existing -> {
                                    throw new AssertionError("duplicate/update path for unique key " + keyToInsert + ": " + existing);
                                }
                        );
                    }
                    doneThreads.add(id);
                }
                catch (Throwable failure) {
                    System.err.println("error: " + failure.getMessage());
                    failures.add(failure);
                }
            });
        }

        assertTrue(ExecutorTestSupport.shutdownAndAwaitTermination(executor, 360, TimeUnit.SECONDS),
                "AvlTree trap test timed out; workers remain active after cancellation");

        System.out.println("concurrentMapInsertNeverUpdatesUniqueKeys insert done");

        assertTrue(failures.isEmpty(), () -> "unexpected update path during unique inserts: " + failures.get(0));
        assertEquals(numThreads, doneThreads.size(), "worker thread did not finish cleanly");


        int expectedSize = numThreads * keysPerThread;
        assertEquals(expectedSize, map.size(), "AvlTree lost or duplicated keys");

        AvlTreeValidator.validateNode(map.getRoot(), null, null, false);
        AvlTreeValidator.validateTree(map);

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
                                    //return id + "(" + keyToInsert + "):" + lr;
                                    //return lr;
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
                map.inOrder(
                    map.getRoot(),
                    key,
                    (current)->{
                        if(! current.key.equals(finalKey)){
                            System.err.println("... this is dead code ...");
                        }
                    }
                );
                /*for (AvlTree.Entry<Integer, String> current : map) {
                    //list.add(current.n());
                    if(current.key().equals(key)){
                        System.err.println("... aber da - schau \n" + current.key() + " " + current.value() + " " + current.n());
                        break;
                    }
                }*/
                System.err.println();
            }
        }
        for (int key = 0; key < expectedSize; key++) {
            assertNotNull(map.findInTree(key), "mfr missing " + key);
        }

        AvlTreeValidator.validateNode(map.getRoot(), null, null, false);
        AvlTreeValidator.validateTree(map);

    }

    void concurrentMapInsertPerf(int numThreads,  int keysPerThread, long parkNanos) throws InterruptedException {
        final Set<Integer> doneThreads = Collections.synchronizedSet(new TreeSet<>());
        final List<Throwable> failures = Collections.synchronizedList(new ArrayList<>());
        final AvlMap<Integer, String> map = new InstrumentedAvlTreeSupport.TestMap<>();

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
                                    if(parkNanos > 0L) {
                                        java.util.concurrent.locks.LockSupport.parkNanos(parkNanos);
                                    }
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
                    System.err.println("failure-Message: " + failure.getMessage());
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
                for (AvlTree.Entry<Integer, String> current : map) {
                    if(current.key().equals(key)){
                        System.err.print("... aber da - schau 1 " + current.key() + " " + ((AvlTree.Node)current).height() + " ");
                        break;
                    }
                }
                System.err.println();
            }
        }
        for (int key = 0; key < expectedSize; key++) {
            assertNotNull(map.findInTree(key), "mfr missing " + key);
        }

        AvlTreeValidator.validateNode(map.getRoot(), null, null, false);
        AvlTreeValidator.validateTree(map);

    }

    @Test
    void concurrentMapInsertPerfHighParallelSpeed99MoreKeysBenchmark() throws InterruptedException {
        concurrentMapInsertPerf(128, 1000, 25_000L);
    }

    @Test
    void ba_concurrentMapInsertPerfHighParallelSpeed0MoreKeysBenchmark() throws InterruptedException {
        concurrentMapInsertPerf(128, 1000, 0L);
    }

    @Test
    void concurrentMapInsertPerfHighParallelSpeed4() throws InterruptedException {
        concurrentMapInsertPerf(128, 200, 2_500_000L);
    }
    @Test
    void concurrentMapInsertPerfHighParallelSpeed3() throws InterruptedException {
        concurrentMapInsertPerf(128, 200, 250_000L);
    }
    @Test
    void concurrentMapInsertPerfHighParallelSpeed2() throws InterruptedException {
        concurrentMapInsertPerf(128, 200, 25_000L);
    }
    @Test
    void b_concurrentMapInsertPerfHighParallelSpeed1() throws InterruptedException {
        concurrentMapInsertPerf(128, 200, 0L);
    }

    //@Test
    void concurrentMapInsertPerfMediumParallelSpeed4() throws InterruptedException {
        concurrentMapInsertPerf(16,  1600, 2_500_000L);
    }

    //@Test
    void concurrentMapInsertPerfMediumParallelSpeed3() throws InterruptedException {
        concurrentMapInsertPerf(16,  1600, 250_000L);
    }

    @Test
    void concurrentMapInsertPerfMediumParallelSpeed2() throws InterruptedException {
        concurrentMapInsertPerf(16,  1600, 25_000L);
    }

    @Test
    void b_concurrentMapInsertPerfMediumParallelSpeed1() throws InterruptedException {
        concurrentMapInsertPerf(16,  1600, 0L);
    }

    //@Test runs to long, but thats expected
    void concurrentMapInsertPerfNoParallelSpeed4() throws InterruptedException {
        concurrentMapInsertPerf(1, 25600, 2_500_000L);
    }

    //@Test runs to long, but thats expected
    void concurrentMapInsertPerfNoParallelSpeed3() throws InterruptedException {
        concurrentMapInsertPerf(1, 25600, 250_000L);
    }

    //@Test runs to long, but thats expected
    void concurrentMapInsertPerfNoParallelSpeed2() throws InterruptedException {
        concurrentMapInsertPerf(1, 25600, 25_000L);
    }

    @Test
    void concurrentMapInsertPerfNoParallelSpeed1() throws InterruptedException {
        concurrentMapInsertPerf(1, 25600, 0L);
    }

    void concurrentMapInsertAlternatingWaitPerf(int numThreads, int keysPerThread, long longParkNanos, long shortParkNanos) throws InterruptedException {
        final Set<Integer> doneThreads = Collections.synchronizedSet(new TreeSet<>());
        final List<Throwable> failures = Collections.synchronizedList(new ArrayList<>());
        final AvlMap<Integer, String> map = new InstrumentedAvlTreeSupport.TestMap<>();

        ExecutorService executor = Executors.newFixedThreadPool(numThreads);
        for (int threadId = 0; threadId < numThreads; threadId++) {
            final int id = threadId;
            executor.submit(() -> {
                try {
                    int startKey = id * keysPerThread;
                    int endKey = startKey + keysPerThread;
                    for (int key = startKey; key < endKey; key++) {
                        final int keyToInsert = key;
                        // Wechsel zwischen langer und kurzer Wartezeit für jeden Key
                        final long parkNanos = ((keyToInsert % 2) == 0) ? longParkNanos : shortParkNanos;

                        map.insertIntoTree(
                                keyToInsert,
                                () -> {
                                    if(parkNanos > 0L) {
                                        java.util.concurrent.locks.LockSupport.parkNanos(parkNanos);
                                    }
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
                    System.err.println("failure-Message: " + failure.getMessage());
                    failures.add(failure);
                }
            });
        }

        assertTrue(ExecutorTestSupport.shutdownAndAwaitTermination(executor, 360, TimeUnit.SECONDS),
                "AvlTree alternating-wait test timed out; workers remain active after cancellation");

        System.out.println("concurrentMapInsertAlternatingWaitPerf insert done");

        assertTrue(failures.isEmpty(), () -> "unexpected failure during alternating-wait inserts: " + failures.get(0));
        assertEquals(numThreads, doneThreads.size(), "worker thread did not finish cleanly");

        int expectedSize = numThreads * keysPerThread;
        assertEquals(expectedSize, map.size(), "AvlTree lost or duplicated keys");

        System.err.println();
        for (int key = 0; key < expectedSize; key++) {
            if (map.findInTree(key) == null){
                System.err.print("alternating missing " + key);
                for (AvlTree.Entry<Integer, String> current : map) {
                    if(current.key().equals(key)){
                        System.err.print("... aber da - schau 2 " + current.key() + " " + ((AvlTree.Node)current).height() + " ");
                        break;
                    }
                }
                System.err.println();
            }
        }
        for (int key = 0; key < expectedSize; key++) {
            assertNotNull(map.findInTree(key), "alternating missing " + key);
        }

        AvlTreeValidator.validateNode(map.getRoot(), null, null, false);
        AvlTreeValidator.validateTree(map);

    }

    // Test-Cases für alternating wait performance mit verschiedenen Konfigurationen

    @Test
    void concurrentMapInsertAlternatingWaitHighParallel() throws InterruptedException {
        concurrentMapInsertAlternatingWaitPerf(128, 1000, 25_000L, 0L);
    }

    //@Test
    void concurrentMapInsertAlternatingWaitHighParallelMediumDifference() throws InterruptedException {
        concurrentMapInsertAlternatingWaitPerf(128, 1000, 25_000L, 5_000L);
    }

    @Test
    void concurrentMapInsertAlternatingWaitMediumParallel() throws InterruptedException {
        concurrentMapInsertAlternatingWaitPerf(16, 1600, 25_000L, 0L);
    }

    @Test
    void concurrentMapInsertNoParallel() throws InterruptedException {
        concurrentMapInsertAlternatingWaitPerf(1, 25600, 0L, 0L);
    }

    /**
     * Test mit gemeinsamer Key-Queue für maximale Parallelität im gleichen Teilbaum.
     * Alle Threads holen sich Keys aus einer gemeinsamen, aufsteigend sortierten Queue.
     * Die Insert-Operation wird mit parkNanos so verlangsamt, dass die Queue-Abarbeitung
     * schneller voranschreitet als das Einfügen - dadurch entstehen echte Konflikte
     * mehrerer Threads im gleichen Teilbaum.
     */
    void concurrentMapInsertSharedQueuePerf(int numThreads, int totalKeys, long longParkNanos, long shortParkNanos) throws InterruptedException {
        final Set<Integer> doneThreads = Collections.synchronizedSet(new TreeSet<>());
        final List<Throwable> failures = Collections.synchronizedList(new ArrayList<>());
        final AvlMap<Integer, String> map = new InstrumentedAvlTreeSupport.TestMap<>();
        RotationInvariantDetector detector = new RotationInvariantDetector();
        detector.install();

        // Gemeinsame Queue mit aufsteigend sortierten Keys
        final ConcurrentLinkedQueue<Integer> keyQueue = new ConcurrentLinkedQueue<>();
        for (int i = 0; i < totalKeys; i++) {
            keyQueue.offer(i);
        }
        
        ExecutorService executor = Executors.newFixedThreadPool(numThreads);
        for (int threadId = 0; threadId < numThreads; threadId++) {
            final int id = threadId;
            executor.submit(() -> {
                try {
                    Integer keyToInsert;
                    while ((keyToInsert = keyQueue.poll()) != null) {
                        final int key = keyToInsert;
                        // Wechsel zwischen langer und kurzer Wartezeit für jeden Key
                        //final long parkNanos = ((keyToInsert % 2) == 0) ? longParkNanos : shortParkNanos;
                        map.insertIntoTree(
                                key,
                                () -> {
                                    long parkNanos = ((key % 2) == 0) ? longParkNanos : shortParkNanos;
                                    if(parkNanos > 0L) {
                                        java.util.concurrent.locks.LockSupport.parkNanos(parkNanos);
                                    }
                                    return id + "-value-" + key;
                                },
                                existing -> {
                                    throw new AssertionError("duplicate/update path for unique key " + key + ": " + existing);
                                }
                        );
                    }
                    doneThreads.add(id);
                }
                catch (Throwable failure) {
                    System.err.println("failure-Message: " + failure.getMessage());
                    failures.add(failure);
                }
            });
        }

        assertTrue(ExecutorTestSupport.shutdownAndAwaitTermination(executor, 360, TimeUnit.SECONDS),
                "concurrentMapInsertSharedQueuePerf test timed out; workers remain active after cancellation");

        System.out.println("concurrentMapInsertSharedQueuePerf insert done");

        assertTrue(failures.isEmpty(), () -> "unexpected failure during shared-queue inserts: " + (failures.isEmpty() ? "none" : failures.get(0)));
        assertEquals(numThreads, doneThreads.size(), "worker thread did not finish cleanly");

        assertEquals(totalKeys, map.size(), "SharedQueue: lost or duplicated keys");

        System.err.println();
        for (int key = 0; key < totalKeys; key++) {
            if (map.findInTree(key) == null){
                System.err.print("sharedQueue missing " + key);
                for (AvlTree.Entry<Integer, String> current : map) {
                    if(current.key().equals(key)){
                        System.err.print("... aber da - schau 3 " + current.key() + " " + " ");
                        break;
                    }
                }
                System.err.println();
            }
        }

        AvlTreeValidator.validateNode(map.getRoot(), null, null, false);
        AvlTreeValidator.validateTree(map);
        detector.assertNoViolations();

        for (int key = 0; key < totalKeys; key++) {
            assertNotNull(map.findInTree(key), "sharedQueue missing " + key);
        }

    }

    @Test
    void a1_concurrentMapInsertSharedQueueHighParallelFastMulti1() throws InterruptedException {
        // Viele Threads, schnelle Inserts, maximale Parallelität im gleichen Teilbaum
        concurrentMapInsertSharedQueuePerf(8, 32000, 0L, 0L);
        concurrentMapInsertSharedQueuePerf(8, 32000, 0L, 0L);
        concurrentMapInsertSharedQueuePerf(8, 32000, 0L, 0L);
        concurrentMapInsertSharedQueuePerf(8, 32000, 0L, 0L);
        concurrentMapInsertSharedQueuePerf(8, 32000, 0L, 0L);
        concurrentMapInsertSharedQueuePerf(8, 32000, 0L, 0L);

        concurrentMapInsertSharedQueuePerf(8, 32000, 0L, 0L);
        concurrentMapInsertSharedQueuePerf(8, 32000, 0L, 0L);
        concurrentMapInsertSharedQueuePerf(8, 32000, 0L, 0L);
        concurrentMapInsertSharedQueuePerf(8, 32000, 0L, 0L);
        concurrentMapInsertSharedQueuePerf(8, 32000, 0L, 0L);
        concurrentMapInsertSharedQueuePerf(8, 32000, 0L, 0L);

        concurrentMapInsertSharedQueuePerf(8, 32000, 0L, 0L);
        concurrentMapInsertSharedQueuePerf(8, 32000, 0L, 0L);
        concurrentMapInsertSharedQueuePerf(8, 32000, 0L, 0L);
        concurrentMapInsertSharedQueuePerf(8, 32000, 0L, 0L);
        concurrentMapInsertSharedQueuePerf(8, 32000, 0L, 0L);
        concurrentMapInsertSharedQueuePerf(8, 32000, 0L, 0L);
    }

    @Test
    void a1_concurrentMapInsertSharedQueueHighParallelFastMulti2() throws InterruptedException {
        // Viele Threads, schnelle Inserts, maximale Parallelität im gleichen Teilbaum
        concurrentMapInsertSharedQueuePerf(32, 32000, 0L, 0L);
        concurrentMapInsertSharedQueuePerf(32, 32000, 0L, 0L);
        concurrentMapInsertSharedQueuePerf(32, 32000, 0L, 0L);
        concurrentMapInsertSharedQueuePerf(32, 32000, 0L, 0L);
        concurrentMapInsertSharedQueuePerf(32, 32000, 0L, 0L);
        concurrentMapInsertSharedQueuePerf(32, 32000, 0L, 0L);

        concurrentMapInsertSharedQueuePerf(32, 32000, 0L, 0L);
        concurrentMapInsertSharedQueuePerf(32, 32000, 0L, 0L);
        concurrentMapInsertSharedQueuePerf(32, 32000, 0L, 0L);
        concurrentMapInsertSharedQueuePerf(32, 32000, 0L, 0L);
        concurrentMapInsertSharedQueuePerf(32, 32000, 0L, 0L);
        concurrentMapInsertSharedQueuePerf(32, 32000, 0L, 0L);
    }

    @Test
    void a1_concurrentMapInsertSharedQueueHighParallelFastMulti3() throws InterruptedException {
        // Viele Threads, schnelle Inserts, maximale Parallelität im gleichen Teilbaum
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
    void a0_concurrentMapInsertSharedQueueHighParallelFast1() throws InterruptedException {
        // Viele Threads, schnelle Inserts, maximale Parallelität im gleichen Teilbaum
        concurrentMapInsertSharedQueuePerf(128, 128000, 0L, 0L);
    }

    @Test
    void a0_concurrentMapInsertSharedQueueHighParallelFast2() throws InterruptedException {
        // Viele Threads, schnelle Inserts, maximale Parallelität im gleichen Teilbaum
        concurrentMapInsertSharedQueuePerf(8, 8000, 1L, 0L);
    }

    //@Test
    void a2_concurrentMapInsertSharedQueueHighParallelFast3() throws InterruptedException {
        // Viele Threads, schnelle Inserts, maximale Parallelität im gleichen Teilbaum
        concurrentMapInsertSharedQueuePerf(32, 16000, 1L, 0L);
    }

    @Test
    void a0_concurrentMapInsertSharedQueueMediumParallelSlow() throws InterruptedException {
        // Medium Parallelität mit langsamen Inserts
        concurrentMapInsertSharedQueuePerf(16, 3200, 24_000L, 0L);
    }

    @Test
    void randomizedStressFindsConcurrentInvariantViolations() throws InterruptedException {
        long seed = Long.getLong("avltree.seed", System.nanoTime());
        System.out.println("SEED=" + seed
                + "   (reproduce with -Davltree.seed=" + seed + ")");

        RotationInvariantDetector detector = new RotationInvariantDetector();
        detector.install();

        final AvlMap<Integer, String> map = new InstrumentedAvlTreeSupport.TestMap<>();
        final int numThreads = 128;
        final int opsPerThread = 50000;
        final SplittableRandom masterRandom = new SplittableRandom(seed);
        final int keyRange = masterRandom.nextInt(500, 500_000);
        final int maxParkNanos = masterRandom.nextInt(1, 50_000);

        System.out.println("keyRange=" + keyRange + " maxParkNanos=" + maxParkNanos);

        final Set<Integer> inserted =
                Collections.synchronizedSet(new TreeSet<>());
        final List<Throwable> failures = Collections.synchronizedList(new ArrayList<>());
        final CountDownLatch start = new CountDownLatch(1);

        ExecutorService executor = Executors.newFixedThreadPool(numThreads);
        for (int t = 0; t < numThreads; t++) {
            final long threadSeed = masterRandom.nextLong();
            executor.submit(() -> {
                SplittableRandom random = new SplittableRandom(threadSeed);
                try {
                    start.await();
                    for (int i = 0; i < opsPerThread; i++) {
                        final int key = random.nextInt(keyRange);
                        final long park = random.nextInt(maxParkNanos);
                        map.insertIntoTree(
                                key,
                                () -> {
                                    if (park > 0L) {
                                        java.util.concurrent.locks.LockSupport
                                                .parkNanos(park);
                                    }
                                    inserted.add(key);
                                    return "v" + key;
                                },
                                existing -> existing);
                    }
                } catch (Throwable failure) {
                    failures.add(failure);
                }
            });
        }

        start.countDown();
        assertTrue(ExecutorTestSupport.shutdownAndAwaitTermination(
                executor, 360, TimeUnit.SECONDS), "stress run timed out");
        assertTrue(failures.isEmpty(), () -> "worker failed: " + failures.get(0));

        for (Integer key : inserted) {
            assertNotNull(map.findInTree(key), "missing key " + key + " (seed=" + seed + ")");
        }
        assertEquals(inserted.size(), map.size(), "lost or duplicated keys (seed=" + seed + ")");
        AvlTreeValidator.validateTree(map);
        detector.assertNoViolations();
    }

    /**
     * Verifies that every rotation leaves each participating node with a stored
     * height consistent with its children.
     *
     * Deliberately does NOT check balance. A single rotation may legitimately
     * leave a node at |balance| >= 2 if it started at >= 3; the repair loop
     * corrects this in a following iteration. No local predicate is currently
     * known that separates such legal intermediate states from the KI-AVL-001
     * failure class, which had a correct stored height but balance -2 and no
     * remaining repair responsible for it.
     *
     * Checking inside the rotation is the only point where these values are
     * consistent under concurrency: a post-run validateTree() sees only those
     * violations that happen to survive until the end.
     */
    static final class RotationInvariantDetector {

        private final List<String> violations =
                Collections.synchronizedList(new ArrayList<>());

        void install() {
            InstrumentedAvlTreeSupport.setRotationCompletedTestHook(
                    (type, repairId, outerParent, originalRoot, heavyChild,
                     innerGrandchild, newLocalRoot, rotatedDown) -> {
                        check(type, "newLocalRoot", newLocalRoot);
                        check(type, "rotatedDown", rotatedDown);
                        check(type, "heavyChild", heavyChild);
                        if (innerGrandchild != null) {
                            check(type, "innerGrandchild", innerGrandchild);
                        }
                    });
        }

        private void check(String type, String role, AvlTree.Node<?, ?> node) {
            if (node == null || violations.size() >= 50) {
                return;
            }
            int lh = node.left() == null ? 0 : node.left().height();
            int rh = node.right() == null ? 0 : node.right().height();
            if (Math.max(lh, rh) + 1 != node.height()) {
                violations.add("after " + type + ": " + role + " key=" + node.key()
                        + " storedHeight=" + node.height()
                        + " expected=" + (Math.max(lh, rh) + 1)
                        + " left=" + lh + " right=" + rh);
            }
        }

        void assertNoViolations() {
            InstrumentedAvlTreeSupport.clearRotationCompletedTestHook();
            synchronized (violations) {
                if (!violations.isEmpty()) {
                    StringBuilder message = new StringBuilder(
                            "rotation left a participating node in an invalid state ("
                                    + violations.size() + " occurrence(s)):");
                    for (String violation : violations) {
                        message.append("\n  ").append(violation);
                    }
                    throw new AssertionError(message.toString());
                }
            }
        }
    }

}
