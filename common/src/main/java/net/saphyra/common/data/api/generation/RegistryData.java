package net.saphyra.common.data.api.generation;

import com.google.gson.JsonElement;
import com.mojang.serialization.Codec;
import com.mojang.serialization.JsonOps;
import java.util.Objects;
import net.minecraft.advancements.Advancement;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.Registries;
import net.minecraft.data.PackOutput;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.RegistryOps;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.level.storage.loot.LootTable;

/**
 * Adds registry-backed definitions to an existing Datavia plan. Construct during data generation
 * after the loader has supplied its registry lookup. Vanilla codecs control the serialized schema.
 */
public final class RegistryData {
    private final Datavia plan;
    private final RegistryOps<JsonElement> ops;

    /** Uses the same registry snapshot for every declaration in this family. */
    public RegistryData(Datavia plan, HolderLookup.Provider registries) {
        this.plan = Objects.requireNonNull(plan);
        this.ops = registries.createSerializationContext(JsonOps.INSTANCE);
    }

    /** Adds a crafting, cooking or custom recipe using its registered serializer. */
    public RegistryData recipe(Identifier id, Recipe<?> recipe) {
        return entry(ResourceKey.create(Registries.RECIPE, id), Recipe.DIRECT_CODEC, recipe);
    }

    /** Adds an advancement including its criteria and rewards. */
    public RegistryData advancement(Identifier id, Advancement advancement) {
        return entry(ResourceKey.create(Registries.ADVANCEMENT, id), Advancement.CODEC, advancement);
    }

    /** Adds a loot table. Include the category in the path, for example blocks/marble. */
    public RegistryData lootTable(Identifier id, LootTable table) {
        return entry(ResourceKey.create(Registries.LOOT_TABLE, id), LootTable.DIRECT_CODEC, table);
    }

    /** Derives the pack directory from a typed registry key. Supply the direct element codec. */
    public <T> RegistryData entry(ResourceKey<T> key, Codec<T> codec, T value) {
        String directory = Registries.elementsDirPath(key.registryKey());
        plan.encode(PackOutput.Target.DATA_PACK, directory, key.identifier(), ops, codec, value);
        return this;
    }
}
