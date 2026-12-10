package net.saphyra.common.data.api.configuration;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonElement;
import com.google.gson.JsonParseException;
import com.google.gson.Strictness;
import com.mojang.serialization.Codec;
import com.mojang.serialization.JsonOps;
import java.io.IOException;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.NoSuchFileException;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.Objects;
import java.util.function.Supplier;
import net.minecraft.resources.Identifier;
import net.saphyra.common.core.api.utilities.ResourcePaths;

/** Reads and atomically replaces a UTF-8 JSON settings file under a mod's namespace. */
public final class ConfigFile<T> {
    private static final Gson JSON = new GsonBuilder().setPrettyPrinting().setStrictness(Strictness.STRICT).create();
    private final Path path;
    private final Codec<T> codec;
    private final Supplier<T> defaults;

    /** Binds a codec and default factory to {@code root/namespace/path.json}. Performs no I/O. */
    public ConfigFile(Path root, Identifier id, Codec<T> codec, Supplier<T> defaults) {
        Path relative = ResourcePaths.relative(id);
        this.path = root.resolve(relative.resolveSibling(relative.getFileName() + ".json")).toAbsolutePath().normalize();
        this.codec = Objects.requireNonNull(codec, "codec");
        this.defaults = Objects.requireNonNull(defaults, "defaults");
    }

    /** Returns the absolute settings path, suitable for diagnostics. */
    public Path path() {
        return path;
    }

    /**
     * Reads and validates the file. A missing file yields validated defaults without creating a file.
     * An unreadable or malformed file results in an IOException. Loading never writes to disk.
     */
    public T load() throws IOException {
        try (Reader reader = Files.newBufferedReader(path, StandardCharsets.UTF_8)) {
            JsonElement document = JSON.fromJson(reader, JsonElement.class);
            if (document == null) throw new IOException("Empty configuration file: " + path);
            return codec.parse(JsonOps.INSTANCE, document).getOrThrow(this::invalid);
        } catch (NoSuchFileException missing) {
            T value = Objects.requireNonNull(defaults.get(), "default value");
            encode(value);
            return value;
        } catch (JsonParseException invalid) {
            throw new IOException("Cannot read configuration " + path, invalid);
        }
    }

    /**
     * Validates before writing, creates parent directories and replaces the complete file with an
     * atomic move on the same filesystem. An unsupported atomic move is reported as an IOException.
     * Concurrent whole-file writes use last-replacement-wins semantics.
     */
    public void save(T value) throws IOException {
        JsonElement document = encode(value);
        Files.createDirectories(path.getParent());
        Path temporary = Files.createTempFile(path.getParent(), ".settings-", ".tmp");
        try {
            Files.writeString(temporary, JSON.toJson(document) + "\n", StandardCharsets.UTF_8);
            Files.move(temporary, path, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
        } finally {
            Files.deleteIfExists(temporary);
        }
    }

    private JsonElement encode(T value) throws IOException {
        return codec.encodeStart(JsonOps.INSTANCE, Objects.requireNonNull(value, "value")).getOrThrow(this::invalid);
    }

    private IOException invalid(String detail) {
        return new IOException("Invalid configuration " + path + ": " + detail);
    }
}
