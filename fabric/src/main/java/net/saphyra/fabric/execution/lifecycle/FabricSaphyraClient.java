package net.saphyra.fabric.execution.lifecycle;

import net.fabricmc.api.ClientModInitializer;

/** Client entry point installing the shared rendering backend. */
@SuppressWarnings("unused")
public final class FabricSaphyraClient implements ClientModInitializer {

    @Override
    public void onInitializeClient() {
        net.saphyra.common.core.api.platform.PlatformServices.registerExtension(
                net.saphyra.common.visual.api.rendering.RenderingPlatform.class,
                new net.saphyra.fabric.visual.api.rendering.FabricRenderingPlatform());
        net.saphyra.fabric.visual.api.rendering.FabricOutlineEvents.register();
        net.saphyra.fabric.visual.api.rendering.lighting.client.FabricLighting.initialize();
    }
}
