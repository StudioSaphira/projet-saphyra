# Framework API guide

Saphyra targets Minecraft 26.4.1, Java 25, Fabric and NeoForge. Public Common packages start with `net.saphyra.common`. The loader entrypoints install adapters and listeners; consumers own resource identifiers, gameplay rules, schemas and UI text.

| Capability | Responsibility | Developer guide |
| --- | --- | --- |
| Platform and registries | Resolve loader backends and register Minecraft content under its owning mod | [Platform and registry](../docs/platforms.md) |
| Utilities and logging | Construct qualified identifiers and obtain stable logger categories | [Core tools](core-tools.md) |
| Thread management | Run bounded worker jobs and return results to game threads | [Threads](threads.md) |
| Scheduling | Control tick and elapsed deadlines within server and level lifetimes | [Tasks](tasks.md) |
| Lifecycle and events | Observe logical server/world transitions and publish typed notifications | [Lifecycle and events](lifecycle-events.md) |
| Serialization, configuration and persistence | Migrate encoded data, load settings and save dimension-local state | [Data](data.md) |
| Service discovery and integration | Publish runtime services and query optional mod presence/version | [Core tools](core-tools.md) |
| Permissions | Authorize commands, interactions and play requests on the server | [Permissions](permissions.md) |
| Data generation | Build validated packs and encode registry-backed resources | [Datavia](datavia.md), [Registry data](registry-data.md) |
| Networking and GUI | Send typed play payloads and build client interfaces backed by server-owned state | [Networking and GUI](networking-gui.md) |
| Visoria | Submit native geometry, manage GPU resources and register renderers | [Rendering](visoria.md), [Bindings](render-bindings.md) |
| Animation | Sample model tracks and synchronize playback | [Animation](animation.md) |
| Models | Compose baked parts and resolve state variants across reloads | [Models](models.md) |
| Diagnostics and reports | Execute scoped probes and export versioned snapshots | [Core tools](core-tools.md) |

The [consumer audit](consumer-audit.md) records which existing responsibilities informed this design.

## Ownership and dependencies

Registry consumers call `PlatformRegistry.forMod`; loader backends are selected through the Platform API. The registry does not own service discovery. Common uses Minecraft identifiers, codecs, components and saved data directly. Server lifecycle events supply logical-server objects; physical-client setup is separate, including in an integrated server. The renderer and GUI belong on the client. A consumer running on a dedicated server must also keep client-only signatures out of its common entrypoint.

Use stable namespaced IDs for persisted data and public protocols. Make migrations explicit. Use a serverbound request for player intent and evaluate permissions and the current game state on the server. Client-side settings and control visibility do not authorize a server action.

Initialize process-wide services once. Scope world-specific objects to their server or dimension, and release listeners/references at the corresponding lifecycle transition. A service directory belongs to its creator; loader integration can report a mod present before it publishes a service. Feature-check at the point where both participants are ready.

Saphyra has no dependency on another Studio mod. Simulation algorithms, gameplay-specific packets, save schemas, menu policies, and optional optimization backends belong to consumers. Scheduling follows the logical server lifecycle. Simulation clocks and domain policies belong to consumers.
