package net.saphyra.common.execution.api.task;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.RejectedExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicLong;
import net.minecraft.resources.Identifier;
import net.saphyra.common.execution.thread.ThreadManager;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class TaskSchedulerTest {
    private static final Identifier ID = Identifier.fromNamespaceAndPath("example", "machine");
    private final Thread owner = Thread.currentThread();
    private final AtomicLong clock = new AtomicLong();
    private final ThreadManager workers = ThreadManager.create();
    private final TaskScheduler tasks = new TaskScheduler(workers, () -> Thread.currentThread() == owner,
            clock::get, new SchedulingPolicy() {});

    private void advance() {
        tasks.prepareTick();
        tasks.dispatchTick();
    }

    @Test
    void crossScopeSubmissionWaitsUntilTheNextBoundary() {
        var world = new TaskScheduler(workers, () -> true, clock::get, new SchedulingPolicy() {});
        var count = new AtomicInteger();
        tasks.schedule(ID, 0, () -> world.schedule(ID, 1, count::incrementAndGet));
        tasks.prepareTick();
        world.prepareTick();
        tasks.dispatchTick();
        world.dispatchTick();
        assertEquals(0, count.get());
        world.prepareTick();
        world.dispatchTick();
        assertEquals(1, count.get());
        world.shutdown();
    }

    @AfterEach
    void close() {
        tasks.shutdown();
        workers.close();
    }

    @Test
    void dispatchIsStableAndNewWorkWaitsForNextTick() {
        var order = new ArrayList<Integer>();
        tasks.schedule(ID, 0, () -> {
            order.add(1);
            tasks.schedule(ID, 0, () -> order.add(3));
        });
        tasks.schedule(ID, 1, () -> order.add(2));
        tasks.submit(ID, TaskPlan.ticks(0).priority(3), () -> order.add(0));
        advance();
        assertEquals(List.of(0, 1, 2), order);
        advance();
        assertEquals(List.of(0, 1, 2, 3), order);
    }

    @Test
    void differentClocksAndNoCatchUpBurst() {
        var count = new AtomicInteger();
        var real = tasks.submit(ID, TaskPlan.elapsed(Duration.ofSeconds(2), Duration.ofSeconds(1)), count::incrementAndGet);
        var tick = tasks.schedule(ID, 3, count::incrementAndGet);
        clock.set(Duration.ofHours(1).toNanos());
        advance();
        advance();
        assertEquals(1, count.get());
        assertTrue(real.cancel());
        assertFalse(real.cancel());
        advance();
        assertEquals(2, count.get());
        assertEquals(TaskState.COMPLETED, tick.state());
    }

    @Test
    void conditionAndDependencyControlEligibility() {
        var flag = new AtomicInteger();
        var first = tasks.submit(ID, TaskPlan.ticks(0).when(() -> flag.get() > 0), () -> 41);
        var next = tasks.submit(ID, TaskPlan.ticks(0).after(first), () -> first.result().toCompletableFuture().join() + 1);
        advance();
        assertEquals(TaskState.SCHEDULED, next.state());
        flag.set(1);
        advance();
        assertEquals(42, next.result().toCompletableFuture().join());
    }

    @Test
    void failuresAreIsolatedAndDependentsCancel() {
        var failed = tasks.submit(ID, TaskPlan.ticks(1), () -> { throw new IllegalStateException("test failure"); });
        var dependent = tasks.submit(ID, TaskPlan.ticks(1).after(failed), () -> fail("Must not run"));
        var ok = tasks.submit(ID, TaskPlan.ticks(1), () -> 15);
        advance();
        assertEquals(TaskState.FAILED, failed.state());
        assertTrue(failed.result().toCompletableFuture().isCompletedExceptionally());
        assertEquals(TaskState.CANCELLED, dependent.state());
        assertEquals(TaskState.COMPLETED, ok.state());
    }

    @Test
    void scopeCloseCancelsRunningAndQueuedWork() throws Exception {
        var latch = new CountDownLatch(1);
        var running = tasks.compute(ID, 0, () -> {
            latch.countDown();
            try {
                Thread.sleep(10000);
            } catch (InterruptedException stopped) {
                Thread.currentThread().interrupt();
            }
            return 7;
        });
        var queued = tasks.schedule(ID, 20, () -> fail("Stale action"));
        advance();
        assertTrue(latch.await(3, TimeUnit.SECONDS));
        tasks.shutdown();
        assertEquals(TaskState.CANCELLED, running.state());
        assertEquals(TaskState.CANCELLED, queued.state());
        assertThrows(RejectedExecutionException.class, () -> tasks.schedule(ID, 0, () -> {}));
    }

    @Test
    void asyncRepeatNeverOverlapsAndCompletesOnOwner() throws Exception {
        var release = new CountDownLatch(1);
        var entered = new CountDownLatch(1);
        var calls = new AtomicInteger();
        var plan = TaskPlan.ticks(0).repeating(2).on(TaskPlan.Target.IO);
        var loop = tasks.submit(ID, plan, () -> {
            calls.incrementAndGet();
            entered.countDown();
            try {
                release.await(5, TimeUnit.SECONDS);
            } catch (InterruptedException ex) {
                Thread.currentThread().interrupt();
            }
            return 1;
        });
        advance();
        assertTrue(entered.await(3, TimeUnit.SECONDS));
        for (int i = 0; i < 100; i++) advance();
        assertEquals(1, calls.get());
        release.countDown();
        long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(3);
        while (loop.state() == TaskState.RUNNING && System.nanoTime() < deadline) {
            Thread.sleep(1);
            advance();
        }
        assertEquals(TaskState.SCHEDULED, loop.state());
        advance();
        assertEquals(1, calls.get());
        advance();
        assertEquals(TaskState.RUNNING, loop.state());
        assertTrue(loop.cancel());
    }

    @Test
    void rejectsWrongThreadAndFullScopes() throws Exception {
        var one = new TaskScheduler(workers, () -> Thread.currentThread() == owner, clock::get,
                new SchedulingPolicy() {
                    public int capacity() { return 1; }
                });
        var handle = one.schedule(ID, 10, () -> {});
        assertThrows(RejectedExecutionException.class, () -> one.schedule(ID, 0, () -> {}));
        workers.compute(() -> assertThrows(IllegalStateException.class, handle::cancel)).get(3, TimeUnit.SECONDS);
        assertTrue(handle.cancel());
        one.schedule(ID, 0, () -> {});
        one.shutdown();
    }

    @Test
    void boundedQueueUnderLoad() {
        var calls = new AtomicInteger();
        for (int i = 0; i < 4096; i++) tasks.schedule(ID, 100, calls::incrementAndGet);
        assertThrows(RejectedExecutionException.class, () -> tasks.schedule(ID, 1, calls::incrementAndGet));
        long start = System.nanoTime();
        for (int i = 0; i < 99; i++) advance();
        assertEquals(0, calls.get());
        long due = System.nanoTime();
        advance();
        long end = System.nanoTime();
        assertEquals(4096, calls.get());
        System.out.printf("4096 jobs, 99 waiting ticks: %d us, dispatch: %d us%n",
                (due - start) / 1000, (end - due) / 1000);
    }
}
