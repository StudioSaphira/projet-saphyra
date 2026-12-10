package net.saphyra.common.data.api.persistence;

import com.mojang.datafixers.util.Either;
import com.mojang.serialization.Codec;
import com.mojang.serialization.Dynamic;
import java.util.Objects;
import java.util.function.Supplier;
import net.minecraft.nbt.NbtOps;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;
import net.saphyra.common.core.api.utilities.ResourcePaths;

/** A typed, dimension-local saved value. Declare one key per identifier and use immutable values. */
public final class DimensionData<T> {
    private final Codec<T> codec;
    private final Supplier<T> initialValue;
    private final SavedDataType<Entry<T>> type;

    /**
     * Defines the storage key. Supply a versioned codec for evolving schemas and a fresh immutable
     * initial value. Saphyra delegates storage, autosave and registry lookup to Minecraft.
     */
    public DimensionData(Identifier id, Codec<T> codec, Supplier<T> initialValue) {
        ResourcePaths.relative(id);
        this.codec = Objects.requireNonNull(codec, "codec");
        this.initialValue = Objects.requireNonNull(initialValue, "initialValue");
        // Preserve unrecognized data as an opaque value. A failed parse must not look like a new world.
        Codec<Entry<T>> stored = Codec.either(codec, Codec.PASSTHROUGH).xmap(Entry::new, entry -> entry.contents);
        this.type = new SavedDataType<>(id, () -> new Entry<>(Either.left(
                Objects.requireNonNull(initialValue.get(), "initial value"))), stored, null);
    }

    /** Returns the immutable value on the logical server thread, initializing a missing entry. */
    public T get(ServerLevel level) {
        Entry<T> entry = find(level);
        return entry == null ? store(level, initialValue.get()) : entry.contents.left().orElseThrow();
    }

    /** Validates and replaces the value on the logical server thread and marks it for vanilla autosave. */
    public void set(ServerLevel level, T value) {
        find(level);
        store(level, value);
    }

    private Entry<T> find(ServerLevel level) {
        if (!level.getServer().isSameThread()) {
            throw new IllegalStateException("Access to " + type.id() + " requires the server thread");
        }
        Entry<T> entry = level.getDataStorage().get(type);
        if (entry != null && entry.contents.right().isPresent()) {
            throw new IllegalStateException("Stored data for " + type.id() + " cannot be decoded by its current schema");
        }
        return entry;
    }

    private T store(ServerLevel level, T value) {
        codec.encodeStart(level.registryAccess().createSerializationContext(NbtOps.INSTANCE),
                Objects.requireNonNull(value, "value")).getOrThrow(message ->
                        new IllegalArgumentException("Invalid value for " + type.id() + ": " + message));
        level.getDataStorage().set(type, new Entry<>(Either.left(value)));
        return value;
    }

    private static final class Entry<T> extends SavedData {
        private final Either<T, Dynamic<?>> contents;

        private Entry(Either<T, Dynamic<?>> contents) {
            this.contents = contents;
        }
    }
}
