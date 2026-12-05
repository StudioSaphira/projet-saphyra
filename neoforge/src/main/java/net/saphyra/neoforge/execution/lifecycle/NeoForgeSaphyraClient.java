package net.saphyra.neoforge.execution.lifecycle;

import net.neoforged.api.distmarker.Dist;
import net.neoforged.fml.common.Mod;

@Mod(value = "saphyra", dist = Dist.CLIENT)
/** Client entry point installing the shared rendering backend. */
public final class NeoForgeSaphyraClient {

    public NeoForgeSaphyraClient() {
        net.saphyra.common.core.api.platform.PlatformServices.registerExtension(
                net.saphyra.common.visual.api.rendering.RenderingPlatform.class,
                new net.saphyra.neoforge.visual.api.rendering.NeoForgeRenderingPlatform());
        net.saphyra.neoforge.visual.api.rendering.NeoForgeOutlineEvents.register();
        net.saphyra.neoforge.visual.api.rendering.lighting.client.NeoForgeLighting.initialize();
    }
}
