# Server and level scheduling

Use `net.saphyra.common.execution.api.task` for work tied to a running logical server. Fabric supplies ServerTickEvents.END_SERVER_TICK and NeoForge supplies ServerTickEvent.Post. Common uses [lifecycle events](lifecycle-events.md), [managed workers](threads.md), ServiceDirectory, SaphyraLog and DiagnosticResult. Java 25 and Minecraft 26.4.1 provide the other runtime types.

## Ownership

The loaders call `ServerTasks.install()` once. Saphyra creates one shared worker manager on STARTING and a scheduler per loaded dimension on LEVEL_LOAD. Acquire these services from STARTED or during play. Earlier listeners can run before the corresponding scope exists.

- `ServerTasks.forServer(server)` schedules session-wide work.
- `ServerTasks.forLevel(level)` binds work to this exact level instance. Prefer it for block and entity operations.
- `ServerTasks.workers(server)` borrows the shared ThreadManager. Saphyra owns its shutdown.
- LEVEL_UNLOAD cancels the level's jobs. STOPPING closes every remaining scope and the worker manager. STOPPED provides fallback cleanup. Inactive lookups throw IllegalStateException. Persist durable deadlines separately across restarts.

```java
var owner = new ModNamespace("example");
ServerLifecycle.STARTED.subscribe(owner.id("setup"), server -> {
    TaskScheduler tasks = ServerTasks.forServer(server);
    tasks.schedule(owner.id("startup_check"), 1, () -> checkServer(server));
    TaskHandle<Void> pulse = tasks.repeat(owner.id("pulse"), 20, 100, () -> update(server));
    tasks.schedule(owner.id("end_pulse"), 600, pulse::cancel);
});
```

The example callbacks belong to the consumer. Each identifier records the responsible mod and operation. Multiple handles may share one label.

## Dispatch and time

Submit, cancel and inspect diagnostics on the server thread. `schedule` and `repeat` accept Runnable actions. `compute` accepts a CPU supplier. `submit` accepts a TaskPlan and a supplier. ThreadManager also supports direct submission to a native game executor.

Each end tick snapshots eligible jobs across all scopes before invoking actions. Zero delay means the next available dispatch. A one-tick delay requires one scheduler boundary. Jobs submitted by a running action wait until the following boundary even across scopes. The global scope runs first. Level ordering is unspecified.

`TaskPlan.ticks(delay)` counts server ticks. Twenty ticks can take longer than one second. `TaskPlan.elapsed(delay, interval)` accepts Duration values measured against System.nanoTime. Deadlines advance during pauses, with dispatch on the next available tick. The record constructor and `repeating(period)` use ticks or nanoseconds according to Clock. A zero interval in the constructor runs once. Negative durations are invalid.

```java
var plan = TaskPlan.elapsed(Duration.ofSeconds(5), Duration.ofMinutes(1))
        .priority(10)
        .when(() -> isReady(server))
        .on(TaskPlan.Target.IO);
var flush = ServerTasks.forServer(server).submit(owner.id("flush"), plan, store::flushSnapshot);
```

The example store returns a value and accesses only independent thread-safe data. Conditions run on the server thread each eligible tick. A repeating interval starts when completion is observed. A slow job has at most one outstanding invocation. Missed intervals are skipped. Priorities order eligible jobs within each scope, highest first, with ties in registration order. Worker completion order depends on actual execution.

## Results and dependencies

```java
TaskScheduler tasks = ServerTasks.forLevel(level);
List<Integer> input = List.copyOf(values);
long revision = machine.revision();
var sum = tasks.compute(owner.id("sum"), 0,
        () -> input.stream().mapToLong(Integer::longValue).sum());
var apply = TaskPlan.ticks(0).after(sum);
tasks.submit(owner.id("apply"), apply, () -> {
    if (machine.isRemoved() || machine.revision() != revision) return false;
    machine.setTotal(sum.result().toCompletableFuture().getNow(0L));
    return true;
});
```

The consumer supplies the machine. Recheck identity, revision and permissions before mutating live state. Use `after` with a one-shot prerequisite. A repeating handle has no successful terminal result. Failed or cancelled prerequisites cancel their dependents when next eligible.

`TaskHandle.id()` returns the label. `state()` exposes SCHEDULED, RUNNING, COMPLETED, FAILED or CANCELLED. `result()` exposes a read-only CompletionStage. The scheduler collects worker results on a subsequent tick. Continuations attached to an already completed stage may run on the attaching thread. Never wait for unfinished work on a game thread. `cancel()` returns true only for the first successful cancellation. An action already running may finish. Keep irreversible effects out of workers and cooperate with interruption.

## Limits and extension

The default capacity is 4,096 outstanding jobs per scope, including running jobs. A full or closed scope throws RejectedExecutionException. Worker saturation and runtime exceptions fail the affected task and log its identifier. A condition returning false defers execution. Use `Diagnostics.inspect(Map.of(owner.id("tasks"), tasks::diagnostics))` on the server thread for active count, limit, failures and closure.

Each tick scans active jobs and sorts eligible work. Spread large synchronous batches across ticks. Capacity bounds outstanding jobs, while each action controls its own CPU cost. An optional provider can publish a SchedulingPolicy under SchedulingPolicy.KEY in ServiceDirectory.shared() before startup. Its capacity applies at scope creation and priority is evaluated once per submission. Keep both methods deterministic and side-effect free. The default policy works independently of other Studio mods.
