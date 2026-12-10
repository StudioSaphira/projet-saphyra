package net.saphyra.common.core.api.utilities;

import java.util.Objects;
import net.minecraft.resources.Identifier;

/** An explicit, reusable owner for a mod's resource identifiers. */
public record ModNamespace(String value) {

    /** Requires a nonempty Minecraft namespace; never substitutes the vanilla namespace. */
    public ModNamespace {
        Objects.requireNonNull(value, "value");
        if (value.isEmpty() || !Identifier.isValidNamespace(value)) {
            throw new IllegalArgumentException("Invalid mod namespace: " + value);
        }
    }

    /** Creates an identifier in this namespace from a nonempty Minecraft resource path. */
    public Identifier id(String path) {
        if (Objects.requireNonNull(path, "path").isEmpty()) {
            throw new IllegalArgumentException("Resource path must not be empty");
        }
        return Identifier.fromNamespaceAndPath(value, path);
    }
}
