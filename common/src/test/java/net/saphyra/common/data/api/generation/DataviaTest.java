package net.saphyra.common.data.api.generation;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.serialization.Codec;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletionException;
import net.minecraft.SharedConstants;
import net.minecraft.data.CachedOutput;
import net.minecraft.data.DataGenerator;
import net.minecraft.data.PackOutput;
import net.minecraft.resources.Identifier;
import net.saphyra.common.core.api.registry.PlatformRegistryObject;
import net.saphyra.common.core.api.utilities.ModNamespace;
import net.saphyra.common.data.api.serialization.VersionedCodecs;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import static net.minecraft.data.PackOutput.Target.DATA_PACK;
import static org.junit.jupiter.api.Assertions.*;

class DataviaTest {
    private static final ModNamespace OWNER = new ModNamespace("example");
    private static final Identifier ORE = OWNER.id("nickel_ore");
    private static final Identifier DEEP = OWNER.id("deepslate_nickel_ore");
    private static final String TAG = "data/example/tags/block/nickel.json";

    @TempDir Path temp;

    private Datavia pack() {
        return new Datavia(new PackOutput(temp.resolve("out")), OWNER, temp.resolve("handwritten"));
    }

    private JsonObject read(String path) throws IOException {
        return JsonParser.parseString(Files.readString(temp.resolve("out").resolve(path))).getAsJsonObject();
    }

    @Test
    void vanillaDataGeneratorSupportsUpdatesAndCache() throws IOException {
        SharedConstants.tryDetectVersion();
        for (String text : List.of("Nickel", "Nickel Ore", "Nickel Ore")) {
            var generator = new DataGenerator.Cached(temp.resolve("out"), SharedConstants.getCurrentVersion(), true);
            generator.getVanillaPack(true).addProvider(output ->
                    new Datavia(output, OWNER).cube(ORE).language("en_us", Map.of("block.example.nickel_ore", text)));
            generator.run();
            assertEquals(text, read("assets/example/lang/en_us.json").get("block.example.nickel_ore").getAsString());
        }
    }

    @Test
    void familyUsesRegistryIdsAndVanillaPaths() throws IOException {
        PlatformRegistryObject<Object> block = new PlatformRegistryObject<>() {
            public Identifier getId() { return ORE; }
            public Object get() { return fail("Registry value accessed during generation"); }
        };
        pack().include(data -> data.cube(block).item(OWNER.id("raw_nickel")))
                .blockTag(OWNER.id("nickel"), List.of(ORE, DEEP, DEEP)).run(CachedOutput.NO_CACHE).join();
        String model = "example:block/nickel_ore";
        assertEquals(model, read("assets/example/blockstates/nickel_ore.json")
                .getAsJsonObject("variants").getAsJsonObject("").get("model").getAsString());
        assertEquals(model, read("assets/example/items/nickel_ore.json")
                .getAsJsonObject("model").get("model").getAsString());
        assertEquals("minecraft:block/cube_all", read("assets/example/models/block/nickel_ore.json").get("parent").getAsString());
        assertEquals("example:item/raw_nickel", read("assets/example/models/item/raw_nickel.json")
                .getAsJsonObject("textures").get("layer0").getAsString());
        assertEquals(2, read(TAG).getAsJsonArray("values").size());
    }

    @Test
    void inputOrderDoesNotChangeBytesAndUpdatesRespectManualEdits() throws IOException {
        Path tag = temp.resolve("out").resolve(TAG);
        pack().blockTag(OWNER.id("nickel"), List.of(ORE, DEEP)).run(CachedOutput.NO_CACHE).join();
        var first = Files.readAllBytes(tag);
        pack().blockTag(OWNER.id("nickel"), List.of(DEEP, ORE)).run(CachedOutput.NO_CACHE).join();
        assertArrayEquals(first, Files.readAllBytes(tag));
        pack().blockTag(OWNER.id("nickel"), List.of(DEEP)).run(CachedOutput.NO_CACHE).join();
        assertEquals(1, read(TAG).getAsJsonArray("values").size());
        Files.writeString(tag, "manual edit");
        var plan = pack().blockTag(OWNER.id("nickel"), List.of(ORE));
        assertThrows(CompletionException.class, () -> plan.run(CachedOutput.NO_CACHE).join());
        assertEquals("manual edit", Files.readString(tag));
    }

