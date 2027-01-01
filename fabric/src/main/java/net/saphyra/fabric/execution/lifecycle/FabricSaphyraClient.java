package net.saphyra.fabric.execution.lifecycle;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.model.loading.v1.ModelLoadingPlugin;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents;
import net.fabricmc.fabric.api.resource.v1.ResourceLoader;
import net.minecraft.client.core.registries.ClientRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.PackType;
import net.minecraft.server.packs.resources.ResourceManagerReloadListener;
import net.saphyra.common.core.api.platform.PlatformServices;
import net.saphyra.common.visual.api.gui.client.MenuScreenBindings;
import net.saphyra.common.visual.api.rendering.RenderingPlatform;
import net.saphyra.common.visual.api.rendering.client.RenderBindings;
import net.saphyra.common.visual.api.rendering.client.Visoria;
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
        RenderBindings.registryReady(ClientRegistries.BLOCK_ENTITY_RENDERER);
        RenderBindings.registryReady(ClientRegistries.ENTITY_RENDERER);
        RenderBindings.registryReady(ClientRegistries.ITEM_MODEL_TYPE);
        ResourceLoader.get(PackType.CLIENT_RESOURCES).registerReloadListener(
                Identifier.fromNamespaceAndPath("saphyra", "visoria"),
                (ResourceManagerReloadListener) resources -> Visoria.reload());
        ClientLifecycleEvents.CLIENT_STOPPING.register(client -> Visoria.shutdown());
        PlatformServices.registerExtension(
                RenderingPlatform.class,
                new FabricRenderingPlatform());
        ModelLoadingPlugin.register(context -> {
            if (RenderBindings.hasBlockModels()) {
                context.modifyBlockModelAfterBake().register((model, info) ->
                        RenderBindings.applyBlockModel(info.state(), model));
            }
            if (RenderBindings.hasItemModels()) {
                context.modifyItemModelAfterBake().register((model, info) ->
                        RenderBindings.applyItemModel(info.itemId(), model));
            }
        });
        FabricOutlineEvents.register();
    }
}
