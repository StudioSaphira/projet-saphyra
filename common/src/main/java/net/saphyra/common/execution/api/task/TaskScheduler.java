package net.saphyra.common.execution.api.task;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;
import java.util.concurrent.RejectedExecutionException;
import java.util.function.BooleanSupplier;
import java.util.function.LongSupplier;
import java.util.function.Supplier;
import net.minecraft.resources.Identifier;
import net.saphyra.common.diagnostics.api.debug.DiagnosticResult;
import net.saphyra.common.diagnostics.api.logging.SaphyraLog;
import net.saphyra.common.execution.thread.ThreadManager;

/**
 * Bounded, server-thread scheduler for one lifetime. Obtain it from ServerTasks.
 * Worker results are collected on a subsequent server tick. No game thread waits for a worker.
 */
public final class TaskScheduler {
    private final ThreadManager threads;
    private final BooleanSupplier owner;
    private final LongSupplier nanos;
    private final SchedulingPolicy policy;
    private final int capacity;
    private final Set<Job<?>> active = new LinkedHashSet<>();
    private final List<Job<?>> due = new ArrayList<>();
    private long tick;
    private long failures;
    private boolean closed;

    TaskScheduler(ThreadManager threads, BooleanSupplier owner, LongSupplier nanos, SchedulingPolicy policy) {
        this.threads = threads;
        this.owner = owner;
        this.nanos = nanos;
        this.policy = policy;
        capacity = policy.capacity();
        if (capacity < 1) throw new IllegalArgumentException("Expected a positive task capacity");
    }

    /** Runs once on the server after the requested number of tick boundaries. */
    public TaskHandle<Void> schedule(Identifier id, long delayTicks, Runnable action) {
        return submit(id, TaskPlan.ticks(delayTicks), asSupplier(action));
    }

    /** Runs repeatedly on the server, waiting a full interval after each successful run. */
    public TaskHandle<Void> repeat(Identifier id, long delayTicks, long intervalTicks, Runnable action) {
        return submit(id, TaskPlan.ticks(delayTicks).repeating(intervalTicks), asSupplier(action));
    }

    /** Computes from detached data on the shared CPU pool. */
    public <T> TaskHandle<T> compute(Identifier id, long delayTicks, Supplier<T> action) {
        return submit(id, TaskPlan.ticks(delayTicks).on(TaskPlan.Target.COMPUTE), action);
    }

    /** Submits on the server thread. Closed or full scopes reject immediately. */
    public <T> TaskHandle<T> submit(Identifier id, TaskPlan plan, Supplier<T> action) {
        checkThread();
        Objects.requireNonNull(plan);
        Objects.requireNonNull(action);
        if (id.getNamespace().isEmpty() || id.getNamespace().equals("minecraft") || id.getPath().isEmpty()) {
            throw new IllegalArgumentException("Expected a mod-qualified task identifier");
        }
        if (closed || active.size() >= capacity) throw new RejectedExecutionException("Task scope closed or full: " + id);
        var job = new Job<>(id, plan, action);
        active.add(job);
        return job.handle;
    }

    /** Takes a server-thread snapshot for Diagnostics.inspect. */
    public DiagnosticResult diagnostics() {
        checkThread();
        return new DiagnosticResult(failures > 0 || active.size() == capacity
                ? DiagnosticResult.Severity.WARNING : DiagnosticResult.Severity.OK,
                "Active tasks: " + active.size() + "/" + capacity + ", failures: " + failures + ", closed: " + closed);
    }

    private static Supplier<Void> asSupplier(Runnable action) {
        Objects.requireNonNull(action);
        return () -> {
            action.run();
            return null;
        };
    }

    private void checkThread() {
        if (!owner.getAsBoolean()) throw new IllegalStateException("Expected the owning server thread");
    }

    // Snapshot every scope before running callbacks so cross-scope submissions wait a tick.
    void prepareTick() {
        checkThread();
        tick++;
        if (active.isEmpty()) return;
        long now = nanos.getAsLong();
        for (var job : active) {
            if (job.pending != null ? job.pending.isDone() : job.due(now)) due.add(job);
        }
    }

    void dispatchTick() {
        if (due.isEmpty()) return;
        try {
            due.sort(Comparator.comparingInt((Job<?> job) -> job.priority).reversed());
            for (var job : due) {
                if (active.contains(job)) job.dispatch();
            }
        } finally {
            due.clear();
        }
    }

    void shutdown() {
        checkThread();
        closed = true;
        for (var job : List.copyOf(active)) job.cancel();
    }

    private final class Job<T> {
        final TaskPlan plan;
        final Supplier<T> action;
        final TaskHandle<T> handle;
        final int priority;
        long start;
        long wait;
        CompletableFuture<T> pending;

        Job(Identifier id, TaskPlan plan, Supplier<T> action) {
            this.plan = plan;
            this.action = action;
            handle = new TaskHandle<>(id, this::cancel);
            priority = policy.priority(id, plan);
            start = time();
            wait = plan.delay();
        }

        long time() {
            return plan.clock() == TaskPlan.Clock.TICKS ? tick : nanos.getAsLong();
        }

        boolean due(long now) {
            long current = plan.clock() == TaskPlan.Clock.TICKS ? tick : now;
            return current - start >= wait;
        }

        void cancel() {
            checkThread();
            if (!active.remove(this)) return;
            if (pending != null) pending.cancel(false);
            handle.finish(TaskState.CANCELLED, null, null);
        }

        void dispatch() {
            try {
                if (pending != null) {
                    complete(pending.join());
                    return;
                }
                if (plan.dependency() != null) {
                    TaskState state = plan.dependency().state();
                    if (state == TaskState.FAILED || state == TaskState.CANCELLED) cancel();
                    if (state != TaskState.COMPLETED) return;
                }
                if (!plan.ready().getAsBoolean() || !active.contains(this)) return;
                handle.mark(TaskState.RUNNING);
                switch (plan.target()) {
                    case SERVER -> complete(action.get());
                    case COMPUTE -> pending = threads.compute(action);
                    case IO -> pending = threads.io(action);
                }
            } catch (RuntimeException error) {
                if (!active.remove(this)) return;
                failures++;
                Throwable cause = error instanceof CompletionException && error.getCause() != null
                        ? error.getCause() : error;
                handle.finish(TaskState.FAILED, null, cause);
                SaphyraLog.forComponent(handle.id()).error("Task failed: {}", handle.id(), cause);
            }
        }

        void complete(T value) {
            if (!active.contains(this)) return;
            pending = null;
            if (plan.interval() > 0) {
                start = time();
                wait = plan.interval();
                handle.mark(TaskState.SCHEDULED);
            } else {
                active.remove(this);
                handle.finish(TaskState.COMPLETED, value, null);
            }
        }
    }
}
