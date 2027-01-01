package net.saphyra.common.communication.api.permissions;

import java.util.function.Predicate;
import net.minecraft.resources.Identifier;
import net.minecraft.server.permissions.PermissionSet;

/** Immutable handle issued by one registry. Keep the handle alongside the protected operation. */
public final class PermissionNode {
    private final Identifier id;
    private final Predicate<PermissionSet> fallback;

    PermissionNode(Identifier id, Predicate<PermissionSet> fallback) {
        this.id = id;
        this.fallback = fallback;
    }

    /** Minecraft identifier, including the owning mod namespace. */
    public Identifier id() {
        return id;
    }

    /** External permission key such as example.machine.configure. */
    public String key() {
        return id.getNamespace() + "." + id.getPath();
    }

    boolean fallback(PermissionSet permissions) {
        return fallback.test(permissions);
    }
}
