package net.saphyra.common.visual.api.rendering.client;

import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.renderpearl.api.pipeline.RenderPassLayout;
import com.mojang.serialization.MapCodec;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.BiConsumer;
import java.util.function.BiFunction;
import java.util.function.UnaryOperator;
import net.minecraft.client.renderer.block.dispatch.BlockStateModel;
import net.minecraft.client.core.registries.BuiltInClientRegistries;
import net.minecraft.client.core.registries.ClientRegistries;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.item.ItemModel;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.saphyra.common.core.api.registry.PlatformRegistryObject;

/** Physical-client registration of native renderer factories, item codecs and static pipelines. */
public final class RenderBindings {
    private static final Bindings<BlockEntityRendererProvider<?, ?>> BLOCK_ENTITIES = new Bindings<>();
    private static final Bindings<EntityRendererProvider<?>> ENTITIES = new Bindings<>();
    private static final Bindings<MapCodec<? extends ItemModel.Unbaked>> ITEMS = new Bindings<>();
    private static final Map<Identifier, RenderPipeline> PIPELINES = new LinkedHashMap<>();
    private static final Map<RenderPipeline, List<RenderPassLayout.Subpass>> PRECOMPILE = new LinkedHashMap<>();

    private static final Map<Identifier, BiFunction<BlockState, BlockStateModel, BlockStateModel>> BLOCK_MODELS =
            new ConcurrentHashMap<>();
    private static final Map<Identifier, UnaryOperator<ItemModel>> ITEM_MODELS = new ConcurrentHashMap<>();

    private RenderBindings() {}

    /** Registers a thread-safe post-bake transformation for the states of one block during client setup. */
    public static void blockModel(Identifier block, BiFunction<BlockState, BlockStateModel, BlockStateModel> modifier) {
        if (BLOCK_MODELS.putIfAbsent(block, modifier) != null) {
            throw new IllegalStateException("Duplicate block model modifier: " + block);
        }
    }

    /** Registers a thread-safe post-bake transformation for an item definition during client setup. */
    public static void bakedItem(Identifier item, UnaryOperator<ItemModel> modifier) {
        if (ITEM_MODELS.putIfAbsent(item, modifier) != null) {
            throw new IllegalStateException("Duplicate item model modifier: " + item);
        }
    }

    /** Loader hook to skip model processing when there are no registered block modifiers. */
    public static boolean hasBlockModels() { return !BLOCK_MODELS.isEmpty(); }

    /** Loader hook to skip model processing when there are no registered item modifiers. */
    public static boolean hasItemModels() { return !ITEM_MODELS.isEmpty(); }

    /** Loader hook called on the model baking worker. */
    public static BlockStateModel applyBlockModel(BlockState state, BlockStateModel original) {
        var modifier = BLOCK_MODELS.get(BuiltInRegistries.BLOCK.getKey(state.getBlock()));
        return modifier == null ? original : Objects.requireNonNull(modifier.apply(state, original));
    }

    /** Loader hook called on the model baking worker. */
    public static ItemModel applyItemModel(Identifier item, ItemModel original) {
        var modifier = ITEM_MODELS.get(item);
        return modifier == null ? original : Objects.requireNonNull(modifier.apply(original));
    }

    /** Registers by type identifier during client setup. The handle can still be unbound. */
    public static <T extends BlockEntity, S extends BlockEntityRenderState> void blockEntity(
            PlatformRegistryObject<? extends BlockEntityType<T>> type, BlockEntityRendererProvider<T, S> provider) {
        BLOCK_ENTITIES.add(type.getId(), provider);
    }

    /** Binds a native entity renderer factory before the client registries freeze. */
    public static <T extends Entity> void entity(
            PlatformRegistryObject<? extends EntityType<T>> type, EntityRendererProvider<T> provider) {
        ENTITIES.add(type.getId(), provider);
    }

    /** Registers the codec selected by the type field in a client item model definition. */
    public static void itemModel(Identifier id, MapCodec<? extends ItemModel.Unbaked> codec) {
        ITEMS.add(id, codec);
    }

    /**
     * Retains a native pipeline definition by location. During initialization, optional subpasses
     * request eager compilation on supporting loaders. The game owns the compiled GPU objects.
     */
    public static synchronized RenderPipeline pipeline(RenderPipeline pipeline, RenderPassLayout.Subpass... passes) {
        var subpasses = List.of(passes);
        Identifier id = pipeline.getLocation();
        if (PIPELINES.putIfAbsent(id, pipeline) != null) {
            throw new IllegalStateException("Duplicate render pipeline: " + id);
        }
        if (!subpasses.isEmpty()) PRECOMPILE.put(pipeline, subpasses);
        return pipeline;
    }

    /** Looks up a registered definition. Missing optional pipelines allow a consumer fallback. */
    public static synchronized Optional<RenderPipeline> pipeline(Identifier id) {
        return Optional.ofNullable(PIPELINES.get(Objects.requireNonNull(id)));
    }

    /** Loader hook for native pipeline precompilation. */
    public static synchronized void precompile(BiConsumer<RenderPipeline, List<RenderPassLayout.Subpass>> registrar) {
        PRECOMPILE.forEach(registrar);
    }

    /** Loader hook invoked as each built-in client registry becomes writable. */
    public static void registryReady(ResourceKey<? extends Registry<?>> key) {
        if (key.equals(ClientRegistries.BLOCK_ENTITY_RENDERER)) {
            BLOCK_ENTITIES.open(BuiltInClientRegistries.BLOCK_ENTITY_RENDERER);
        } else if (key.equals(ClientRegistries.ENTITY_RENDERER)) {
            ENTITIES.open(BuiltInClientRegistries.ENTITY_RENDERER);
        } else if (key.equals(ClientRegistries.ITEM_MODEL_TYPE)) {
            ITEMS.open(BuiltInClientRegistries.ITEM_MODEL_TYPE);
        }
    }

    private static final class Bindings<T> {
        private final Map<Identifier, T> pending = new LinkedHashMap<>();
        private Registry<T> registry;

        synchronized void add(Identifier id, T value) {
            Objects.requireNonNull(id);
            Objects.requireNonNull(value);
            if (registry != null) {
                if (registry.containsKey(id)) throw new IllegalStateException("Duplicate client binding: " + id);
                Registry.register(registry, id, value);
            } else if (pending.putIfAbsent(id, value) != null) {
                throw new IllegalStateException("Duplicate client binding: " + id);
            }
        }

        synchronized void open(Registry<T> target) {
            if (registry != null) return;
            registry = target;
            pending.forEach(this::add);
            pending.clear();
        }
    }
}