    @Test
    void validatesBeforeWritingAndAcceptsManualReferences() throws IOException {
        Path manual = temp.resolve("handwritten/assets/example/models/block/nickel_ore.json");
        var plan = pack().itemDefinition(ORE, ORE.withPrefix("block/"));
        var failure = assertThrows(CompletionException.class, () -> plan.run(CachedOutput.NO_CACHE).join());
        assertTrue(failure.getMessage().contains("Missing reference"));
        assertFalse(Files.exists(temp.resolve("out")));
        Files.createDirectories(manual.getParent());
        Files.writeString(manual, "{}");
        assertThrows(CompletionException.class, () -> pack().cube(ORE).run(CachedOutput.NO_CACHE).join());
        assertFalse(Files.exists(temp.resolve("out")));
        plan.run(CachedOutput.NO_CACHE).join();
        assertEquals("{}", Files.readString(manual));
    }

    @Test
    void validatesOutputAndPropagatesWriteFailures() {
        assertThrows(IllegalArgumentException.class, () -> pack().cube(ORE).cube(ORE));
        assertThrows(IllegalArgumentException.class, () -> pack().cube(OWNER.id("a/../ore")));
        assertThrows(IllegalArgumentException.class, () -> pack().cube(Identifier.parse("other:ore")));
        assertThrows(IllegalArgumentException.class, () -> pack().json(DATA_PACK, "../secret", ORE, new JsonObject()));
        assertThrows(IllegalArgumentException.class, () -> new Datavia(new PackOutput(temp), OWNER, temp));
        assertThrows(CompletionException.class, () -> pack().cube(ORE).run((path, bytes, hash) -> {
            throw new IOException("Simulated disk failure");
        }).join());
    }

    @Test
    void refusesToAdoptAnIdenticalButUntrackedFile() throws IOException {
        pack().cube(ORE).run(CachedOutput.NO_CACHE).join();
        Files.delete(temp.resolve("out/.cache/datavia-example.json"));
        var failure = assertThrows(CompletionException.class, () -> pack().cube(ORE).run(CachedOutput.NO_CACHE).join());
        assertTrue(failure.getMessage().contains("Untracked"));
    }

    @Test
    void retriesAnInterruptedFamilyWithoutAdoptingUnrelatedFiles() {
        var plan = pack().cube(ORE);
        assertThrows(CompletionException.class, () -> plan.run((path, bytes, hash) -> {
            if (path.endsWith("items/nickel_ore.json")) throw new IOException("Full disk");
            CachedOutput.NO_CACHE.writeIfNeeded(path, bytes, hash);
        }).join());
        assertTrue(Files.exists(temp.resolve("out/assets/example/blockstates/nickel_ore.json")));
        pack().cube(ORE).run(CachedOutput.NO_CACHE).join();
        assertTrue(Files.exists(temp.resolve("out/assets/example/items/nickel_ore.json")));
        assertFalse(Files.exists(temp.resolve("out/.cache/datavia-example.json.pending")));
    }

    @Test
    void versionedConsumerCodecAndCustomDirectory() throws IOException {
        var schema = VersionedCodecs.envelope(1, Codec.INT, Map.of());
        pack().encode(DATA_PACK, "example/machines", ORE, schema, 17).run(CachedOutput.NO_CACHE).join();
        var json = read("data/example/example/machines/nickel_ore.json");
        assertEquals(17, json.get("data").getAsInt());
        assertEquals(1, json.get("version").getAsInt());
        assertThrows(IllegalArgumentException.class,
                () -> pack().encode(DATA_PACK, "limits", ORE, Codec.intRange(0, 3), 9));
    }
}
