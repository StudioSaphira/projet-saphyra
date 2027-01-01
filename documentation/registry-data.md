# Registry-backed data generation

Use `net.saphyra.common.data.api.generation.RegistryData` with a [Datavia plan](datavia.md) to encode Minecraft definitions from a single registry snapshot. Construct it after the loader's registry lookup future resolves, before running the provider. The helper uses Minecraft's RegistryOps, Registries.elementsDirPath and the direct codecs for each element. It adds declarations to the same duplicate, ownership and output checks as other Datavia resources.

```java
static Datavia definitions(PackOutput output, HolderLookup.Provider lookup,
                           Recipe<?> recipe, Advancement advancement, LootTable drops) {
    var owner = new ModNamespace("example");
    var plan = new Datavia(output, owner, Path.of("src/main/resources"));
    new RegistryData(plan, lookup)
            .recipe(owner.id("smelt_nickel"), recipe)
            .advancement(owner.id("recipes/smelt_nickel"), advancement)
            .lootTable(owner.id("blocks/nickel_ore"), drops);
    return plan;
}
```

Supply the correct manual root relative to the generator's working directory. Use consumer-owned IDs for output. Minecraft 26.4.1 writes these documents under `data/example/recipe`, `data/example/advancement` and `data/example/loot_table`. An advancement's rewards and its recipe identifier must agree. Set recipe criteria and loot conditions in the consumer before encoding.

For dynamic registries, supply a typed resource key and the direct element codec. For example, with a damage type and a key from `ResourceKey.create(Registries.DAMAGE_TYPE, owner.id("steam"))`, call `data.entry(key, DamageType.DIRECT_CODEC, damageType)`. The key supplies the registry directory and the output identifier. The registry snapshot resolves holders during encoding. Register serializers and bootstrap referenced entries first. An unresolved reference can fail encoding. Declare extra pack-file dependencies using `Datavia.require` where needed.

Build the plan on one generation thread. Use the loader's registry future asynchronously and avoid waiting on the same executor. Register one combined Datavia provider per namespace and output root. Never run this from a player tick or a gameplay event. Prefer native recipe or loot builders for constructing the values. The helper encodes them, while the consumer owns progression, balance and registry bootstrap.
