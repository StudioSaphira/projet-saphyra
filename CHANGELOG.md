# Unreleased - Phase 4, animation and stabilization

- Target Minecraft 26.4.1 on Fabric and NeoForge with Java 25.
- Animate model offsets with client tracks, visual cues and transitions.
- Synchronize versioned playback snapshots over optional server-to-client channels.

# Unreleased - Phase 4, visual infrastructure

- Added Visoria client bindings, submission contexts, device feature checks and reload-scoped resource ownership.
- Added bounded model caches and composite model submission with isolated part transforms.
- Shared the GUI slot bevel with the rendering API.

# Unreleased - Phase 4, permissions and data generation

- Added server permissions for command predicates, interactions and validated play requests, including an optional policy provider.
- Added Datavia for deterministic resource families, tags, localization, registry-backed data and protected output.

# Unreleased - Phase 4, execution infrastructure

- Added bounded compute and I/O workers, game-thread dispatch and owner-scoped task scheduling.
- Added the END_TICK server event, per-level cancellation, diagnostics and optional execution policies.

# Unreleased — Phase 3

- Added namespaced utilities, logging, lifecycle notifications, events, typed data, optional service discovery and integration queries.
- Added play networking, client GUI foundations, diagnostic probes and versioned diagnostic reports for Minecraft 26.4.
- See [the API guide](documentation/README.md) for initialization, threading and usage examples.

# Beta-Release 4 - 0.4 - 

## Additions
- 

## Changes
- Changed internal logo
- Changed NeoForge/Fabric metadata

------------------------------------------------------------------

# Beta-Release 3 - 0.3 - First Compatibility

## Additions
- Compatibility to Sodium
- Compatibility to Iris and some shaders, listed down below :
  - Bliss
  - BSL
  - Complementary Reimagined/Unbound
  - MakeUp-UltraFast
  - Photon
  - Solas

------------------------------------------------------------------

# Beta-Release 2 - 0.2 - Rendering

## Additions 
- Rendering API for Copycat blocks
- Lighting API for custom colored light

------------------------------------------------------------------

# Beta-Release 1 - 0.1 - Framework

## Additions
- Platform Support for Studio Saphira's other mods