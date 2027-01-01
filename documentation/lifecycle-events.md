# Event API and Lifecycle API

## Event API

Use an event when a mod owns an operation and other components need to observe it. The API lives in `net.saphyra.common.core.api.event`. It depends on Java and Minecraft's `Identifier`. Subscribing and publishing work in Common on both loaders, including a dedicated server.

| Public member | Contract |
| --- | --- |
| `new EventSource<T>(Identifier id)` | Creates an independent publisher. Use the publishing mod's namespace. Each source owns its listeners, even when two sources have equal IDs. |
| `EventSource.event()` | Returns a stable `Event<T>`. Publish this subscription view as part of your mod's public API. |
| `Event.id()` | Returns the publisher's identifier. |
| `Event.subscribe(Identifier listenerId, Consumer<? super T> callback)` | Registers in insertion order. Use the subscribing mod's namespace. A duplicate active listener ID on the same event throws `IllegalStateException`. |
| `Event.Subscription.close()` | Removes this registration. Repeated closes are safe, including after the listener ID has been reused. |
| `EventSource.publish(T value)` | Synchronously calls the current listener snapshot on the publisher's thread. The payload must be non-null. |

### Publish a mod-owned event

```java
public final class MissionEvents {
    private static final EventSource<Identifier> COMPLETIONS =
            new EventSource<>(Identifier.fromNamespaceAndPath("example", "mission_completed"));

    public static final Event<Identifier> MISSION_COMPLETED = COMPLETIONS.event();

    static void complete(Identifier mission) {
        // Publish after the server has committed the mission result.
        COMPLETIONS.publish(mission);
    }
}
```

A listener can subscribe, close a subscription or trigger another publication while handling a notification. A new publication sees the updated listeners. The current snapshot is already fixed. Listener exceptions propagate to the publisher and interrupt that dispatch. Isolate recoverable listener failures at the subscriber boundary. Registration is thread-safe. Concurrent publishes can call one listener concurrently, so publishers that require serial execution should publish on the owning Minecraft thread.

There is no global lookup by ID. Share the declared event instance between publisher and subscriber. Event instances hold strong references to callbacks. Keep the subscription handle and close it when an object captured by the callback goes out of scope.

## Mod and service ownership

The consuming mod's regular Fabric or NeoForge entry point owns its startup. Register your server callbacks there. Mod entry points can run in different orders, and a JVM can host several integrated-server sessions. Use one `LifecycleScope` per owner lifetime and close it in the matching teardown hook. Process-wide registrations can remain active for the mod's lifetime.

| Public member | Contract |
| --- | --- |
| `LifecycleScope.open(Identifier owner, Consumer<? super LifecycleScope> initializer)` | Synchronously starts an owner scope. If initialization fails, all resources already accepted by the scope are closed. The original exception is propagated, with any cleanup failures suppressed. |
| `scope.own(T closeable)` | Accepts ownership of one `AutoCloseable` and returns it. Each successful call schedules one close. Passing null or acquiring after teardown fails. Register each resource exactly once. |
| `scope.close()` | Releases resources on the caller's thread, last acquisition first. Repeated and reentrant calls are safe. Cleanup continues through exceptions. An unchecked failure is rethrown, and a checked failure is wrapped with the owner ID. Later failures are suppressed on the original failure. |

### Start and stop a group of subscriptions

```java
final class MissionsModule implements AutoCloseable {
    private static final Identifier OWNER = Identifier.fromNamespaceAndPath("example", "missions");
    private final Map<MinecraftServer, Set<Identifier>> missions = new IdentityHashMap<>();
    private final LifecycleScope lifetime;

    // Construct one module from the mod's normal initializer.
    MissionsModule() {
        lifetime = LifecycleScope.open(OWNER, scope -> {
            scope.own(() -> missions.clear());
            scope.own(ServerLifecycle.STARTED.subscribe(OWNER, server -> missions.put(server, new HashSet<>())));
            scope.own(ServerLifecycle.STOPPED.subscribe(OWNER, missions::remove));
        });
    }

    // Invoke from the owner's teardown, for example when disabling this optional module.
    @Override public void close() {
        lifetime.close();
    }
}
```

The subscriptions close before the map is cleared. Store mutable game state on its owning server thread and perform teardown there if the module owns active server state. Register newly acquired resources immediately so partial startup can recover. A resource's close method should finish its own teardown before returning. A second concurrent close returns once another caller has taken responsibility for teardown.

## Lifecycle API

`net.saphyra.common.execution.lifecycle.ServerLifecycle` exposes software lifecycle notifications for integrated and dedicated Minecraft servers. A Fabric adapter installs callbacks with the Fabric Lifecycle Events API and the play connection JOIN callback. A NeoForge adapter installs listeners on the game event bus, filters level events to `ServerLevel` and forwards the play-stage `PlayerLoggedInEvent` for server players. Both publish through the Common Event API. Consumers can use `ServerLifecycle` from their normal mod initializer on either loader.

| Subscription view | Payload | Suitable work |
| --- | --- | --- |
| `STARTING` | `MinecraftServer` | Initialize server-scoped bookkeeping before assuming that worlds are available. |
| `LEVEL_LOAD` | `ServerLevel` | Attach per-level resources using the supplied level instance. |
| `END_TICK` | `MinecraftServer` | End of one logical server tick. [Task scheduling](tasks.md) runs here. |
| `STARTED` | `MinecraftServer` | Use the initial loaded worlds and start services that require them. |
| `PLAYER_JOIN` | `ServerPlayer` | Send an initial server-authoritative snapshot on the server thread. This fires once per play connection, including integrated singleplayer. Use `PlayNetworking.sendToPlayer` and handle an unavailable optional channel. |
| `STOPPING` | `MinecraftServer` | Stop accepting new service requests and release resources requiring live worlds. |
| `LEVEL_UNLOAD` | `ServerLevel` | Drop per-level handles, including for dimensions unloaded separately from a server shutdown. |
| `STOPPED` | `MinecraftServer` | Release final references to the stopped server. |

### Own a service for the lifetime of a server

```java
public final class MissionTracking {
    private final Map<MinecraftServer, Set<Identifier>> completed = new IdentityHashMap<>();
    private final Identifier listener = Identifier.fromNamespaceAndPath("example", "missions");

    public void install() {
        ServerLifecycle.STARTED.subscribe(listener, server -> completed.put(server, new HashSet<>()));
        ServerLifecycle.STOPPED.subscribe(listener, completed::remove);
    }
}
```

Call `install()` once from the mod initializer. The same listener ID can subscribe to different events. This example keeps mod-lifetime subscriptions and discards per-server state after each session. For shorter-lived services, retain the handles and close them explicitly during teardown.

Callbacks run inline at the loader's lifecycle hook. Keep work short and access worlds on their owning thread. Treat the passed server or level as the scope of the operation. In particular, an integrated client can start a second server in the same JVM. Subscribing late only observes future transitions. A failed startup or abrupt process termination can skip lifecycle notifications, so use Minecraft's save facilities for durable data. Client world events are separate from logical server ticks.
