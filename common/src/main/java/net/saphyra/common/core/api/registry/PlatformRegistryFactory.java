package net.saphyra.common.core.api.registry;

/** Creates a registry for a loaded mod using the backend installed by its loader. */
@FunctionalInterface
public interface PlatformRegistryFactory {

    PlatformRegistry create(String modId);
}
