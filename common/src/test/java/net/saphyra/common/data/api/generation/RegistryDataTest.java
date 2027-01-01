package net.saphyra.common.data.api.generation;

import com.google.gson.JsonParser;
import com.mojang.serialization.JsonOps;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import net.minecraft.SharedConstants;
import net.minecraft.advancements.Advancement;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.data.CachedOutput;
import net.minecraft.data.PackOutput;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.Bootstrap;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.level.storage.loot.LootTable;
import net.saphyra.common.core.api.utilities.ModNamespace;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import static org.junit.jupiter.api.Assertions.*;

class RegistryDataTest {
    @Test
    void generatedDataRoundTripsThroughNativeCodecs(@TempDir Path output) throws IOException {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
        var registries = RegistryAccess.fromRegistryOfRegistries(BuiltInRegistries.REGISTRY);
        var ops = registries.createSerializationContext(JsonOps.INSTANCE);
        var owner = new ModNamespace("sample");
        var plan = new Datavia(new PackOutput(output), owner);
        var recipe = Recipe.DIRECT_CODEC.parse(ops, JsonParser.parseString("""
                {"type":"minecraft:smelting","ingredient":"minecraft:raw_iron",
                 "result":{"id":"minecraft:iron_ingot"},"experience":0.7,"cookingtime":200}
                """)).getOrThrow();
        var advancement = Advancement.CODEC.parse(ops, JsonParser.parseString("""
                {"criteria":{"manual":{"trigger":"minecraft:impossible"}}}
                """)).getOrThrow();
        var key = ResourceKey.create(Registries.DAMAGE_TYPE, owner.id("steam"));
        var steam = new DamageType("sample.steam", 0.1F);
        new RegistryData(plan, registries)
                .entry(key, DamageType.DIRECT_CODEC, steam)
                .recipe(owner.id("smelt"), recipe)
                .advancement(owner.id("unlock"), advancement)
                .lootTable(owner.id("blocks/ore"), LootTable.EMPTY);
        plan.run(CachedOutput.NO_CACHE).join();

        var data = output.resolve("data/sample");
        var dynamic = JsonParser.parseString(Files.readString(data.resolve("damage_type/steam.json")));
        assertEquals(steam, DamageType.DIRECT_CODEC.parse(ops, dynamic).getOrThrow());
        var cooked = JsonParser.parseString(Files.readString(data.resolve("recipe/smelt.json")));
        var unlocked = JsonParser.parseString(Files.readString(data.resolve("advancement/unlock.json")));
        var loot = JsonParser.parseString(Files.readString(data.resolve("loot_table/blocks/ore.json")));
        assertEquals(recipe.getType(), Recipe.DIRECT_CODEC.parse(ops, cooked).getOrThrow().getType());
        assertTrue(Advancement.CODEC.parse(ops, unlocked).getOrThrow().criteria().containsKey("manual"));
        assertTrue(LootTable.DIRECT_CODEC.parse(ops, loot).isSuccess());
    }
}
