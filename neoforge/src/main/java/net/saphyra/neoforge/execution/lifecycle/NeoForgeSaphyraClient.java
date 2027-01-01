package net.saphyra.neoforge.execution.lifecycle;

import com.mojang.renderpearl.api.pipeline.RenderPassLayout;
import net.minecraft.client.core.registries.ClientRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.resources.ResourceManagerReloadListener;
import net.neoforged.neoforge.client.event.AddClientReloadListenersEvent;
import net.neoforged.neoforge.client.event.RegisterRenderPipelinesEvent;
import net.neoforged.neoforge.client.event.ModelEvent;
import net.neoforged.neoforge.client.event.lifecycle.ClientStoppingEvent;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.registries.RegisterEvent;
import net.saphyra.common.core.api.platform.PlatformServices;
import net.saphyra.common.visual.api.gui.client.MenuScreenBindings;
import net.saphyra.common.visual.api.rendering.RenderingPlatform;
import net.saphyra.common.visual.api.rendering.client.RenderBindings;
import net.saphyra.common.visual.api.rendering.client.Visoria;
import net.saphyra.neoforge.communication.api.networking.client.NeoForgeClientPackets;
import net.saphyra.neoforge.visual.api.rendering.NeoForgeOutlineEvents;
import net.saphyra.neoforge.visual.api.rendering.NeoForgeRenderingPlatform;

/** Installs client transport, menu-screen bindings and rendering services. */
@Mod(value = "saphyra", dist = Dist.CLIENT)
public final class NeoForgeSaphyraClient {

    public NeoForgeSaphyraClient(IEventBus modEventBus) {
        NeoForgeClientPackets.initialize();
        modEventBus.addListener((AddClientReloadListenersEvent event) -> event.addListener(
                Identifier.fromNamespaceAndPath("saphyra", "visoria"),
                (ResourceManagerReloadListener) resources -> Visoria.reload()));
        modEventBus.addListener((RegisterRenderPipelinesEvent event) -> RenderBindings.precompile(
                (pipeline, passes) -> event.registerStaticPipeline(pipeline, passes.toArray(RenderPassLayout.Subpass[]::new))));
        NeoForge.EVENT_BUS.addListener((ClientStoppingEvent event) -> Visoria.shutdown());
        modEventBus.addListener((RegisterEvent event) -> {
            RenderBindings.registryReady(event.getRegistryKey());
            if (event.getRegistryKey().equals(ClientRegistries.MENU_SCREEN)) {
                MenuScreenBindings.registryReady();
            }
        });
        PlatformServices.registerExtension(
                RenderingPlatform.class,
                new NeoForgeRenderingPlatform());
        modEventBus.addListener((ModelEvent.ModifyBakingResult event) -> {
            if (RenderBindings.hasBlockModels()) {
                event.getBakingResult().blockStateModels().replaceAll(RenderBindings::applyBlockModel);
            }
            if (RenderBindings.hasItemModels()) {
                event.getBakingResult().itemStackModels().replaceAll(RenderBindings::applyItemModel);
            }
        });
        NeoForgeOutlineEvents.register();
    }
}
