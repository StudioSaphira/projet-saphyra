# Saphyra

Saphyra is Studio Saphira's cross-loader framework for Minecraft Java Edition. Mods use one Common API for registries, server lifecycle, scheduling, permissions, data generation, communication, diagnostics, rendering, model composition and animation. Fabric and NeoForge supply the loader-specific behavior.

## Install

Use **Minecraft 26.4.1 and Java 25**. Install Fabric Loader with Fabric API, or install NeoForge. Place the universal Saphyra JAR in the instance's `mods` directory. The current compatible loader versions are declared in [gradle.properties](gradle.properties).

## Build and develop

From the repository root on Windows:

```powershell
.\gradlew.bat :common:build :fabric:build :neoforge:build buildAll
```

The universal JAR is written to `build/distributions/`. It contains separate Fabric and NeoForge runtimes. The build runs `verifyUniversalJar` to check the embedded runtimes, required metadata and excluded lighting resources. Use the wrapper's `publishToMavenLocal` task for local consumer development. The Common artifact is a compile-time dependency. Install the universal JAR in the game instance.

- [Platform services, registry ownership, and Maven dependencies](docs/platforms.md)
- [Framework API guide and architecture](documentation/README.md)
- [Animation and playback synchronization](documentation/animation.md)
- [Development conventions](AGENTS.md)

The legacy lighting sources are retained for future migration and excluded from the Java 25 distribution.

© 2026 Studio Saphira. [License](LICENSE.md).
