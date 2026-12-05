package net.saphyra.fabric.execution.lifecycle;

import net.fabricmc.api.ModInitializer;
import net.saphyra.common.core.api.platform.PlatformServices;
import net.saphyra.common.core.api.registry.PlatformRegistryFactory;
import net.saphyra.fabric.core.api.registry.FabricPlatformRegistry;
import net.saphyra.fabric.core.api.platform.FabricPlatformServices;

@SuppressWarnings("unused")
/** Initializes Saphyra's shared services for the active loader. */
public final class FabricSaphyra implements ModInitializer {

    @Override
    public void onInitialize() {
        PlatformServices.initialize(new FabricPlatformServices());
        PlatformServices.registerExtension(PlatformRegistryFactory.class, FabricPlatformRegistry::new);
    }
}
