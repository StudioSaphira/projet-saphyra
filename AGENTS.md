# Saphyra development

Saphyra is a Java 25 framework for Minecraft 26.4. Keep Common loader-neutral. Fabric and NeoForge adapt loader-specific operations. Keep platform resolution independent of Minecraft content registration. Use each caller's namespace and keep client classes out of dedicated-server entrypoints, signatures and static initializers.

## Language

Write source code, identifiers, Javadocs, comments, README and agent instructions, examples, technical documentation, logs, exceptions, diagnostic reports, changelogs and release notes in professional English. Translate existing French material when touching the relevant content. Player-visible text uses Minecraft translations with `en_us` as the reference and a corresponding `fr_fr` translation. Communicate with the project owner and report work in French. Use English for commit messages only when the owner explicitly authorizes a commit. These rules also apply to delegated agents.

## Scope and validation

- Preserve the universal distribution and loader-specific Maven artifacts. Keep the legacy lighting implementation excluded from releases.
- Prefer vanilla codecs, saved data, networking primitives, GUI widgets and ordinary Java libraries. Keep simulation and gameplay policies in consuming mods.
- Document public APIs in `documentation/` with ownership, initialization, threading, examples, limitations and failure behavior. Add regression tests for observable contracts.
- Run the three module builds and `buildAll` with the Gradle wrapper. Inspect the nested JARs and exercise runtime-sensitive behavior on both loaders, including the dedicated-server boundary. Report tests that were not run.
- Verify local changes against source. Use native Serena when available, targeted Graphify queries where useful, and RTK for supported commands. Preserve existing work. Do not commit or push without explicit authorization.
