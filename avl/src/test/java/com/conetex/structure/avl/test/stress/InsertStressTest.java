package com.conetex.structure.avl.test.stress;

import org.junit.jupiter.api.MethodOrderer;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestMethodOrder;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;

import static com.conetex.structure.avl.test.AvlTreeConcurrencyInsertTest.*;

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
        // Viele Threads, schnelle Inserts, maximale Parallelität im gleichen Teilbaum
        concurrentMapInsertSharedQueuePerf(8, 8000, 1L, 0L);
    }

    //@Test
    void a2_concurrentMapInsertSharedQueueHighParallelFast3() throws InterruptedException {
        // Viele Threads, schnelle Inserts, maximale Parallelität im gleichen Teilbaum
        concurrentMapInsertSharedQueuePerf(32, 16000, 1L, 0L);
    }

    @Test
    void concurrentMapInsertPerfMediumParallelSpeed2() throws InterruptedException {
        concurrentMapInsertPerf(16,  1600, 25_000L);
    }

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
    void concurrentMapInsertPerfHighParallelSpeed99MoreKeysBenchmark() throws InterruptedException {
        concurrentMapInsertPerf(128, 1000, 25_000L);
    }

}
