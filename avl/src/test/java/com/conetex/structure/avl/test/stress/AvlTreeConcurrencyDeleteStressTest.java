package com.conetex.structure.avl.test.stress;

import com.conetex.structure.avl.test.NonDeterministicDeleteTest;
import org.junit.jupiter.api.MethodOrderer;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestMethodOrder;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;

import static com.conetex.structure.avl.test.NonDeterministicDeleteTest.concurrentStress;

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
public class AvlTreeConcurrencyDeleteStressTest {

    @Test
    void concurrentStressLongRun() throws Exception {
        int numThreads = 64;
        int operationsPerThread = 1_000_000;
        int numOfValues = 50;
        concurrentStress(numThreads, operationsPerThread, numOfValues, 40, 40, 20);
    }

    @Test
    void concurrentStressBalanced() throws Exception {
        int numThreads = 128;
        int operationsPerThread = 100_000;
        int numOfValues = 50;
        concurrentStress(numThreads, operationsPerThread, numOfValues, 40, 40, 20);
    }

    @Test
    void concurrentStressInsertHeavy() throws Exception {
        int numThreads = 128;
        int operationsPerThread = 100_000;
        int numOfValues = 50;
        concurrentStress(numThreads, operationsPerThread, numOfValues, 70, 20, 10);
    }

    @Test
    void concurrentStressDeleteHeavy() throws Exception {
        int numThreads = 128;
        int operationsPerThread = 100_000;
        int numOfValues = 50;
        concurrentStress(numThreads, operationsPerThread, numOfValues, 20, 70, 10);
    }

}
