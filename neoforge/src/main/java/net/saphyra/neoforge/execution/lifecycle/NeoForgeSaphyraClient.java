package net.saphyra.neoforge.execution.lifecycle;

import net.minecraft.client.core.registries.ClientRegistries;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.registries.RegisterEvent;
import net.saphyra.common.core.api.platform.PlatformServices;
import net.saphyra.common.visual.api.gui.client.MenuScreenBindings;
import net.saphyra.common.visual.api.rendering.RenderingPlatform;
import net.saphyra.neoforge.communication.api.networking.client.NeoForgeClientPackets;
import net.saphyra.neoforge.visual.api.rendering.NeoForgeOutlineEvents;
import net.saphyra.neoforge.visual.api.rendering.NeoForgeRenderingPlatform;

/** Installs client transport, menu-screen bindings and rendering services. */
@Mod(value = "saphyra", dist = Dist.CLIENT)
public final class NeoForgeSaphyraClient {

    public NeoForgeSaphyraClient(IEventBus modEventBus) {
        NeoForgeClientPackets.initialize();
        modEventBus.addListener((RegisterEvent event) -> {
            if (event.getRegistryKey().equals(ClientRegistries.MENU_SCREEN)) {
                MenuScreenBindings.registryReady();
            }
        });
        PlatformServices.registerExtension(
                RenderingPlatform.class,
                new NeoForgeRenderingPlatform());
        NeoForgeOutlineEvents.register();
    }
}
