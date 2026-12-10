package net.saphyra.common.execution.lifecycle;

import static org.junit.jupiter.api.Assertions.*;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.resources.Identifier;
import org.junit.jupiter.api.Test;

class LifecycleScopeTest {
    private static final Identifier OWNER = Identifier.fromNamespaceAndPath("example", "mission_service");

    @Test
    void closesOnceInReverseOrderAndRejectsLateAcquisitions() {
        var order = new ArrayList<Integer>();
        var scope = LifecycleScope.open(OWNER, current -> {
            current.own(() -> order.add(1));
            current.own(() -> {
                order.add(2);
                current.close();
            });
        });
        scope.close();
        scope.close();
        assertEquals(List.of(2, 1), order);
        assertThrows(IllegalStateException.class, () -> scope.own(() -> order.add(3)));
    }

    @Test
    void failedStartPreservesInitializationExceptionAndAllCleanupFailures() {
        var startup = new IllegalStateException("startup");
        var firstAcquired = new IOException("first acquisition");
        var lastAcquired = new AssertionError("last acquisition");
        var thrown = assertThrows(IllegalStateException.class, () -> LifecycleScope.open(OWNER, scope -> {
            scope.own(() -> { throw firstAcquired; });
            scope.own(() -> { throw lastAcquired; });
            throw startup;
        }));
        assertSame(startup, thrown);
        assertArrayEquals(new Throwable[]{lastAcquired, firstAcquired}, thrown.getSuppressed());
    }

    @Test
    void checkedCloseFailureRetainsLaterExceptionsAndSubsequentCloseIsSafe() {
        var older = new IllegalStateException("older");
        var newer = new IOException("newer");
        var scope = LifecycleScope.open(OWNER, current -> {
            current.own(() -> { throw older; });
            current.own(() -> { throw newer; });
        });
        var thrown = assertThrows(IllegalStateException.class, scope::close);
        assertSame(newer, thrown.getCause());
        assertArrayEquals(new Throwable[]{older}, newer.getSuppressed());
        assertDoesNotThrow(scope::close);
    }
}
