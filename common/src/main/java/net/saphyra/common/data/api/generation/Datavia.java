package net.saphyra.common.data.api.generation;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.mojang.serialization.Codec;
import com.mojang.serialization.DynamicOps;
import com.mojang.serialization.JsonOps;
import java.nio.file.Path;
import java.util.Collection;
import java.util.Map;
import java.util.Objects;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.concurrent.CompletableFuture;
import java.util.function.Consumer;
import net.minecraft.data.CachedOutput;
import net.minecraft.data.DataProvider;
import net.minecraft.data.PackOutput;
import net.minecraft.data.PackOutput.Target;
import net.minecraft.resources.Identifier;
import net.saphyra.common.core.api.registry.PlatformRegistryObject;
import net.saphyra.common.core.api.utilities.ModNamespace;
import net.saphyra.common.core.api.utilities.ResourcePaths;

/**
 * Development-only Minecraft provider for one mod. Declare resources before the first run,
 * then register the provider with a native data pack generator. All JSON is snapshotted.
 */
public final class Datavia implements DataProvider {
    private final ModNamespace owner;
    private final PackOutput output;
    private final GenerationFiles files;

    /** Use a dedicated generated directory and supply the roots of all hand-authored packs. */
    public Datavia(PackOutput output, ModNamespace owner, Path... manualRoots) {
        this.owner = Objects.requireNonNull(owner);
        this.output = Objects.requireNonNull(output);
        ResourcePaths.relative(owner.id("validation"));
        if (owner.value().equals("minecraft")) throw new IllegalArgumentException("Expected a mod namespace");
        files = new GenerationFiles(output.getOutputFolder(), owner, manualRoots);
    }

    /** Invokes a consumer-defined family during setup. Duplicate paths across families are errors. */
    public Datavia include(Consumer<Datavia> family) {
        family.accept(this);
        return this;
    }

    /** Reads only the registry identifier, even when the object has not been bound yet. */
    public Datavia cube(PlatformRegistryObject<?> block) {
        return cube(block.getId());
    }

    /** Generates the blockstate, cube_all model and matching block-item definition. */
    public Datavia cube(Identifier block) {
        Identifier model = block.withPrefix("block/");
        JsonObject textures = new JsonObject();
        textures.addProperty("all", model.toString());
        model(model, "minecraft:block/cube_all", textures);

        JsonObject variant = new JsonObject();
        variant.addProperty("model", model.toString());
        JsonObject variants = new JsonObject();
        variants.add("", variant);
        JsonObject state = new JsonObject();
        state.add("variants", variants);
        json(Target.RESOURCE_PACK, "blockstates", block, state);
        return itemDefinition(block, model);
    }

    /** Generates a flat item model and its item definition. Supply {@code textures/item/<path>.png}. */
    public Datavia item(Identifier item) {
        Identifier model = item.withPrefix("item/");
        JsonObject textures = new JsonObject();
        textures.addProperty("layer0", model.toString());
        model(model, "minecraft:item/generated", textures);
        return itemDefinition(item, model);
    }

    private void model(Identifier id, String parent, JsonObject textures) {
        JsonObject definition = new JsonObject();
        definition.addProperty("parent", parent);
        definition.add("textures", textures);
        json(Target.RESOURCE_PACK, "models", id, definition);
    }

    /** Associates an item with a model. Local models must be declared or supplied by a manual pack. */
    public Datavia itemDefinition(Identifier item, Identifier model) {
        if (owner.value().equals(model.getNamespace())) require(Target.RESOURCE_PACK, "models", model);
        JsonObject node = new JsonObject();
        node.addProperty("type", "minecraft:model");
        node.addProperty("model", model.toString());
        JsonObject definition = new JsonObject();
        definition.add("model", node);
        return json(Target.RESOURCE_PACK, "items", item, definition);
    }

    /** Generates an additive block tag with sorted, unique members. */
    public Datavia blockTag(Identifier tag, Collection<Identifier> members) {
        return tag("block", tag, members);
    }

    /** Generates an additive tag in the given registry directory, including custom registries. */
    public Datavia tag(String registry, Identifier tag, Collection<Identifier> members) {
        JsonArray values = new JsonArray();
        for (Identifier member : new TreeSet<>(members)) values.add(member.toString());
        JsonObject declaration = new JsonObject();
        declaration.add("values", values);
        return json(Target.DATA_PACK, "tags/" + registry, tag, declaration);
    }

    /** Writes one complete locale dictionary, for example en_us or fr_fr. */
    public Datavia language(String locale, Map<String, String> translations) {
        JsonObject entries = new JsonObject();
        new TreeMap<>(translations).forEach((key, value) -> {
            if (key.isBlank()) throw new IllegalArgumentException("Empty translation key");
            entries.addProperty(key, Objects.requireNonNull(value));
        });
        return json(Target.RESOURCE_PACK, "lang", owner.id(locale), entries);
    }

    /** Encodes with ordinary JSON operations, including versioned consumer codecs. */
    public <T> Datavia encode(Target target, String directory, Identifier id, Codec<T> codec, T value) {
        return encode(target, directory, id, JsonOps.INSTANCE, codec, value);
    }

    /** Uses registry-aware JSON operations when encoding dynamic registry data. */
    public <T> Datavia encode(Target target, String directory, Identifier id, DynamicOps<JsonElement> ops,
                              Codec<T> codec, T value) {
        var encoded = codec.encodeStart(ops, value).getOrThrow(message ->
                new IllegalArgumentException("Cannot encode " + id + " in " + directory + ": " + message));
        return json(target, directory, id, encoded);
    }

    /** Declares a JSON document under a pack directory such as recipe, loot_table or advancement. */
    public Datavia json(Target target, String directory, Identifier id, JsonElement document) {
        if (!owner.value().equals(id.getNamespace())) throw new IllegalArgumentException("Foreign output " + id);
        if (document.isJsonNull()) throw new IllegalArgumentException("Missing document for " + id);
        files.add(path(target, directory, id), document.deepCopy());
        return this;
    }

    /** Requires a JSON file in this plan or a manual input root. Forward references are allowed. */
    public Datavia require(Target target, String directory, Identifier id) {
        files.require(path(target, directory, id));
        return this;
    }

    private Path path(Target target, String directory, Identifier id) {
        ResourcePaths.relative(owner.id(directory));
        ResourcePaths.relative(id);
        return output.createPathProvider(target, directory).json(id);
    }

    /** Validates the whole plan before writing. Errors are delivered through the returned future. */
    @Override
    public CompletableFuture<?> run(CachedOutput cache) {
        return files.run(cache);
    }

    /** Stable provider name for Minecraft's generation cache. */
    @Override
    public String getName() {
        return owner.value() + "/datavia";
    }
}
