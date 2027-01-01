package com.conetex.structure.avl.test.stress;

import com.conetex.structure.avl.test.AvlTreeMixedOperationsStressTest;
import org.junit.jupiter.api.MethodOrderer;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestMethodOrder;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;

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
public class MixedOperationsStressTest {

    @Test
    void benchmarkEquivalentInsertDeleteReportsFirstFalseNegative10times() throws Exception {
        AvlTreeMixedOperationsStressTest test = new AvlTreeMixedOperationsStressTest();
        for (int i = 0; i < 10; i++) {
            test.benchmarkEquivalentInsertDeleteReportsFirstFalseNegative();
        }
    }

}
