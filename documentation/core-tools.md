# Namespaces, logging, service discovery, integration and diagnostics

These APIs work on client and server. The examples below use Minecraft's `Identifier` and the standard Java collections. Obtain a namespace once and give each resource a stable path.

## Utilities and logging

`core.api.utilities.ModNamespace` validates an explicit, nonempty namespace on construction. Its record accessor `value()` returns the owner and `id(path)` creates a Minecraft identifier in that namespace. Resource identifiers have Minecraft syntax; use the filesystem path rules in the [data guide](data.md) when addressing a file. Identifiers should not be derived from player input without validation.

`diagnostics.api.logging.SaphyraLog` delegates to the existing Log4j backend. `forMod(owner)` uses the mod ID as its logger name. `forComponent(id)` uses the fully qualified identifier. Logger filtering, formatting and parameter substitution use ordinary Log4j APIs. Both methods can be called during initialization and require no loader callback.

```java
var owner = new ModNamespace("example");
var settingsId = owner.id("settings/server");
var logger = SaphyraLog.forComponent(owner.id("configuration"));
logger.debug("Loaded settings {}", settingsId);
```

Use English log messages. Player notifications use Minecraft translation keys with an English default and French translation. Do not log packet bodies, authentication material or player-private data.

## Service discovery

`communication.servicediscovery.ServiceDirectory` stores named implementations under Minecraft identifiers. `new ServiceDirectory()` creates an independent scope; `shared()` returns the process-wide directory. `publish(id, contract, instance)` checks the value at registration and rejects duplicate IDs. `find(id, contract)` returns an optional; request the published contract or one of its supertypes. Asking for an implementation detail or an unrelated interface throws. `withdraw(id, instance)` removes only that exact instance. Registry operations are synchronized; the service implementation is responsible for its own thread safety.

```java
interface StatusText {
    String current();
}
var directory = new ServiceDirectory();
var id = new ModNamespace("example").id("status");
StatusText provider = () -> "Ready";
directory.publish(id, StatusText.class, provider);
String status = directory.find(id, StatusText.class)
        .map(StatusText::current).orElse("Unavailable");
directory.withdraw(id, provider);
```

For cross-mod discovery, both mods must share the same interface class and directory; put the interface in an API that both can load. Use a server-owned directory for objects that capture a level. The shared directory outlives save changes. Use `scope.own(() -> directory.withdraw(id, provider))` immediately after publishing when a scope controls the provider's lifetime. Use `PlatformServices.extension` for a single loader adapter by contract; the directory is useful for optional or multiple **named** providers.

## Integration

`communication.api.integration.ModIntegration.current()` resolves a read-only adapter through Platform Services. Use it during initialization or later. `version(mod)` returns the loader's declared display version as an optional. `isLoaded(mod)` checks presence. On Fabric the adapter queries Fabric Loader's mod container; on NeoForge it queries ModList. The returned version is opaque; do not compare it lexicographically or assume all mods publish semantic versions. Declare mandatory compatibility ranges in loader metadata.

```java
var integration = ModIntegration.current();
var addon = new ModNamespace("example_addon");
integration.version(addon).ifPresent(version ->
        SaphyraLog.forMod(new ModNamespace("example")).info("Detected example_addon {}", version));
```

Keep optional-mod types inside a dedicated adapter class, loaded only after the presence check. Common fields, superclasses and method signatures that reference an absent mod can fail before the check runs. Presence does not imply the mod has finished initializing or that a remote client supports a packet.

## Diagnostics and reports

`diagnostics.api.debug.Diagnostics.inspect(checks)` takes named suppliers, runs them synchronously in identifier order and returns an immutable snapshot. `DiagnosticResult(severity, message)` requires a nonblank message and one of `OK`, `WARNING`, or `ERROR`. A probe's runtime exception becomes an error result with the exception type. Other probes still run; fatal JVM errors propagate. Call on the owning game thread when probes inspect live state. Preselect cheap checks instead of scanning an entire world.

`diagnostics.reports.DiagnosticReport(capturedAt, checks)` takes an immutable copy. Its record accessors expose the timestamp and results. `toJson()` returns a fresh Gson object with integer `format_version`, an ISO-8601 UTC timestamp `captured_at`, and an ordered `checks` array of `id`, `severity` and `message`. The application decides when to capture, where to store the report and whether to share it.

```java
var owner = new ModNamespace("example");
Map<Identifier, Supplier<DiagnosticResult>> checks = Map.of(
        owner.id("registry"), () -> new DiagnosticResult(
                DiagnosticResult.Severity.OK, "Registry initialization completed"));
var report = new DiagnosticReport(Instant.now(), Diagnostics.inspect(checks));
JsonObject export = report.toJson();
```

This example records a successful initialization already observed by the caller. Real checks should examine a concrete condition. Supply only information suitable for the intended report recipients. The framework does not transmit reports or install a background monitor.
