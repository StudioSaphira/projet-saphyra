package net.saphyra.common.communication.api.permissions;

import net.minecraft.commands.CommandSourceStack;
import net.minecraft.resources.Identifier;

/**
 * Optional synchronous server-side policy. Publish under KEY through ServiceDirectory.shared().
 * Inspect the effective command context, including its world, position and possibly absent entity.
 * Never retain the source or perform blocking lookups in this callback.
 */
@FunctionalInterface
public interface PermissionProvider {
    Identifier KEY = Identifier.fromNamespaceAndPath("saphyra", "permission_provider");

    /** UNDEFINED delegates to the node's registered fallback. */
    enum Decision { ALLOW, DENY, UNDEFINED }

    /** Returns an explicit decision for a trusted server-created context. */
    Decision check(CommandSourceStack source, PermissionNode node);
}
