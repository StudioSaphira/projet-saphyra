# Framework API guide

Saphyra targets Minecraft 26.4, Java 25, Fabric and NeoForge. Public Common packages start with `net.saphyra.common`. The loader entrypoints install adapters and listeners; consumers own resource identifiers, gameplay rules, schemas and UI text.

| Capability | Responsibility | Developer guide |
| --- | --- | --- |
| Platform and registries | Resolve loader backends and register Minecraft content under its owning mod | [Platform and registry](../docs/platforms.md) |
| Utilities and logging | Construct qualified identifiers and obtain stable logger categories | [Core tools](core-tools.md) |
| Lifecycle and events | Observe logical server/world transitions and publish typed notifications | [Lifecycle and events](lifecycle-events.md) |
| Serialization, configuration and persistence | Migrate encoded data, load settings and save dimension-local state | [Data](data.md) |
| Service discovery and integration | Publish runtime services and query optional mod presence/version | [Core tools](core-tools.md) |
| Networking and GUI | Send typed play payloads and build client interfaces backed by server-owned state | [Networking and GUI](networking-gui.md) |
| Diagnostics and reports | Execute scoped probes and export versioned snapshots | [Core tools](core-tools.md) |

The [consumer audit](consumer-audit.md) records which existing responsibilities informed this design.

## Ownership and dependencies

Registry consumers call `PlatformRegistry.forMod`; loader backends are selected through the Platform API. The registry does not own service discovery. Common uses Minecraft identifiers, codecs, components and saved data directly. Server lifecycle events supply logical-server objects; physical-client setup is separate, including in an integrated server. The renderer and GUI belong on the client. A consumer running on a dedicated server must also keep client-only signatures out of its common entrypoint.

Use stable namespaced IDs for persisted data and public protocols. Make migrations explicit. Use a serverbound request for player intent and evaluate permissions and the current game state on the server. Client-side settings and control visibility do not authorize a server action.

Initialize process-wide services once. Scope world-specific objects to their server or dimension, and release listeners/references at the corresponding lifecycle transition. A service directory belongs to its creator; loader integration can report a mod present before it publishes a service. Feature-check at the point where both participants are ready.

Saphyra has no dependency on another Studio mod. Simulation algorithms, gameplay-specific packets, save schemas, menu policies, and optional optimization backends belong to consumers. Task scheduling, simulation clocks, animation and model systems are outside the Phase 3 contracts.
