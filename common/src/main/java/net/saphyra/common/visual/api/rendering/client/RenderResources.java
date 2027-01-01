package net.saphyra.common.visual.api.rendering.client;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.renderpearl.api.buffers.GpuBuffer;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.Objects;
import java.util.Set;
import java.util.function.Supplier;
import net.minecraft.resources.Identifier;
import net.saphyra.common.diagnostics.api.debug.DiagnosticResult;
import net.saphyra.common.diagnostics.api.logging.SaphyraLog;

/** Render-thread ownership of reload-sensitive client resources. Access through Visoria.resources(). */
public final class RenderResources {
    private final Runnable checkThread;
    private final LinkedHashMap<Identifier, AutoCloseable> entries = new LinkedHashMap<>();
    private final Set<Identifier> constructing = new HashSet<>();
    private long generation;
    private int failures;
    private boolean releasing;
    private boolean stopped;

    RenderResources(Runnable checkThread) {
        this.checkThread = checkThread;
    }

    /** Increases whenever the client discards a resource generation. */
    public long generation() {
        checkThread.run();
        return generation;
    }

    /** Creates once per ID and generation. Supply a fresh exclusively owned object on cache miss. */
    public <T extends AutoCloseable> T acquire(Identifier id, Class<T> type, Supplier<T> factory) {
        checkThread.run();
        requireActive();
        Objects.requireNonNull(type);
        Objects.requireNonNull(factory);
        if (id.getNamespace().equals("minecraft") || id.getNamespace().isEmpty() || id.getPath().isEmpty()) {
            throw new IllegalArgumentException("Expected a mod-qualified resource identifier");
        }
        var previous = entries.get(id);
        if (previous != null) return type.cast(previous);
        if (!constructing.add(id)) throw new IllegalStateException("Recursive resource request: " + id);
        try {
            T value = type.cast(Objects.requireNonNull(factory.get(), "Resource factory returned null"));
            entries.put(id, value);
            return value;
        } finally {
            constructing.remove(id);
        }
    }

    /** Borrows a reusable native buffer. Release the old ID before changing its size or flags. */
    public GpuBuffer buffer(Identifier id, int usage, long size) {
        if (size <= 0) throw new IllegalArgumentException("Expected a positive buffer size");
        GpuBuffer buffer = acquire(id, GpuBuffer.class,
                () -> RenderSystem.getDevice().createBuffer(id::toString, usage, size));
        if (buffer.isClosed() || buffer.size() != size || buffer.usage() != usage) {
            throw new IllegalStateException("Incompatible or externally closed buffer: " + id);
        }
        return buffer;
    }

    /** Removes and closes a resource early. Returns false if it has already been released. */
    public boolean release(Identifier id) {
        checkThread.run();
        requireActive();
        var value = entries.remove(id);
        if (value == null) return false;
        dispose(id, value);
        return true;
    }

    private void requireActive() {
        if (stopped || releasing) throw new IllegalStateException("Render resource owner is unavailable");
    }

    void reset(boolean shutdown) {
        checkThread.run();
        if (stopped) return;
        if (releasing || !constructing.isEmpty()) throw new IllegalStateException("Reentrant resource reset");
        releasing = true;
        stopped = shutdown;
        generation++;
        try {
            while (!entries.isEmpty()) {
                var entry = entries.pollLastEntry();
                dispose(entry.getKey(), entry.getValue());
            }
        } finally {
            releasing = false;
        }
    }

    private void dispose(Identifier id, AutoCloseable value) {
        try {
            value.close();
        } catch (Exception failure) {
            failures++;
            SaphyraLog.forComponent(id).error("Failed to release render resource {}", id, failure);
        }
    }

    /** Render-thread snapshot suitable for Diagnostics.inspect. */
    public DiagnosticResult diagnostics() {
        checkThread.run();
        return new DiagnosticResult(failures == 0 ? DiagnosticResult.Severity.OK : DiagnosticResult.Severity.ERROR,
                "Generation: " + generation + ", owned resources: " + entries.size() + ", close errors: " + failures);
    }
}
