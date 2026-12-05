package net.saphyra.fabric.visual.api.rendering.lighting.client;

import net.saphyra.common.visual.api.rendering.lighting.client.LightingRuntime;
import net.saphyra.common.visual.api.rendering.lighting.LightingPlatform;
import net.saphyra.common.core.api.platform.PlatformServices;
import net.saphyra.fabric.visual.api.rendering.lighting.FabricLightingPlatform;

/** Installs the client lighting platform and its tick callback once. */
public final class FabricLighting {

    private FabricLighting() {}

    public static void initialize() {
        PlatformServices.registerExtension(LightingPlatform.class, new FabricLightingPlatform());
        net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents.END_CLIENT_TICK.register(client -> LightingRuntime.tick());
    }
}
