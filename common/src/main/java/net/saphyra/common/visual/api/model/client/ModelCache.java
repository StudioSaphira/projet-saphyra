package net.saphyra.common.visual.api.model.client;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;
import java.util.function.Supplier;
import net.minecraft.client.renderer.block.dispatch.BlockStateModel;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.saphyra.common.core.api.registry.PlatformRegistryObject;
import net.saphyra.common.visual.api.rendering.BlockModelProvider;
import net.saphyra.common.visual.api.rendering.client.Visoria;

/**
 * Render-thread cache of borrowed baked models for one resource generation.
 * Each state and optional visual variant form a distinct key. Eviction drops references only.
 */
public final class ModelCache implements AutoCloseable {
    private record Key(BlockState state, Identifier variant) {}

    private final Map<Key, BlockStateModel> entries = new LinkedHashMap<>(16, 0.75f, true);
    private final int capacity;
    private final Thread owner = Thread.currentThread();
    private boolean closed;

    ModelCache(int capacity) {
        if (capacity < 1) throw new IllegalArgumentException("Expected a positive model capacity");
        this.capacity = capacity;
    }

    /** Acquires the current generation's named cache. Use one stable size for each identifier. */
    public static ModelCache shared(Identifier id, int capacity) {
        ModelCache cache = Visoria.resources().acquire(id, ModelCache.class, () -> new ModelCache(capacity));
        if (cache.capacity != capacity) throw new IllegalArgumentException("Conflicting model capacity for " + id);
        return cache;
    }

    /** Resolves a registered block after its registry handle has been bound. */
    public BlockStateModel resolve(PlatformRegistryObject<? extends Block> block) {
        checkOpen();
        return resolve(block.get().defaultBlockState());
    }

    /** Resolves a complete immutable state using the active Minecraft model manager. */
    public BlockStateModel resolve(BlockState state) {
        return lookup(new Key(Objects.requireNonNull(state), null), () -> BlockModelProvider.getModel(state));
    }

    /** Caches a supplied variant. Include all visual inputs beyond the state in the variant ID. */
    public BlockStateModel resolve(BlockState state, Identifier variant, Supplier<BlockStateModel> resolver) {
        return lookup(new Key(Objects.requireNonNull(state), Objects.requireNonNull(variant)), resolver);
    }

    private BlockStateModel lookup(Key key, Supplier<BlockStateModel> resolver) {
        checkOpen();
        BlockStateModel cached = entries.get(key);
        if (cached != null) return cached;
        BlockStateModel result = Objects.requireNonNull(resolver.get(), "Model resolver returned null");
        checkOpen();
        entries.put(key, result);
        if (entries.size() > capacity) entries.remove(entries.keySet().iterator().next());
        return result;
    }

    /** Drops every variant of an old state, for example when external material data changes. */
    public void invalidate(BlockState state) {
        checkOpen();
        entries.keySet().removeIf(key -> key.state().equals(state));
    }

    /** Number of cached states and variants on the owning thread. */
    public int size() {
        checkThread();
        return entries.size();
    }

    /** Returns true after Visoria has retired the owning generation. */
    public boolean isClosed() {
        checkThread();
        return closed;
    }

    private void checkThread() {
        if (Thread.currentThread() != owner) throw new IllegalStateException("Expected model cache owner thread");
    }

    private void checkOpen() {
        checkThread();
        if (closed) throw new IllegalStateException("Reacquire the model cache after resource reload");
    }

    /** Called by Visoria on resource teardown. Consumers borrow shared caches. */
    @Override
    public void close() {
        checkThread();
        entries.clear();
        closed = true;
    }
}
