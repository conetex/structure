package com.conetex.structure.avl.test;

import com.conetex.structure.avl.*;
import com.conetex.structure.avl.benchmark.AvlTreeValidator;
import org.junit.jupiter.api.MethodOrderer;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestMethodOrder;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

@TestMethodOrder(MethodOrderer.MethodName.class)
public class NonDeterministicDeleteTest {

    @Test
    void concurrentStressMultiShortRuns() throws Exception {
        int numThreads = 32;
        int operationsPerThread = 10_000;
        int numOfValues = 50;
        concurrentStress(numThreads, operationsPerThread, numOfValues, 45, 45, 10);
        concurrentStress(numThreads, operationsPerThread, numOfValues, 45, 45, 10);
        concurrentStress(numThreads, operationsPerThread, numOfValues, 45, 45, 10);
        concurrentStress(numThreads, operationsPerThread, numOfValues, 45, 45, 10);
        concurrentStress(numThreads, operationsPerThread, numOfValues, 45, 45, 10);
        concurrentStress(numThreads, operationsPerThread, numOfValues, 45, 45, 10);
    }



    public static void concurrentStress(int numThreads, int operationsPerThread, int numOfValues, int insertPerCent, int deletePerCent, int findPerCent) throws Exception {
        // Takes about 14–16 seconds without deletion.


        assertEquals(100,insertPerCent + deletePerCent + findPerCent, "insertPerCent + deletePerCent + findPerCent is not 100. it is " + (insertPerCent + deletePerCent + findPerCent));

        AvlSet<Integer> tree = new AvlSet<>();
        //int numThreads = 64;
        //int operationsPerThread = 2_000_000;

        java.util.concurrent.ExecutorService executor = java.util.concurrent.Executors.newFixedThreadPool(numThreads);
        java.util.concurrent.CountDownLatch latch = new java.util.concurrent.CountDownLatch(numThreads);

        // A thread-safe list for collecting any exceptions thrown by the threads
        List<Throwable> exceptions = java.util.Collections.synchronizedList(new ArrayList<>());

        // START THE CONTINUOUS WORKLOAD
        for (int i = 0; i < numThreads; i++) {
            final int threadIndex = i;
            executor.submit(() -> {
                try {
                    java.util.Random random = new java.util.Random(0x5A17L ^ threadIndex);
                    for (int j = 0; j < operationsPerThread; j++) {
                        int val = random.nextInt(numOfValues);
                        int op = random.nextInt(100);

                        if (op < insertPerCent) {
                            tree.insertIntoTree(val);
                        } else if (op < insertPerCent + deletePerCent) {
                            tree.delete(val);
                        } else {
                            tree.findInTree(val);
                        }
                    }
                } catch (Throwable t) {
                    exceptions.add(t);
                    System.err.println("Message: " + t.getMessage());
                } finally {
                    latch.countDown();
                }
            });
        }

        // Wait for all threads to finish (timeout guards against deadlocks)
        boolean completed = latch.await(480, java.util.concurrent.TimeUnit.SECONDS);
        boolean terminated = ExecutorTestSupport.shutdownAndAwaitTermination(
                executor, completed ? 30 : 0, java.util.concurrent.TimeUnit.SECONDS);

        System.out.println("concurrentStress insert done");

        // 1. Failure check: did everything complete?
        assertTrue(completed, "The test deadlocked (timeout exceeded)!");
        assertTrue(terminated, "Workers are still running after cancellation; the tree will not be checked");
        if (!exceptions.isEmpty()) {
            Throwable first = exceptions.get(0);
            fail("Worker exception: " + first.getClass().getName()
                    + ": " + first.getMessage(), first);
        }

        // 2. Invariant check: is the search tree still structurally intact after the concurrent workload?
        // Use the regular iterator to check that the ordering remains strictly ascending
        // and that no nodes were lost.
        Integer prev = null;
        int count = 0;
        for (Integer current : tree) {
            if (prev != null) {
                if (current <= prev) {
                    System.err.println("BST invariant violated! The tree is no longer correctly ordered. " + prev + " is not less than " + current);
                }
                assertTrue(current > prev, "BST invariant violated! The tree is no longer correctly ordered. " + prev + " is not less than " + current);
            }
            prev = current;
            count++;
        }

        AvlTreeValidator.validateStrict(tree);
        System.out.println("Stress test succeeded! Surviving nodes in the tree: " + count);
    }

}
