package net.saphyra.common.communication.servicediscovery;

import net.saphyra.common.core.api.utilities.ModNamespace;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class ServiceDirectoryTest {
    @Test void scopeContractAndIdentityArePreserved() {
        var scope = new ServiceDirectory();
        var id = new ModNamespace("sample").id("formatter");
        String first = new String("value");
        String equal = new String("value");
        scope.publish(id, CharSequence.class, first);
        assertSame(first, scope.find(id, CharSequence.class).orElseThrow());
        assertTrue(new ServiceDirectory().find(id, String.class).isEmpty());
        assertThrows(IllegalStateException.class, () -> scope.publish(id, String.class, equal));
        assertThrows(ClassCastException.class, () -> scope.find(id, Runnable.class));
        assertThrows(ClassCastException.class, () -> scope.find(id, String.class));
        assertFalse(scope.withdraw(id, equal));
        assertTrue(scope.withdraw(id, first));
        assertTrue(scope.find(id, String.class).isEmpty());
    }
}
