package net.saphyra.common.core.api.utilities;

import net.saphyra.common.diagnostics.api.logging.SaphyraLog;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class ModNamespaceTest {
    @Test void preservesOwnershipAndLogCategory() {
        var owner = new ModNamespace("example");
        assertEquals("example:settings/ui", owner.id("settings/ui").toString());
        assertEquals("example", SaphyraLog.forMod(owner).getName());
        assertEquals("example:transport", SaphyraLog.forComponent(owner.id("transport")).getName());
    }

    @Test void rejectsImplicitNamespacesAndInvalidPaths() {
        assertThrows(IllegalArgumentException.class, () -> new ModNamespace(""));
        assertThrows(IllegalArgumentException.class, () -> new ModNamespace("MixedCase"));
        var owner = new ModNamespace("example");
        assertThrows(IllegalArgumentException.class, () -> owner.id(""));
        assertThrows(RuntimeException.class, () -> owner.id("other:path"));
    }
}
