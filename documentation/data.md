# Serialization, configuration and saved data

Saphyra uses Mojang's `Codec<T>` as the schema for immutable values. The same schema can run over JSON settings, registry-aware NBT saved data and optional play-stage configuration snapshots. The file, dimension and network facilities have separate owners and lifetimes. All three are usable on Fabric and NeoForge with Minecraft 26.4.1 and Java 25.

## Declare a schema

`net.saphyra.common.data.api.serialization.VersionedCodecs.envelope(currentVersion, currentCodec, legacyDecoders)` returns a native codec. Its document has an integer `version` and a `data` field. The positive current version is the only version written. Each older decoder must produce today's value type. Unknown versions and missing fields produce a codec error. The helper has no registry, global initialization or dependency on a loader.

```java
public record Limits(int rows) {
    public static final Codec<Limits> CURRENT =
            Codec.intRange(1, 16).fieldOf("rows").xmap(Limits::new, Limits::rows).codec();

    // Version 1 stored the row count as a scalar. Version 2 uses an object.
    public static final Codec<Limits> SCHEMA = VersionedCodecs.envelope(
            2, CURRENT, Map.of(1, Codec.intRange(1, 16).map(Limits::new)));
}
```

With `JsonOps.INSTANCE`, `{"version":1,"data":4}` reads as `new Limits(4)`. Encoding the same value writes `{"version":2,"data":{"rows":4}}`. A successful read alone leaves the original document intact. For NBT, pass `NbtOps.INSTANCE`, or a registry provider's serialization context for content that resolves registry keys. The envelope delegates domain validation to the supplied codecs. Validate every accepted legacy format, including its value ranges. Pre-envelope formats require an explicit migration or a separate decoder for that historical format.

## Load a local configuration

`net.saphyra.common.data.api.configuration.ConfigFile<T>` binds a root directory, a namespaced `Identifier`, a codec and a default factory. Its constructor performs no I/O. `path()` exposes the absolute destination for operator diagnostics.

```java
ModNamespace owner = new ModNamespace("example");
ConfigFile<Limits> settings = new ConfigFile<>(
        configDirectory, owner.id("machines/limits"), Limits.SCHEMA, () -> new Limits(4));

Limits initial = settings.load();
settings.save(new Limits(8));
```

With `configDirectory` set to the instance's `config` directory, this file lives at `config/example/machines/limits.json`. Supply the root from your environment. Use the loader's configuration directory on installations that relocate it. `ResourcePaths.relative(Identifier)` in Core validates the namespace and each path segment, including dot components, empty components and reserved Windows device names. Keep the root and its symlink targets under the installation owner's control.

`load()` returns validated defaults for a missing file. Call `save(value)` to materialize them. Syntax errors, codec failures and unreadable files produce an `IOException`. Preserve the last accepted in-memory settings on reload failure, log the path and error, and let the owner repair the file. Saving validates before writing a sibling temporary file and atomically replacing the destination. The filesystem must support that operation. Concurrent writes replace complete documents and the last replacement wins. Serialize application-level read–modify–write operations when they must compose. File operations are synchronous. For long-running reloads, do I/O on an appropriate executor and publish the accepted immutable result on the owning Minecraft thread.

## Persist a value in a dimension

`net.saphyra.common.data.api.persistence.DimensionData<T>` uses Minecraft's `SavedDataType` and the selected `ServerLevel`'s `SavedDataStorage`. Declare one key with one value type per identifier. The key has no static reference to a server, level or world value. Both methods require the logical server thread.

```java
private static final DimensionData<Integer> COUNTER = new DimensionData<>(
        Identifier.fromNamespaceAndPath("example", "machines/completed"),
        VersionedCodecs.envelope(1, Codec.intRange(0, 1000000), Map.of()), () -> 0);

// Within a server-thread callback with a ServerLevel:
int previous = COUNTER.get(level);
COUNTER.set(level, Math.min(1000000, previous + 1));
```

`get(level)` returns the saved value or initializes and validates the supplied default. `set(level, value)` validates through registry-aware NBT operations and schedules the replacement for normal vanilla autosave. For world-wide data, consistently use `server.overworld()`. Passing the Nether level addresses a separate value. Use immutable records and immutable collections. To persist a change, call `set` with a replacement. Mutating a collection returned by `get` bypasses validation and dirty tracking.

The serialized schema version belongs to the consuming mod. A readable NBT container with a payload the schema cannot decode stays opaque in memory. Both `get` and `set` report an `IllegalStateException` on access to that value. This preserves a newer schema during a downgrade. Minecraft still owns low-level I/O error handling, corrupted containers and save scheduling. Keep backups when changing a world's storage format. The framework supplies a null vanilla DataFix type for mod-owned data, supported by NeoForge and the Fabric API object builder included with Saphyra's loader requirements. Consumer migrations run through the declared codecs.

## Synchronize server-owned settings

`ConfigurationChannel<T>` in `net.saphyra.common.communication.api.networking.configuration` composes the Networking API with a validated codec. Its identifier names a server-to-client play payload. The channel transports immutable public settings; keep credentials, server paths and private rules out of the snapshot schema. A document can project a subset of its fields into a separate record.

```java
static final ConfigurationChannel<Limits> LIMITS_CHANNEL = new ConfigurationChannel<>(
        Identifier.fromNamespaceAndPath("example", "limits_snapshot"), Limits.SCHEMA);

// Common mod initialization on both physical sides:
LIMITS_CHANNEL.register();
```

Subscribe once to the common player join event to send the initial snapshot on the server thread. Here, `activeLimits` holds the settings that the server enforces.

```java
ServerLifecycle.PLAYER_JOIN.subscribe(Identifier.fromNamespaceAndPath("example", "send_limits"),
        player -> LIMITS_CHANNEL.send(player, activeLimits));
```

A `false` return from `send` indicates that the peer has not advertised this optional channel. The server continues to enforce its own settings.

A server owner can implement reload by first loading and validating the local document, then handing the new value to the server thread. Publish it to the authoritative settings store and send the same immutable snapshot to the connected players.

```java
// Invoke on the server thread after obtaining the validated snapshot from file I/O.
void applyReload(MinecraftServer server, Limits next) {
    this.activeLimits = next;
    for (ServerPlayer player : server.getPlayerList().getPlayers()) {
        LIMITS_CHANNEL.send(player, next);
    }
}
```

In client-only code, bind once to the registered channel during the loader's client initializer. Query `current()` on the client thread wherever a display needs the server setting.

```java
private static ClientConfigView<Limits> limits;

public static void initializeClient() {
    limits = ClientConfigView.bind(LIMITS_CHANNEL);
}

public static Optional<Integer> serverRows() {
    return limits.current().map(Limits::rows);
}
```

`ClientConfigView` resides in `net.saphyra.common.communication.api.networking.configuration.client`. It keeps received values under weak keys for their originating transport connections. A newly connected client starts with an empty view, including when a delayed packet for the previous connection arrives. An absent listener or an unsupported peer also yields an empty view. Consumers with their own connection-owned state may use `channel.onClient((connection, snapshot) -> ...)` instead. Install one receiver per physical client and channel. Keep the snapshot independent of the receiving connection so the weak key can expire.

Snapshots use the native registry-aware stream codec, a 64 KiB length-prefixed body and a 512 KiB NBT accounting quota per decode. Schema and bounds apply independently of any client UI. Keep values small enough to fit both budgets. The transport handles play-stage delivery; consumer policy determines when a change is authoritative. The received snapshot never writes the user's local configuration file.
