package com.conetex.structure.avl.test.stress;

import com.conetex.structure.avl.test.AvlTreeConcurrencyInsertWithRotationStressTest;
import com.conetex.structure.avl.test.InstrumentedAvlTreeSupport;
import org.junit.jupiter.api.MethodOrderer;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestMethodOrder;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;

import static com.conetex.structure.avl.test.AvlTreeConcurrencyInsertWithRotationStressTest.runStressTest;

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
public class InsertWithRotationStressTest {

    private static final int DEFAULT_INSERT_THREADS = 8;
    private static final int DEFAULT_UNBALANCE_THREADS = 6;
    private static final int DEFAULT_REBALANCE_THREADS = 3;
    private static final int DEFAULT_PREFILL_KEY_COUNT = 250_000;
    private static final int DEFAULT_OPERATIONS_PER_INSERT_THREAD = 500_000;
    private static final long DEFAULT_TIMEOUT_SECONDS = 360;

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

}
