# Platform and Registry APIs

Saphyra 0.4 targets Java 25 and Minecraft 26.4.1. Common contains loader-neutral contracts. The Fabric and NeoForge entrypoints install implementations. Place rendering and screen registration in the consumer's **client** entrypoint; keep common initialization safe on a dedicated server.

## Content registration

`net.saphyra.common.core.api.registry.PlatformRegistry` scopes Minecraft registration to the consuming mod. It supports blocks, items, block items, entity types, block entities, menus and creative tabs. `PlatformRegistryObject<T>` exposes the resource ID and a supplier of the registered object. Register factories in dependency order and call `register()` once after declarations.

```java
var registry = PlatformRegistry.forMod("example");
var panel = registry.registerBlock("panel", properties -> new Block(properties.strength(2.0F)));
var panelItem = registry.registerBlockItem("panel", panel);
registry.register();
```

The property-based factories receive a resource key before construction. A supplier-based factory owns that responsibility. On NeoForge, resolution is deferred until the relevant registry event. Keep handles in static fields and call `get()` only when the object is available. The framework attaches deferred registration to the owning mod's event bus.

On Fabric, the first registry request can bootstrap the platform even before Saphyra's main initializer. Production and test mods can register during normal mod initialization. GUI registration, rendering and networking each have their own initialization window; see the [API guide](../documentation/README.md).

## Platform services

`net.saphyra.common.core.api.platform.PlatformServices` resolves the active backend. It retains the existing server-to-player payload transport and model-data refresh hooks. Common never depends on a Studio gameplay mod, and Platform does not depend on Registry. Declare consumer-specific interfaces in a shared package and install the implementation from the owning loader entrypoint:

```java
PlatformServices.registerExtension(MyModServices.class, implementation);
MyModServices services = PlatformServices.extension(MyModServices.class);
```

One implementation can be registered per interface. Look up consumer extensions after their owner has published them. `initialize` is reserved for the Saphyra loader backend. For optional named providers use [ServiceDirectory](../documentation/core-tools.md). Gameplay-specific geometry, block properties, packet authorization and save formats belong in their consuming mods.

## Gradle and local publishing

Use Maven coordinates matching the consumer's **Minecraft version**. In the 26.4.1 build these are:

| Module | Artifact |
| --- | --- |
| Common | `net.saphyra:saphyra-common-26.4.1:0.4` |
| Fabric | `net.saphyra:saphyra-fabric-26.4.1:0.4` |
| NeoForge | `net.saphyra:saphyra-neoforge-26.4.1:0.4` |

Use the Common artifact on the consumer's compile classpath. Use the corresponding loader artifact for development and declare the Saphyra dependency in both loaders' mod metadata. Do not copy Saphyra classes into a consumer JAR. A game instance installs the universal JAR. Each loader-specific JAR includes Common.

```powershell
.\gradlew.bat publishToMavenLocal
```

This populates the user's Maven repository. Configure the consumer to resolve the `net.saphyra` group there. Alternatively run `publish` to populate the development repository under `build/repo`, then point the consumer's Maven repository URL there. When republishing the same version locally, inspect the consumer's resolved artifact and use Gradle's `--refresh-dependencies` if necessary. Older 1.21.1 consumers require artifacts built for 1.21.1; the 26.4.1 coordinates use the current game API.
