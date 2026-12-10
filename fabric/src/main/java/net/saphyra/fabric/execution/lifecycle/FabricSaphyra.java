package net.saphyra.fabric.execution.lifecycle;

import net.saphyra.common.communication.api.networking.PlayNetworking;
import net.saphyra.fabric.communication.api.networking.FabricPlayNetworking;

import net.fabricmc.loader.api.FabricLoader;
import net.saphyra.common.communication.api.integration.ModIntegration;
import net.fabricmc.api.ModInitializer;
import net.saphyra.common.core.api.platform.PlatformBootstrap;
import net.saphyra.common.core.api.platform.PlatformServices;
import net.saphyra.common.core.api.platform.PlatformServicesImpl;
import net.saphyra.common.core.api.registry.PlatformRegistryFactory;
import net.saphyra.fabric.core.api.registry.FabricPlatformRegistry;
import net.saphyra.fabric.core.api.platform.FabricPlatformServices;

@SuppressWarnings("unused")
/** Initializes Saphyra's shared services for the active loader. */
public final class FabricSaphyra implements ModInitializer, PlatformBootstrap {

    @Override
    public void onInitialize() {
        PlatformServices.get();
        FabricLifecycleBridge.register();
    }

    @Override
    public PlatformServicesImpl install() {
        PlatformServices.registerExtension(ModIntegration.class, mod -> FabricLoader.getInstance()
                .getModContainer(mod.value())
                .map(container -> container.getMetadata().getVersion().getFriendlyString()));
        PlatformServices.registerExtension(PlatformRegistryFactory.class, FabricPlatformRegistry::new);
        PlatformServices.registerExtension(PlayNetworking.class, new FabricPlayNetworking());
        return new FabricPlatformServices();
    }
}
