package net.saphyra.common.core.api.registry;

import net.minecraft.resources.Identifier;

import java.util.function.Supplier;

/** Shared PlatformRegistryObject implementation for consuming mods. */
public interface PlatformRegistryObject<T> extends Supplier<T> {

    @Override
    T get();

    Identifier getId();
}
