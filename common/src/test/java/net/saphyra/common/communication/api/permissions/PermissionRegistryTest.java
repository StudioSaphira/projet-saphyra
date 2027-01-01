package net.saphyra.common.communication.api.permissions;

import net.minecraft.server.permissions.PermissionSet;
import net.minecraft.server.permissions.Permissions;
import net.saphyra.common.core.api.utilities.ModNamespace;
import org.junit.jupiter.api.Test;

import static net.saphyra.common.communication.api.permissions.PermissionProvider.Decision.*;
import static org.junit.jupiter.api.Assertions.*;

class PermissionRegistryTest {
    private final ModNamespace owner = new ModNamespace("sample");
    private final PermissionRegistry registry = new PermissionRegistry(owner);

    @Test
    void rejectsAmbiguousKeysAndPreservesFirstRegistration() {
        var node = registry.register("machine.configure", false);
        assertEquals("sample.machine.configure", node.key());
        assertEquals(owner.id("machine.configure"), node.id());
        assertThrows(IllegalStateException.class, () -> registry.register("machine.configure", true));
        assertNotNull(registry.requires(node));
        for (String path : new String[]{"", ".bad", "bad.", "a..b", "a/b", "other:id", "*", "Mixed"}) {
            assertThrows(IllegalArgumentException.class, () -> registry.register(path, true));
        }
        assertThrows(IllegalArgumentException.class, () -> new PermissionRegistry(new ModNamespace("mod.other")));
    }

    @Test
    void foreignNodesCannotReplaceAnExistingRule() {
        registry.register("admin", false);
        var other = new PermissionRegistry(owner).register("admin", true);
        assertThrows(IllegalArgumentException.class, () -> registry.requires(other));
        assertThrows(IllegalArgumentException.class, () -> registry.guard(other, (player, input) -> true));
    }

    @Test
    void providerDecisionTakesPrecedenceOverDefaults() {
        var denied = registry.register("restricted", false);
        var allowed = registry.register("public", true);
        assertFalse(PermissionRegistry.resolve(denied, PermissionSet.ALL_PERMISSIONS, UNDEFINED));
        assertTrue(PermissionRegistry.resolve(allowed, PermissionSet.NO_PERMISSIONS, UNDEFINED));
        assertTrue(PermissionRegistry.resolve(denied, PermissionSet.NO_PERMISSIONS, ALLOW));
        assertFalse(PermissionRegistry.resolve(allowed, PermissionSet.ALL_PERMISSIONS, DENY));
    }

    @Test
    void nativeFallbackUsesEffectivePermissions() {
        var admin = registry.register("command.reload", Permissions.COMMANDS_ADMIN);
        assertTrue(PermissionRegistry.resolve(admin, PermissionSet.ALL_PERMISSIONS, UNDEFINED));
        assertFalse(PermissionRegistry.resolve(admin, PermissionSet.NO_PERMISSIONS, UNDEFINED));
        assertFalse(PermissionRegistry.resolve(admin, p -> p == Permissions.COMMANDS_MODERATOR, UNDEFINED));
        assertTrue(PermissionRegistry.resolve(admin, p -> p == Permissions.COMMANDS_ADMIN, UNDEFINED));
    }
}
