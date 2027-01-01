# Datavia — resource and data generation

`net.saphyra.common.data.api.generation.Datavia` is a Minecraft 26.4.1 `DataProvider` for one mod and one output pack. It uses the native `PackOutput`, `DataProvider.saveStable` and `CachedOutput` contracts. The consumer owns its registry entries, textures, recipes and translation text. The provider has no gameplay startup hook. Register it only in a development data-generation entry point.

## Define the pack in Common

Keep one plan per owner and output root. Pass all existing, manually maintained resource directories as separate input roots. The following example accepts a block and its deep variant as registered handles. Both can still be unbound because the provider reads only `getId()`.

```java
static Datavia createPack(PackOutput output, Path manual,
                          PlatformRegistryObject<Block> ore,
                          PlatformRegistryObject<Block> deepOre) {
    var owner = new ModNamespace("example");
    return new Datavia(output, owner, manual)
            .include(pack -> pack.cube(ore).cube(deepOre))
            .blockTag(owner.id("nickel_ores"), List.of(ore.getId(), deepOre.getId()))
            .item(owner.id("raw_nickel"))
            .language("en_us", Map.of(
                    "block.example.nickel_ore", "Nickel Ore",
                    "block.example.deepslate_nickel_ore", "Deepslate Nickel Ore",
                    "item.example.raw_nickel", "Raw Nickel"))
            .language("fr_fr", Map.of(
                    "block.example.nickel_ore", "Minerai de nickel",
                    "block.example.deepslate_nickel_ore", "Minerai de nickel des abîmes",
                    "item.example.raw_nickel", "Nickel brut"));
}
```

Supply `assets/example/textures/block/nickel_ore.png`, `assets/example/textures/block/deepslate_nickel_ore.png` and `assets/example/textures/item/raw_nickel.png` in the manual pack. Register the corresponding block items in the consumer's Registry API. Datavia writes files and leaves registration to the consumer.

## Wire the native generator

Configure the consuming build's loader data-generation run to use a dedicated generated directory, for example `src/generated/resources`. Add the generated directory to the consumer's resources, excluding `.cache/**` from distributable artifacts. Resolve paths from a known project directory. Game runs often use a different working directory. Here the consumer passes the absolute manual input root through the JVM property `example.manualResources`. Both examples assume the consumer's `ExampleData.createPack` method above and registry handles named `ModBlocks.ORE` and `ModBlocks.DEEP_ORE`.

### Fabric

Implement `net.fabricmc.fabric.api.datagen.v1.DataGeneratorEntrypoint` and declare that implementation under the `fabric-datagen` entry point. The explicit factory type selects the loader overload.

```java
@Override
public void onInitializeDataGenerator(FabricDataGenerator generator) {
    Path manual = Path.of(System.getProperty("example.manualResources"));
    FabricDataGenerator.Pack.Factory<Datavia> factory = output ->
            ExampleData.createPack(output, manual, ModBlocks.ORE, ModBlocks.DEEP_ORE);
    generator.createPack().addProvider(factory);
}
```

### NeoForge

Subscribe on the mod event bus to `net.neoforged.neoforge.data.event.GatherDataEvent.Client` for a mixed asset and data run. A dedicated data-only run can register its own data-only plan on `GatherDataEvent.Server`. Choose one event per plan.

```java
@SubscribeEvent
public static void gather(GatherDataEvent.Client event) {
    Path manual = Path.of(System.getProperty("example.manualResources"));
    event.addProvider(output ->
            ExampleData.createPack(output, manual, ModBlocks.ORE, ModBlocks.DEEP_ORE));
}
```

## Resource contracts

| Method | Behavior |
| --- | --- |
| `include(family)` | Runs the supplied declaration callback immediately. Reusable families can share this plan and its duplicate checks. |
| `cube(id)` or `cube(handle)` | Declares the blockstate, `models/block` cube with a `minecraft:block/cube_all` parent and matching `items` definition pointing to the block model. |
| `item(id)` | Declares a flat `models/item` model using the `minecraft:item/generated` parent and its `items` definition. |
| `itemDefinition(item, model)` | Points an item to an arbitrary model. Local model references are validated after all declarations. |
| `blockTag(id, members)` and `tag(registry, id, members)` | Produce additive tags under `data/<owner>/tags/<registry>`. Members are sorted and deduplicated. Use registry directory names such as `block` or `item`. |
| `language(locale, entries)` | Writes one complete dictionary under `assets/<owner>/lang`. Supply `en_us` and `fr_fr` for user-facing keys. |
| `json(target, directory, id, document)` | Takes a deep copy of a JSON document. The consumer supplies the format and directory, for example `recipe`, `loot_table`, `advancement`, `models` or a custom path. |
| `encode(target, directory, id, codec, value)` | Encodes through Mojang JSON operations. The overload accepting DynamicOps supports registry-aware JSON. See [registry-backed data](registry-data.md) and [versioned codecs](data.md). |
| `require(target, directory, id)` | Declares a required JSON file that may appear later in the plan or in a manual root. |
| `getName()` and `run(cache)` | Expose the native provider identity and completion future. The loader owns execution. For isolated tests use `run(CachedOutput.NO_CACHE).join()` from a test thread. |

Use `PackOutput.Target.RESOURCE_PACK` for assets and `DATA_PACK` for server data. For external namespaces, registry membership, texture availability and arbitrary embedded JSON references, validate against the consumer's actual resource packs and registries. A successful JSON write does not prove a schema or every texture is valid. Use native typed providers for complex content that already has a suitable generator.

## Files, retries and diagnostics

Build the plan on one setup thread before its first run. Generation freezes declarations. A second concurrent run of the same provider fails. Do not start multiple writers for the same pack and namespace. Keep ownership of the filesystem tree, including symlinks, with the build. Use a local filesystem supporting atomic moves.

Datavia rejects invalid paths, foreign output namespaces, duplicate declarations and codec errors during setup. It stages the native JSON bytes in memory, then checks required files, manual collisions, and ownership of existing targets before any resource write. Use one generated root per pack and reserve it exclusively for data generation. Minecraft's own hash cache can remove stale files in this root, including files unknown to a provider. The manual directories must remain outside it.

The provider's `.cache/datavia-<owner>.json` stores SHA-256 digests. Preserve this cache alongside generated files. Untracked files are rejected even when byte-identical. An atomic pending journal permits retry after a partial write. Rerun the same generation after fixing the reported error. A truncated file or an edited output requires human inspection. Restore generated files and their matching cache together, or regenerate in a fresh directory. A failed generation can leave a subset of files on disk. Publish only successful output.

Validation failures list the conflicting paths through the exceptional completion of `run`. File errors include the failing path or output root. Native pack runs own stale file cleanup. Direct `NO_CACHE` runs only write the declared files and their manifest. No background generator is retained in game.
