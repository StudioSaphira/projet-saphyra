package net.saphyra.common.data.api.serialization;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.Decoder;
import com.mojang.serialization.DynamicOps;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.PrimitiveCodec;
import java.math.BigDecimal;
import java.util.HashMap;
import java.util.Map;
import java.util.Objects;

/** Creates versioned envelopes for consumer-defined Mojang codecs in JSON, NBT or other DynamicOps. */
public final class VersionedCodecs {
    private static final Codec<Integer> VERSION = new PrimitiveCodec<>() {
        @Override
        public <N> DataResult<Integer> read(DynamicOps<N> ops, N input) {
            return ops.getNumberValue(input).flatMap(number -> {
                try {
                    int value = new BigDecimal(number.toString()).intValueExact();
                    if (value >= 1) return DataResult.success(value);
                } catch (ArithmeticException | NumberFormatException invalid) {
                    // A schema is selected only when the complete version number is representable.
                }
                return DataResult.error(() -> "Expected a positive integer version, got " + number);
            });
        }

        @Override
        public <N> N write(DynamicOps<N> ops, Integer version) {
            return ops.createInt(version);
        }
    };

    private VersionedCodecs() {}

    /**
     * Stores an integer {@code version} and a {@code data} field. Writes the current version and
     * accepts only the versions declared here. Each legacy decoder must return today's value type.
     * Version numbers start at one. Use the same codec for a document's entire lifetime.
     *
     * @throws IllegalArgumentException if the current version is not positive, or a legacy version
     *         falls outside [1, currentVersion)
     */
    public static <T> Codec<T> envelope(int currentVersion, Codec<T> current, Map<Integer, ? extends Decoder<T>> legacy) {
        Objects.requireNonNull(current, "current");
        if (currentVersion < 1) throw new IllegalArgumentException("The current version must be positive");
        Map<Integer, MapCodec<T>> versions = new HashMap<>();
        versions.put(currentVersion, current.fieldOf("data"));
        legacy.forEach((version, decoder) -> {
            if (version < 1 || version >= currentVersion) {
                throw new IllegalArgumentException("Invalid legacy version " + version + " for current version " + currentVersion);
            }
            versions.put(version, Codec.of(current, Objects.requireNonNull(decoder, "decoder")).fieldOf("data"));
        });
        return VERSION.partialDispatch("version", value -> DataResult.success(currentVersion),
                version -> versions.containsKey(version) ? DataResult.success(versions.get(version))
                        : DataResult.error(() -> "Unsupported schema version " + version + " (current " + currentVersion + ")"));
    }
}
