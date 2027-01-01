package net.saphyra.common.execution.thread;

import static org.junit.jupiter.api.Assertions.*;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicBoolean;
import net.minecraft.resources.Identifier;
import net.saphyra.common.communication.servicediscovery.ServiceDirectory;
import net.saphyra.common.diagnostics.api.debug.DiagnosticResult;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;

@Timeout(15)
class ThreadManagerTest {
    @Test
    void isolatesContextsAndHandlesExceptions() throws Exception {
        try (var manager = ThreadManager.create()) {
            assertTrue(ThreadManager.currentWorker().isEmpty());
            assertEquals(ThreadManager.COMPUTE, manager.compute(ThreadManager::currentWorker).get().orElseThrow());
            assertEquals(ThreadManager.IO, manager.io(ThreadManager::currentWorker).get().orElseThrow());
            CompletionException failure = assertThrows(CompletionException.class,
                    () -> manager.compute(() -> { throw new IllegalStateException("failed"); }).join());
            assertInstanceOf(IllegalStateException.class, failure.getCause());
            assertEquals(DiagnosticResult.Severity.WARNING, manager.diagnostics().severity());
            assertEquals(7, manager.compute(() -> 7).get());
        }
    }

    @Test
    void boundsQueueAndCancelsBothWorkerAndGameContinuations() throws Exception {
        var lane = Identifier.fromNamespaceAndPath("example", "small");
        var started = new CountDownLatch(1);
        var interrupted = new CountDownLatch(1);
        var called = new AtomicBoolean();
        var client = new ArrayList<Runnable>();
        var manager = ThreadManager.create();
        try (manager) {
            manager.register(lane, 1, 1);
            manager.submit(lane, () -> {
                started.countDown();
                try {
                    new CountDownLatch(1).await();
                } catch (InterruptedException expected) {
                    interrupted.countDown();
                }
                return 0;
            });
            assertTrue(started.await(5, TimeUnit.SECONDS));
            var queued = manager.submit(lane, () -> called.getAndSet(true));
            var excess = manager.submit(lane, () -> 1);
            assertInstanceOf(RejectedExecutionException.class, excess.exceptionNow());
            var continuation = manager.dispatchGame(client::add, () -> called.set(true));
            manager.close();
            client.getFirst().run();
            assertTrue(queued.isCancelled());
            assertTrue(continuation.isCancelled());
            assertTrue(interrupted.await(5, TimeUnit.SECONDS));
            assertFalse(called.get());
            assertTrue(manager.io(() -> 1).isCompletedExceptionally());
        }
    }

    @Test
    void releasesEveryProvidedPoolAcrossSessions() throws Exception {
        List<ExecutorService> pools = new ArrayList<>();
        ThreadManager.Provider provider = (context, workers, capacity) -> {
            ExecutorService pool = Executors.newSingleThreadExecutor();
            pools.add(pool);
            return pool;
        };
        var directory = ServiceDirectory.shared();
        directory.publish(ThreadManager.PROVIDER, ThreadManager.Provider.class, provider);
        try {
            for (int session = 0; session < 3; session++) {
                try (var manager = ThreadManager.create()) {
                    assertEquals(3, manager.compute(() -> 3).get());
                    assertEquals(4, manager.io(() -> 4).get());
                }
            }
            assertEquals(6, pools.size());
            for (var pool : pools) assertTrue(pool.awaitTermination(3, TimeUnit.SECONDS));
        } finally {
            directory.withdraw(ThreadManager.PROVIDER, provider);
        }
    }

    @Test
    void concurrentSubmissionsRaceWithShutdownWithoutStrandingFutures() throws Exception {
        var results = new ConcurrentLinkedQueue<CompletableFuture<Integer>>();
        try (var manager = ThreadManager.create(); var callers = Executors.newFixedThreadPool(4)) {
            var barrier = new CyclicBarrier(5);
            List<Future<?>> producers = new ArrayList<>();
            for (int i = 0; i < 4; i++) {
                producers.add(callers.submit(() -> {
                    barrier.await();
                    for (int n = 0; n < 100; n++) results.add(manager.io(() -> 1));
                    return null;
                }));
            }
            barrier.await();
            manager.close();
            for (var producer : producers) producer.get();
            assertEquals(400, results.size());
            assertTrue(results.stream().allMatch(CompletableFuture::isDone));
        }
    }
}
