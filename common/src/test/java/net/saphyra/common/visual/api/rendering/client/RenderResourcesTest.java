package net.saphyra.common.visual.api.rendering.client;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import net.minecraft.resources.Identifier;
import net.saphyra.common.diagnostics.api.debug.DiagnosticResult;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class RenderResourcesTest {
    private static final Identifier BASE = Identifier.parse("sample:base");
    private static final Identifier DETAIL = Identifier.parse("sample:detail");
    private final Thread owner = Thread.currentThread();
    private final RenderResources resources = new RenderResources(() -> {
        if (Thread.currentThread() != owner) throw new IllegalStateException("Wrong thread");
    });

    @Test
    void reloadReleasesDependentsFirstAndRecreatesLazily() {
        var order = new ArrayList<String>();
        var resource = resources.acquire(DETAIL, AutoCloseable.class, () -> {
            resources.acquire(BASE, AutoCloseable.class, () -> () -> order.add("base"));
            return () -> order.add("detail");
        });
        assertSame(resource, resources.acquire(DETAIL, AutoCloseable.class, () -> fail("Already cached")));
        resources.reset(false);
        assertEquals(1, resources.generation());
        assertEquals(List.of("detail", "base"), order);
        assertNotSame(resource, resources.acquire(DETAIL, AutoCloseable.class, () -> () -> order.add("new")));
        resources.reset(true);
        resources.reset(true);
        assertEquals(List.of("detail", "base", "new"), order);
        assertThrows(IllegalStateException.class, () -> resources.acquire(BASE, AutoCloseable.class, () -> () -> {}));
    }

    @Test
    void failedOrRecursiveAllocationCanBeRetried() {
        assertThrows(IllegalArgumentException.class, () ->
                resources.acquire(BASE, AutoCloseable.class, () -> { throw new IllegalArgumentException(); }));
        assertThrows(IllegalStateException.class, () -> resources.acquire(BASE, AutoCloseable.class,
                () -> resources.acquire(BASE, AutoCloseable.class, () -> () -> {})));
        resources.acquire(BASE, AutoCloseable.class, () -> () -> {});
        assertThrows(ClassCastException.class, () -> resources.acquire(BASE, java.io.Closeable.class, () -> () -> {}));
        assertTrue(resources.release(BASE));
        assertFalse(resources.release(BASE));
    }

    @Test
    void closeFailureDoesNotStrandOtherResources() {
        var closed = new ArrayList<String>();
        resources.acquire(BASE, AutoCloseable.class, () -> () -> closed.add("base"));
        resources.acquire(DETAIL, AutoCloseable.class, () -> () -> { throw new IllegalStateException("Test"); });
        resources.reset(false);
        assertEquals(List.of("base"), closed);
        assertEquals(DiagnosticResult.Severity.ERROR, resources.diagnostics().severity());
    }

    @Test
    void rejectsOffThreadAccessAndInvalidIdentifiers() {
        CompletableFuture.runAsync(() -> {
            assertThrows(IllegalStateException.class, resources::generation);
            assertThrows(IllegalStateException.class, () -> resources.reset(false));
            assertThrows(IllegalStateException.class, () -> resources.release(BASE));
        }).join();
        assertThrows(IllegalArgumentException.class, () -> resources.acquire(
                Identifier.parse("minecraft:bad"), AutoCloseable.class, () -> () -> {}));
        assertEquals(0, resources.generation());
    }
}
