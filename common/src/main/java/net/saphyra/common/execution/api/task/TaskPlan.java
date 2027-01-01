package net.saphyra.common.execution.api.task;

import java.time.Duration;
import java.util.Objects;
import java.util.function.BooleanSupplier;

/**
 * Immutable scheduling options. A zero interval runs once. Higher priorities run first.
 * Conditions are always checked on the server thread, even for worker jobs.
 */
public record TaskPlan(Clock clock, long delay, long interval, int priority,
                       BooleanSupplier ready, TaskHandle<?> dependency, Target target) {
    /** Tick counts or monotonic nanoseconds, evaluated at the end of a server tick. */
    public enum Clock { TICKS, REAL_TIME }

    /** Only SERVER actions may access live world state. */
    public enum Target { SERVER, COMPUTE, IO }

    public TaskPlan {
        Objects.requireNonNull(clock);
        Objects.requireNonNull(ready);
        Objects.requireNonNull(target);
        if (delay < 0 || interval < 0) throw new IllegalArgumentException("Negative task duration");
    }

    /** Creates a one-shot server plan. Zero means the next dispatch. */
    public static TaskPlan ticks(long delay) {
        return new TaskPlan(Clock.TICKS, delay, 0, 0, () -> true, null, Target.SERVER);
    }

    /** Creates a monotonic plan. A paused server dispatches overdue work when it resumes. */
    public static TaskPlan elapsed(Duration delay, Duration interval) {
        return new TaskPlan(Clock.REAL_TIME, delay.toNanos(), interval.toNanos(), 0, () -> true, null, Target.SERVER);
    }

    /** Uses a positive fixed delay in the plan's clock units after each completion. */
    public TaskPlan repeating(long period) {
        if (period <= 0) throw new IllegalArgumentException("Expected a positive interval");
        return new TaskPlan(clock, delay, period, priority, ready, dependency, target);
    }

    /** Changes dispatch priority within this scope. Equal priorities preserve insertion order. */
    public TaskPlan priority(int value) {
        return new TaskPlan(clock, delay, interval, value, ready, dependency, target);
    }

    /** Retries the condition each tick once due. */
    public TaskPlan when(BooleanSupplier condition) {
        return new TaskPlan(clock, delay, interval, priority, condition, dependency, target);
    }

    /** Waits for success and cancels this submission if the prerequisite fails or is cancelled. */
    public TaskPlan after(TaskHandle<?> prerequisite) {
        return new TaskPlan(clock, delay, interval, priority, ready, Objects.requireNonNull(prerequisite), target);
    }

    /** Chooses the execution context of the action. */
    public TaskPlan on(Target destination) {
        return new TaskPlan(clock, delay, interval, priority, ready, dependency, destination);
    }
}
