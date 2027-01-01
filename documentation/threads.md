# Thread management

The `net.saphyra.common.execution.thread` package runs independent work on bounded Java 25 executors and dispatches results back to Minecraft. A manager owns the workers for one lifetime. Borrow the shared manager with `ServerTasks.workers(server)` on the server thread during play. See [server and level scheduling](tasks.md) for automatic cancellation. Only create a separate manager for a distinct lifetime, for example a client session that also works on remote servers.

## Work and ownership

`ThreadManager.create()` consults `ServiceDirectory.shared()` once for a `ThreadManager.Provider` registered under `ThreadManager.PROVIDER`. The built-in provider starts daemon workers on demand, with an idle timeout of 30 seconds. It reserves one available processor where possible, using 1–4 calculation workers and two blocking I/O workers. Each pool queues up to 256 jobs. A manager tracks at most 4,096 outstanding requests across all contexts, including game continuations. Rejected submissions return exceptionally completed futures. Recover with an explicit fallback or defer the next submission.

Use `compute(Supplier<T>)` for independent CPU work and `io(Supplier<T>)` for blocking file operations. Java platform threads bound CPU and I/O concurrency independently. Virtual threads can be evaluated by a provider that enforces admission limits for high-latency I/O.

```java
// During setup of a separate owner lifetime
ThreadManager manager = scope.own(ThreadManager.create());

// On the server thread, copy only the values the calculation needs
ThreadManager.requireServer(server);
List<Integer> snapshot = List.copyOf(values);
manager.compute(() -> snapshot.stream().mapToLong(Integer::longValue).sum())
        .thenCompose(sum -> manager.onServer(server, () -> {
            if (server.getLevel(dimension) == expectedLevel && revision.get() == expectedRevision) {
                publishResult(sum);
            }
        }))
        .exceptionally(error -> {
            logger.warn("Calculation did not complete", error);
            return null;
        });
```

Here `scope` is a Phase 3 `LifecycleScope`. The consumer owns the revision counter, captured dimension, level identity and `publishResult`. Reading the world, validating current state and publishing the result all belong on the logical server thread. Prefer the scheduler's world scope for work bound to a single world. Closing a worker manager cancels tracked futures and interrupts its pools without waiting. Jobs must cooperate with interruption. Cancellation of one returned future skips queued work where possible, and a running supplier can still finish. Keep completion callbacks brief since they can execute inline, including during cancellation. Never block a game thread waiting for a future.

## Native dispatch and guards

- `ThreadManager.currentWorker()` identifies a managed calculation, I/O or specialized lane. An empty value can also indicate any unmanaged thread. Check `server.isSameThread()` or call `requireServer(server)` for server access.
- `onServer(server, action)` uses the native server executor and checks server liveness. `dispatchGame(executor, action)` is the lower-level adapter for a caller-owned game executor. It can execute inline. Supply a live executor and close the manager when the session ends.
- In physical-client classes use `client.ClientThreads.onClient(manager, action)`. Call `requireClient()` for client data or `requireRender()` to verify Blaze3D thread affinity. Drawing additionally requires a suitable render stage. Keep all references to this helper in client classes.
- Register `manager::diagnostics` as a probe in `Diagnostics.inspect` under a consumer-owned identifier. Counters include pending work, failures and rejected submissions for the manager's lifetime.

## Custom execution

For a distinct bounded lane, register once during initialization and submit using the same identifier.

```java
Identifier decoding = Identifier.fromNamespaceAndPath("example", "decoding");
manager.register(decoding, 1, 16);
CompletableFuture<String> decoded = manager.submit(decoding,
        () -> new String(privateBytes, StandardCharsets.UTF_8));
```

Use a private byte array owned by the task. Each lane supports 1–64 workers and 1–65,536 queued jobs. Unknown IDs, duplicates and invalid limits fail immediately. A specialized lane consumes additional resources. Reuse shared lanes for ordinary jobs.

An optional optimization mod may publish one `ThreadManager.Provider` before manager creation. Its `create(context, parallelism, queueCapacity)` must return a fresh manager-owned executor with bounded resources, reject overload by throwing `RejectedExecutionException`, and honor `shutdownNow()`. Avoid caller-runs and silent discard policies. Existing managers keep their provider until disposal. Withdraw the exact published provider instance at the end of its registration lifetime.
