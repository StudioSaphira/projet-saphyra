package net.saphyra.common.communication.api.integration;

import java.util.Optional;
import net.saphyra.common.core.api.platform.PlatformServices;
import net.saphyra.common.core.api.utilities.ModNamespace;

/** Read-only queries against the active loader's installed mods, on either physical side. */
@FunctionalInterface
public interface ModIntegration {

    /** Returns the loader adapter during mod initialization or later. */
    static ModIntegration current() {
        return PlatformServices.extension(ModIntegration.class);
    }

    /** Returns the provider's declared version verbatim, or empty when the mod is absent. */
    Optional<String> version(ModNamespace mod);

    /** Tests presence without resolving any classes from the optional mod. */
    default boolean isLoaded(ModNamespace mod) {
        return version(mod).isPresent();
    }
}
