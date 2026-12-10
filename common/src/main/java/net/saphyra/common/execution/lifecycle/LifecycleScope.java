package net.saphyra.common.execution.lifecycle;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.Objects;
import java.util.function.Consumer;
import net.minecraft.resources.Identifier;

/**
 * Owns closeable services and subscriptions for one mod, server session or level.
 * The owner controls the start and stop hooks and their calling thread.
 */
public final class LifecycleScope implements AutoCloseable {
    private final Identifier owner;
    private Deque<AutoCloseable> resources = new ArrayDeque<>();

    private LifecycleScope(Identifier owner) {
        this.owner = Objects.requireNonNull(owner, "owner");
    }

    /**
     * Runs the initializer synchronously. An initialization failure closes everything
     * already acquired and rethrows the original exception with cleanup failures suppressed.
     */
    public static LifecycleScope open(Identifier owner, Consumer<? super LifecycleScope> initializer) {
        Objects.requireNonNull(initializer, "initializer");
        var scope = new LifecycleScope(owner);
        try {
            initializer.accept(scope);
            return scope;
        } catch (RuntimeException | Error failure) {
            scope.release(failure);
            throw failure;
        }
    }

    /**
     * Takes ownership of a resource and returns it for convenient use during initialization.
     * Each successful call schedules one close. The caller retains ownership if the scope has closed.
     */
    public synchronized <T extends AutoCloseable> T own(T resource) {
        if (resources == null) throw new IllegalStateException("Lifecycle scope is closed: " + owner);
        resources.push(Objects.requireNonNull(resource, "resource"));
        return resource;
    }

    /**
     * Closes owned resources once in reverse acquisition order on this thread. All close methods
     * are attempted. An unchecked failure is rethrown, and a checked failure is wrapped in
     * IllegalStateException. Additional failures are attached as suppressed exceptions.
     */
    @Override
    public void close() {
        Throwable failure = release(null);
        if (failure instanceof Error error) throw error;
        if (failure instanceof RuntimeException exception) throw exception;
        if (failure != null) throw new IllegalStateException("Failed to close lifecycle scope: " + owner, failure);
    }

    private Throwable release(Throwable failure) {
        Deque<AutoCloseable> pending;
        synchronized (this) {
            pending = resources;
            resources = null;
        }
        if (pending == null) return failure;
        for (var resource : pending) {
            try {
                resource.close();
            } catch (Throwable problem) {
                if (failure == null) {
                    failure = problem;
                } else if (problem != failure) {
                    failure.addSuppressed(problem);
                }
            }
        }
        return failure;
    }
}
