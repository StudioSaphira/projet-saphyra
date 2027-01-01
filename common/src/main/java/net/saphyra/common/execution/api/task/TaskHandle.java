package net.saphyra.common.execution.api.task;

import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionStage;
import net.minecraft.resources.Identifier;

/** Server-thread control of a submission. The result can be observed from any thread. */
public final class TaskHandle<T> {
    private final Identifier id;
    private final CompletableFuture<T> result = new CompletableFuture<>();
    private volatile TaskState state = TaskState.SCHEDULED;
    private Runnable cancellation;

    TaskHandle(Identifier id, Runnable cancellation) {
        this.id = id;
        this.cancellation = cancellation;
    }

    /** Owner-qualified label. Multiple instances may share a label. */
    public Identifier id() { return id; }

    /** Latest state, including terminal outcomes. */
    public TaskState state() { return state; }

    /** Read-only result. A repeating submission ends by cancellation or failure. */
    public CompletionStage<T> result() { return result.minimalCompletionStage(); }

    /** Cancels on the owning server thread. Running code must cooperate with cancellation. */
    public boolean cancel() {
        if (cancellation == null) return false;
        cancellation.run();
        return true;
    }

    void mark(TaskState next) {
        state = next;
    }

    void finish(TaskState next, T value, Throwable error) {
        cancellation = null;
        state = next;
        switch (next) {
            case COMPLETED -> result.complete(value);
            case FAILED -> result.completeExceptionally(error);
            case CANCELLED -> result.cancel(false);
            default -> throw new IllegalArgumentException("Expected a terminal task state");
        }
    }
}
