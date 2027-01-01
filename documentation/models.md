# Model API

Use `net.saphyra.common.visual.api.model.client` for client-side block models on Minecraft 26.4.1. The API resolves existing baked models, selects variants, composes independently named pieces and submits extracted geometry through Visoria. It depends on Minecraft's model manager, PoseStack, SubmitNodeCollector, Saphyra's Registry API and rendering utilities. Keep these types in physical-client classes. Only the consumer decides which state, shape, permissions or simulation values apply.

## Resolve models on the render thread

Acquire the shared cache after the client has loaded its model resources. The cache uses a mod-qualified Visoria resource name. Choose a stable capacity for that name. Minecraft owns the returned baked models.

```java
var owner = new ModNamespace("example");
var cache = ModelCache.shared(owner.id("machine_models"), 64);
var frame = cache.resolve(Blocks.IRON_BLOCK.defaultBlockState());
var rotor = cache.resolve(ModBlocks.ROTOR);
```

`ModBlocks.ROTOR` is a bound `PlatformRegistryObject` holding a block. This overload selects the default state. Pass a specific BlockState for properties such as orientation, shape or power. Native resolution uses BlockModelProvider. A changed state selects a different key automatically. `size()` counts resident entries, with the least recently used entry evicted at capacity.

For additional variants, call `cache.resolve(state, variantId, supplier)`. The supplied resolver runs only on misses and must return a non-null baked model. Include every additional visual input in the variant key, such as a stable material identifier. Use `cache.invalidate(oldState)` to evict all its variants after a mutable input changes. Do not key continuous animation time into this cache.

```java
BlockStateModel rotor = cache.resolve(state, owner.id("rotor/steel"),
        () -> steelModels.getOrDefault(state, BlockModelProvider.getModel(state)));
```

The example assumes a consumer-owned map of current-generation baked models. At model-loading time, use `ModelDefinitionLoader.load` to parse mod-selected JSON on the loader's preparation executor. During native baking, pass a ModelBaker, model ID, ModelState and material-to-sprite resolver to `SaphyraRendering.bakeModel`. For example, `material -> sprites.apply(replacements.getOrDefault(material, material))` applies a map of material substitutions with the loader's sprite lookup. Publish finished models during reload application. Keep bakers, sprite lookups and live Minecraft objects out of asynchronous JSON parsing.

## Compose and extract

```java
var frameId = owner.id("frame");
var rotorId = owner.id("rotor");
var machine = ModelAssembly.of(
        new ModelAssembly.Part(frameId, frame, ModelTransform.IDENTITY),
        new ModelAssembly.Part(rotorId, rotor, ModelTransform.translation(0.5f, 0.5f, 0.5f)));
ModelAssembly.Prepared snapshot = machine.prepare(seed);
```

The part list is immutable and duplicate IDs are rejected. `prepare(seed)` requires the render thread and uses ModelParts.collect with a stable per-part random source for native weighted variants. Choose a deterministic seed such as the block position. Extract again after a model, variant or seed changes. Empty geometry contributes no nodes. Special renderers that use a native path outside BlockStateModel need their own renderer.

`ModelTransform` accepts translation in blocks, X/Y/Z rotations in degrees and three nonzero scales. The resulting pose is the parent multiplied by translation, X rotation, Y rotation, Z rotation and scale, in that matrix order. Author movable geometry around its local pivot. `apply(poses)` affects the current stack frame. `machine.visit(poses, visitor)` pushes and restores a frame for each named part, including after exceptions. Use this visitor for custom drawing or a nested assembly. Keep callback stack operations balanced.

## Submit prepared geometry

In a renderer with a borrowed Visoria RenderContext, submit the prepared state using the active native block sheets. Here the sample uses untinted, opaque parts. Provide tint values for indexed materials and select a translucent sheet for translucent parts.

```java
var spin = new ModelTransform(0, 0, 0, 0, angleDegrees, 0, 1, 1, 1);
boolean submitted = snapshot.submit(context, Map.of(rotorId, spin),
        id -> Sheets.cutoutBlockItemSheet(),
        id -> BlockModelRenderState.EMPTY_TINTS, 0);
```

Submission applies the base transform followed by any local offset, preserving the caller's pose. Each part supplies its own layer and tint array. Pass the outline color requested by the native renderer, using zero to disable the outline. Light and overlay come from RenderContext. The consumer owns the time source and the visible state. Keep world queries and gameplay mutations out of the submission callback.

## Reload and release

Visoria closes the cache on reload and shutdown. A retained cache then reports `isClosed()` and rejects lookups. Reacquire with `ModelCache.shared` and resolve all native models again. `snapshot.isCurrent(Visoria.resources().generation())` detects expired geometry. `submit` skips expired geometry and returns false. Rebuild during extraction from fresh models before resubmitting. Never prepare a retained assembly from a previous generation. Consumers may release an entire named cache through `Visoria.resources().release(id)`. Leave direct calls to `close()` to Visoria.
