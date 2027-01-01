# Visoria rendering

Visoria connects native Minecraft 26.4.1 rendering to the Studio framework. Classes in `net.saphyra.common.visual.api.rendering.client` belong to physical clients, including integrated clients. Reference them only from client entrypoints and client classes. Keep server state, packets and common entrypoint signatures free of client types.

## Architecture and initialization

Saphyra's loader entrypoints install the existing RenderingPlatform service and the reload and stopping hooks. Use [RenderBindings](render-bindings.md) during consumer client initialization. Use [ModelAssembly and ModelCache](models.md) for reusable baked geometry. The original `SaphyraRendering.renderFace` and `bakeModel` calls still delegate through PlatformServices, and OutlineProviders still accepts consumer-defined outlines.

Minecraft owns the rendering loop, the collector and the device. Visoria uses Blaze3D and RenderPearl through the installed game. The logical server continues to own gameplay. During extraction, copy the visual values required by the next frame into the native render state. During submission, read that snapshot without looking up live world or block entity data.

## Submit a block entity or entity

The following example belongs to a native block entity renderer. Its consumer-defined state extends BlockEntityRenderState with a fractional clock and prepared geometry. The renderer supplies the layer and tint functions for the material of each part.

```java
@Override
public void submit(MachineState state, PoseStack poses,
                   SubmitNodeCollector nodes, CameraRenderState camera) {
    var context = RenderContext.block(state, poses, nodes, camera, state.visualTicks);
    if (state.prepared != null) {
        state.prepared.submit(context, state.offsets, this::layer, this::tints, 0);
    }
}
```

Call the native base extraction method so that the block position and packed light are available. For entities, `RenderContext.entity(state, poses, nodes, camera, overlay)` takes interpolated coordinates, age and light from the entity render state. The public constructor also accepts an explicit packed overlay, absolute position and fractional tick time. Use `context.scoped(action)` for temporary translations, rotations and scales. The current pose is local to the renderer. Adding the world position again would move the model twice.

`context.effect(order, layer, geometry)` schedules an ordered CustomGeometryRenderer with Minecraft's collector. The callback receives the captured pose and a vertex consumer. Capture only immutable drawing inputs and respect the layer's vertex format. Do not retain the borrowed camera, collector, pose stack or context after the submission callback. Never upload buffers on a bake worker.

## Resources and fallback

Use `Visoria.resources()` on the render thread. A successful allocation remains available under its consumer-qualified identifier until release, reload or shutdown.

```java
var id = Identifier.fromNamespaceAndPath("example", "machine/edges");
var resources = Visoria.resources();
GpuBuffer edges = resources.buffer(id, GpuBuffer.USAGE_VERTEX, 4096L);
long generation = resources.generation();
```

`GpuBuffer` is `com.mojang.renderpearl.api.buffers.GpuBuffer`. Use the same flags and size for each ID. Before resizing, call `resources.release(id)` once outstanding submissions have finished using the old object. `acquire(id, type, factory)` also supports other AutoCloseable resources. The factory runs only on a cache miss. Give it exclusive ownership of each allocation. Keep IDs stable and finite. For variable keys, use a bounded cache and release evicted resources. Never hand a borrowed vanilla texture or pipeline to this owner.

Reload application closes resources in reverse acquisition order. Allocate dependencies before their dependents. A close exception is logged and counted while other entries continue closing. Failed construction can be retried. Reacquire on the next frame after the generation changes. Rebuild any objects retaining references to old sprites or model parts. Shutdown permanently closes the owner. `Visoria.reload()` and `Visoria.shutdown()` are loader callbacks.

`Visoria.device()` returns optional native DeviceInfo. Select a fallback when a device is absent or a feature is unavailable. For example, choose between two already registered definitions on the render thread.

```java
RenderPipeline selected = Visoria.select(
        info -> info.features().wireframeFillMode(), wireframe, solid);
```

Feature selection does not compile shaders. A feature bit alone cannot guarantee a valid pipeline, subpass or shader combination. Use `Visoria.resources().diagnostics()` with Diagnostics.inspect on the render thread to report the generation, active allocations and disposal errors.

## GUI integration

`GuiSurfaces.bevel(graphics, x, y, width, height, edge, topLeft, bottomRight, center)` extracts three nested rectangles in logical pixels and packed ARGB. Use it during GUI extraction. PanelMenuScreen uses this primitive for slot backgrounds. Vanilla continues to handle items, focus, tooltips and accessibility.
