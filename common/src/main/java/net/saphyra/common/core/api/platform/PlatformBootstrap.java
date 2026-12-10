package net.saphyra.common.core.api.platform;

/** Loader-provided entry point for installing core services before ordinary mod initialization. */
public interface PlatformBootstrap {

    /** Registers the loader's core extensions and returns its platform backend. */
    PlatformServicesImpl install();
}
