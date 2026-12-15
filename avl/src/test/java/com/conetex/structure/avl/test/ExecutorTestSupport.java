package com.conetex.structure.avl.test;

import java.util.concurrent.ExecutorService;
import java.util.concurrent.TimeUnit;

public final class ExecutorTestSupport {

    private static final long FORCED_SHUTDOWN_WAIT_SECONDS = 30;

    private ExecutorTestSupport() {
    }

    /**
     * Gracefully shuts down an executor, then interrupts its workers and waits again if needed.
     * Returns false when workers remain active; callers must not inspect shared test state then.
     */
    public static boolean shutdownAndAwaitTermination(
            ExecutorService executor, long timeout, TimeUnit unit) throws InterruptedException {
        executor.shutdown();
        try {
            if (executor.awaitTermination(timeout, unit)) {
                return true;
            }
            executor.shutdownNow();
            return executor.awaitTermination(FORCED_SHUTDOWN_WAIT_SECONDS, TimeUnit.SECONDS);
        } catch (InterruptedException interrupted) {
            executor.shutdownNow();
            try {
                if (!executor.awaitTermination(FORCED_SHUTDOWN_WAIT_SECONDS, TimeUnit.SECONDS)) {
                    interrupted.addSuppressed(new IllegalStateException("Executor workers remain active after interruption"));
                }
            } catch (InterruptedException interruptedAgain) {
                interrupted.addSuppressed(interruptedAgain);
            }
            Thread.currentThread().interrupt();
            throw interrupted;
        }
    }
}
