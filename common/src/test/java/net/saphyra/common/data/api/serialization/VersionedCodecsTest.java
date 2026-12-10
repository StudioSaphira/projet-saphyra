package net.saphyra.common.data.api.serialization;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.serialization.Codec;
import com.mojang.serialization.JsonOps;
import java.util.Map;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.IntTag;
import net.minecraft.nbt.NbtOps;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class VersionedCodecsTest {
    private final Codec<String> schema = VersionedCodecs.envelope(2, Codec.STRING,
            Map.of(1, Codec.INT.map(value -> "level-" + value)));

    @Test
    void migratesJsonAndAlwaysWritesCurrentVersion() {
        String migrated = schema.parse(JsonOps.INSTANCE, JsonParser.parseString("{\"version\":1,\"data\":4}")).getOrThrow();
        assertEquals("level-4", migrated);
        var expected = JsonParser.parseString("{\"version\":2,\"data\":\"level-4\"}");
        assertEquals(expected, schema.encodeStart(JsonOps.INSTANCE, migrated).getOrThrow());
    }

    @Test
    void nbtRoundTripKeepsIntegerVersion() {
        var encoded = assertInstanceOf(CompoundTag.class, schema.encodeStart(NbtOps.INSTANCE, "open").getOrThrow());
        assertInstanceOf(IntTag.class, encoded.get("version"));
        assertEquals("open", schema.parse(NbtOps.INSTANCE, encoded).getOrThrow());
    }

    @Test
    void rejectsUnknownMalformedAndAmbiguousVersions() {
        for (String token : new String[]{"0", "-1", "3", "1.5", "1.0000000000000001", "4294967297", "null"}) {
            JsonObject document = new JsonObject();
            document.add("version", JsonParser.parseString(token));
            document.addProperty("data", 4);
            assertTrue(schema.parse(JsonOps.INSTANCE, document).error().isPresent(), token);
        }
        assertThrows(IllegalArgumentException.class, () -> VersionedCodecs.envelope(0, Codec.STRING, Map.of()));
        assertThrows(IllegalArgumentException.class, () -> VersionedCodecs.envelope(1, Codec.STRING, Map.of(1, Codec.STRING)));
    }
}
