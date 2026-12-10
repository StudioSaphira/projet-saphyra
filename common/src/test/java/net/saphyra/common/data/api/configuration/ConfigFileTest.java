package net.saphyra.common.data.api.configuration;

import com.mojang.serialization.Codec;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;
import net.minecraft.resources.Identifier;
import net.saphyra.common.data.api.serialization.VersionedCodecs;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import static org.junit.jupiter.api.Assertions.*;

class ConfigFileTest {
    @TempDir Path root;

    private ConfigFile<Integer> limit() {
        return new ConfigFile<>(root, Identifier.fromNamespaceAndPath("demo", "machines/limit"),
                VersionedCodecs.envelope(1, Codec.intRange(1, 16), Map.of()), () -> 4);
    }

    @Test
    void defaultsRoundTripAndInvalidReplacement() throws IOException {
        var file = limit();
        assertEquals(root.resolve("demo/machines/limit.json"), file.path());
        assertEquals(4, file.load());
        assertFalse(Files.exists(file.path()));
        file.save(8);
        file.save(11);
        assertEquals(11, file.load());
        var previous = Files.readString(file.path());
        assertThrows(IOException.class, () -> file.save(99));
        assertEquals(previous, Files.readString(file.path()));
    }

    @Test
    void leavesUserFilesIntactOnSyntaxOrSchemaErrors() throws IOException {
        var file = limit();
        Files.createDirectories(file.path().getParent());
        for (var input : new String[]{"", "{", "{version:1,data:3}", "{\"version\":5,\"data\":3}", "{\"version\":1,\"data\":22}"}) {
            Files.writeString(file.path(), input);
            assertThrows(IOException.class, file::load, input);
            assertEquals(input, Files.readString(file.path()));
        }
    }

    @Test
    void rejectsEscapesAndWindowsDeviceNames() {
        for (String name : new String[]{"../escape", "/absolute", "a//b", "a/./b", "a/nul.txt", "a/prn", "a/name."}) {
            assertThrows(IllegalArgumentException.class, () -> new ConfigFile<>(root,
                    Identifier.fromNamespaceAndPath("demo", name), Codec.INT, () -> 1), name);
        }
        assertThrows(IllegalArgumentException.class, () -> new ConfigFile<>(root,
                Identifier.fromNamespaceAndPath("nul", "file"), Codec.INT, () -> 1));
    }
}
