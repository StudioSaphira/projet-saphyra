# Visoria client bindings

Use `net.saphyra.common.visual.api.rendering.client.RenderBindings` to connect a mod's renderer factories, model codecs, baked model transformations and static pipeline definitions to Minecraft 26.4.1. Call registrations from the physical-client initializer. Keep this class and all types from `net.minecraft.client` out of a dedicated server's class-loading path.

## Register native factories

Pass the Registry API handles for the block entity type and entity type. Visoria reads only the identifier. The native registries resolve the factories when Minecraft builds its renderers.

```java
RenderBindings.blockEntity(ModBlockEntities.MACHINE, MachineRenderer::new);
RenderBindings.entity(ModEntities.CARRIER, CarrierRenderer::new);
RenderBindings.itemModel(Identifier.fromNamespaceAndPath("example", "gauge"), GaugeModel.Unbaked.CODEC);
```

The example assumes the consumer owns the handles, renderers and codec. The block entity factory receives a BlockEntityRendererProvider.Context and produces a renderer with a matching render-state type. The entity factory receives EntityRendererProvider.Context. The item model accepts a MapCodec of ItemModel.Unbaked. Its identifier is the model type in an item definition JSON, independent of the item registry ID.

The loader invokes `registryReady` for the relevant writable Minecraft registries. Fabric opens them during client initialization. NeoForge listens for each RegisterEvent. An early consumer is queued until the correct registry is writable. Later initializers register directly. Bind once per identifier before registry freeze. Duplicate bindings throw. On reload, Minecraft owns the recreation of native renderer instances.

## Adapt baked models

Use `blockModel` to apply a function to each baked state of one block and `bakedItem` to transform a baked item definition. These hooks are separate from item codec registration.

```java
RenderBindings.blockModel(ModBlocks.MACHINE.getId(), (state, original) -> {
    if (!state.getValue(MachineBlock.POWERED)) return original;
    return new PoweredModel(original);
});
RenderBindings.bakedItem(ModItems.GAUGE.getId(), original -> new GaugeOverlay(original));
```

Implement the example wrappers with Minecraft's BlockStateModel and ItemModel contracts. Return the original for an unsupported case. Each key allows one modifier, so compose multiple transformations in that callback. Return a non-null result. Exceptions fail model loading.

Fabric runs these transformations through ModelLoadingPlugin's after-bake events. NeoForge uses ModelEvent.ModifyBakingResult. The loader callbacks use `hasBlockModels`, `hasItemModels`, `applyBlockModel` and `applyItemModel` internally. Bake counts and callback order can vary between loaders. The functions must be safe to run on model workers. Avoid world access, GPU operations, render-thread caches and references to a previous bake. Register the functions once. Each model reload applies them to the new models.

## Use native pipelines

Create a Blaze3D RenderPipeline with a unique location in your namespace. Use shader resources, vertex formats and render-pass layouts compatible with the intended pass. The following example accepts a pipeline and a compatible subpass from the consumer's rendering setup.

```java
static void install(RenderPipeline pipeline, RenderPassLayout.Subpass pass) {
    RenderBindings.pipeline(pipeline, pass);
}

static RenderPipeline choose(Identifier location, RenderPipeline fallback) {
    return RenderBindings.pipeline(location).orElse(fallback);
}
```

`pipeline(definition)` also accepts zero subpasses. It returns the supplied definition. The registry rejects duplicate locations. Lookup by identifier returns Optional.empty() for an unregistered location. Register only static, process-lifetime definitions. This registry neither draws a frame nor owns GPU allocations. During client initialization, optional subpasses allow NeoForge's RegisterRenderPipelinesEvent to precompile via `precompile`. Fabric relies on normal on-demand compilation. A successful lookup establishes that the definition exists. Check device capabilities separately before using a feature.

## Reload and shutdown

Fabric's ResourceLoader and NeoForge's AddClientReloadListenersEvent call `Visoria.reload()` during the client resource apply phase. Both client stopping events call `Visoria.shutdown()`. Use `Visoria.resources()` for owned GPU allocations and reload-sensitive caches. Reacquire those objects after reload. Keep native registry handles and callback definitions independent of the discarded generation.
