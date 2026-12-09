package net.saphyra.fabric.core.api.registry;

import net.minecraft.resources.Identifier;
import net.saphyra.common.core.api.registry.PlatformRegistryObject;

/** Shared FabricPlatformRegistryObject implementation for consuming mods. */
public final class FabricPlatformRegistryObject<T> implements PlatformRegistryObject<T> {

    private final T value;
    private final Identifier id;

    public FabricPlatformRegistryObject(T value, Identifier id) {
        this.value = value;
        this.id = id;
    }

    @Override
    public T get() {
        return value;
    }

    @Override
    public Identifier getId() {
        return id;
    }
}
