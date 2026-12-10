package net.saphyra.neoforge.execution.lifecycle;

import net.saphyra.common.communication.api.networking.PlayNetworking;
import net.saphyra.neoforge.communication.api.networking.NeoForgePlayNetworking;

import net.neoforged.bus.api.IEventBus;
import net.saphyra.common.communication.api.integration.ModIntegration;
import net.neoforged.fml.ModList;
import net.neoforged.fml.common.Mod;
import net.saphyra.common.core.api.platform.PlatformServices;
import net.saphyra.common.core.api.registry.PlatformRegistryFactory;
import net.saphyra.neoforge.core.api.registry.NeoForgePlatformRegistry;
import net.saphyra.neoforge.core.api.platform.NeoForgePlatformServices;

@Mod("saphyra")
/** Initializes Saphyra's shared services for the active loader. */
public final class NeoForgeSaphyra {

    public NeoForgeSaphyra(IEventBus modEventBus) {
        PlatformServices.initialize(new NeoForgePlatformServices());
        PlatformServices.registerExtension(PlayNetworking.class, new NeoForgePlayNetworking(modEventBus));
        NeoForgeLifecycleBridge.register();
        PlatformServices.registerExtension(ModIntegration.class, mod -> ModList.get()
                .getModContainerById(mod.value())
                .map(container -> container.getModInfo().getVersion().toString()));
        PlatformServices.registerExtension(PlatformRegistryFactory.class, modId -> {
            var owner = ModList.get().getModContainerById(modId)
                    .orElseThrow(() -> new IllegalArgumentException("Unknown registry owner: " + modId));
            return new NeoForgePlatformRegistry(modId, owner.getEventBus());
        });
    }
}
