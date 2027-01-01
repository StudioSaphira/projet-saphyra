package net.saphyra.common.execution.thread;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.ArrayBlockingQueue;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.Executor;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.RejectedExecutionException;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.LongAdder;
import java.util.function.Supplier;

import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.saphyra.common.communication.servicediscovery.ServiceDirectory;
import net.saphyra.common.diagnostics.api.debug.DiagnosticResult;

/**
 * Shared execution resources for one lifetime. All submissions are thread-safe.
 * Only dispatch immutable input to workers. Return to the game thread before accessing live objects.
 */
public final class ThreadManager implements AutoCloseable {
    /** Optional provider binding evaluated once when a manager is created. */
    public static final Identifier PROVIDER = id("executor_provider");
    /** Worker context for CPU-bound calculations. */
    public static final Identifier COMPUTE = id("compute");
    /** Worker context for blocking I/O. */
    public static final Identifier IO = id("io");
    private static final ThreadLocal<Identifier> CURRENT = new ThreadLocal<>();
    private static final int CAPACITY = 256;

    /** Supplies a fresh, manager-owned, bounded pool with rejection by exception for each context. */
    @FunctionalInterface
    public interface Provider {
        ExecutorService create(Identifier context, int parallelism, int queueCapacity);
    }

    private final Map<Identifier, ExecutorService> pools = new HashMap<>();
    private final Set<CompletableFuture<?>> pending = new HashSet<>();
    private final LongAdder rejected = new LongAdder();
    private final LongAdder failures = new LongAdder();
    private final Provider provider;
    private volatile boolean closed;

    private static Identifier id(String path) {
        return Identifier.fromNamespaceAndPath("saphyra", path);
    }

    /** Creates the standard compute and I/O lanes. The default pools start threads on demand. */
    public static ThreadManager create() {
        return new ThreadManager(ServiceDirectory.shared().find(PROVIDER, Provider.class)
                .orElse(ThreadManager::pool));
    }

    private static ExecutorService pool(Identifier context, int count, int capacity) {
        var factory = Thread.ofPlatform().daemon().name("saphyra-" + context + "-", 1)
                .inheritInheritableThreadLocals(false).factory();
        var pool = new ThreadPoolExecutor(count, count, 30, TimeUnit.SECONDS,
                new ArrayBlockingQueue<>(capacity), factory, new ThreadPoolExecutor.AbortPolicy());
        pool.allowCoreThreadTimeOut(true);
        return pool;
    }

    ThreadManager(Provider provider) {
        this.provider = provider;
        try {
            register(COMPUTE, Math.clamp(Runtime.getRuntime().availableProcessors() - 1, 1, 4), CAPACITY);
            register(IO, 2, CAPACITY);
        } catch (RuntimeException | Error failure) {
            close();
            throw failure;
        }
    }

    /** Adds a dedicated worker context during initialization. Prefer shared lanes for ordinary work. */
    public synchronized void register(Identifier context, int parallelism, int capacity) {
        Objects.requireNonNull(context);
        if (closed) throw new IllegalStateException("Manager is closed");
        if (pools.containsKey(context)) throw new IllegalArgumentException("Duplicate context " + context);
        if (parallelism < 1 || parallelism > 64 || capacity < 1 || capacity > 65536) {
            throw new IllegalArgumentException("Expected 1..64 workers and 1..65536 queued jobs");
        }
        pools.put(context, Objects.requireNonNull(provider.create(context, parallelism, capacity)));
    }

    /** Returns the current managed worker context. Native game threads have no worker context. */
    public static Optional<Identifier> currentWorker() {
        return Optional.ofNullable(CURRENT.get());
    }

    /** Submits an independent calculation. */
    public <T> CompletableFuture<T> compute(Supplier<T> job) {
        return submit(COMPUTE, job);
    }

    /** Submits a blocking I/O job. */
    public <T> CompletableFuture<T> io(Supplier<T> job) {
        return submit(IO, job);
    }

    /** Schedules work on a registered lane. Saturation and shutdown produce exceptional futures. */
    public <T> CompletableFuture<T> submit(Identifier context, Supplier<T> job) {
        ExecutorService executor;
        synchronized (this) {
            executor = pools.get(context);
        }
        if (executor == null) throw new IllegalArgumentException("Unknown context " + context);
        return dispatch(executor, context, job);
    }

    /** Throws if the caller is outside the logical server thread. */
    public static void requireServer(MinecraftServer server) {
        if (!server.isSameThread()) throw new IllegalStateException("Expected the server thread");
    }

    /** Returns work to a live logical server. May execute inline on its thread. */
    public CompletableFuture<Void> onServer(MinecraftServer server, Runnable action) {
        Objects.requireNonNull(action);
        return dispatch(command -> {
            if (!server.isRunning()) throw new RejectedExecutionException("Server stopped");
            server.execute(command);
        }, null, () -> {
            requireServer(server);
            if (!server.isRunning()) throw new RejectedExecutionException("Server stopped");
            action.run();
            return null;
        });
    }

    /** Dispatches a bounded continuation to a native game executor. Its owner retains the executor. */
    public CompletableFuture<Void> dispatchGame(Executor executor, Runnable action) {
        Objects.requireNonNull(action);
        return dispatch(executor, null, () -> {
            action.run();
            return null;
        });
    }

    private <T> CompletableFuture<T> dispatch(Executor executor, Identifier context, Supplier<T> job) {
        Objects.requireNonNull(job);
        var result = new CompletableFuture<T>();
        synchronized (this) {
            if (closed || pending.size() >= 4096) {
                rejected.increment();
                return CompletableFuture.failedFuture(new RejectedExecutionException(
                        closed ? "Manager closed" : "Too many pending operations"));
            }
            pending.add(result);
        }
        result.whenComplete((value, failure) -> {
            synchronized (this) {
                pending.remove(result);
            }
        });
        try {
            executor.execute(() -> {
                if (closed || result.isDone()) return;
                Identifier previous = CURRENT.get();
                try {
                    CURRENT.set(context);
                    result.complete(job.get());
                } catch (Throwable failure) {
                    failures.increment();
                    result.completeExceptionally(failure);
                    if (failure instanceof Error fatal) throw fatal;
                } finally {
                    if (previous == null) CURRENT.remove();
                    else CURRENT.set(previous);
                }
            });
        } catch (RuntimeException failure) {
            rejected.increment();
            result.completeExceptionally(failure);
        }
        return result;
    }

    /** Captures aggregate counters without waiting for any worker. */
    public synchronized DiagnosticResult diagnostics() {
        var severity = rejected.sum() + failures.sum() == 0
                ? DiagnosticResult.Severity.OK : DiagnosticResult.Severity.WARNING;
        return new DiagnosticResult(severity, "Closed=" + closed + ", contexts=" + pools.size()
                + ", pending=" + pending.size() + ", rejected=" + rejected.sum() + ", failures=" + failures.sum());
    }

    /** Cancels outstanding futures and requests interruption. Never joins workers on a game thread. */
    @Override
    public void close() {
        ArrayList<CompletableFuture<?>> outstanding;
        synchronized (this) {
            if (closed) return;
            closed = true;
            outstanding = new ArrayList<>(pending);
        }
        outstanding.forEach(result -> result.cancel(false));
        pools.values().forEach(ExecutorService::shutdownNow);
    }
}
