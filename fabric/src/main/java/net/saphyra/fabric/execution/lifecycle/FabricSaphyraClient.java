package net.saphyra.fabric.execution.lifecycle;

import net.fabricmc.api.ClientModInitializer;
import net.saphyra.common.core.api.platform.PlatformServices;
import net.saphyra.common.visual.api.gui.client.MenuScreenBindings;
import net.saphyra.common.visual.api.rendering.RenderingPlatform;
import net.saphyra.fabric.communication.api.networking.client.FabricClientPackets;
import net.saphyra.fabric.visual.api.rendering.FabricOutlineEvents;
import net.saphyra.fabric.visual.api.rendering.FabricRenderingPlatform;

/** Installs client transport, menu-screen bindings and rendering services. */
@SuppressWarnings("unused")
public final class FabricSaphyraClient implements ClientModInitializer {

    @Override
    public void onInitializeClient() {
        FabricClientPackets.initialize();
        MenuScreenBindings.registryReady();
        PlatformServices.registerExtension(
                RenderingPlatform.class,
                new FabricRenderingPlatform());
        FabricOutlineEvents.register();
    }
}
