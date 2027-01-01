# Phase 3 consumer audit

The reviewed checkouts contain different Minecraft targets. This audit identifies use cases. A 1.21.1 consumer still requires its own port before it can load a 26.4.1 binary.

| Project | Existing responsibility observed | Saphyra decision |
| --- | --- | --- |
| Saphyra | PlatformServices installs one backend; PlatformRegistry owns content registration. Rendering, geometry, and early Fabric bootstrap already exist. | Reuse the platform extension mechanism. Keep named services independent from game registries. RGB remains excluded. |
| Orevia | Its registrations and mineral placement data use mod-owned identifiers and vanilla world-generation configuration. | Provide a reusable namespace and validation utilities. Keep mineral distributions and recipes in Orevia. |
| Ferralis | Its platform and registries describe machine/content ownership. It also carries its own constants. | Preserve consumer ownership and provide common logging and integration queries. Keep industrial simulation outside the framework. |
| Genesis | Reader directory data is dimension-local. Reader packets and screens implement menu-specific UI and authorization. Container screens use common panel/slot drawing patterns. | Expose versioned data, bounded networking contracts and client screen support. Keep access rules, packet contents and screen layouts in Genesis. |

No consumer migration is required to build Saphyra. No reverse dependency on a reviewed mod, optional simulator or optimization provider is introduced.
