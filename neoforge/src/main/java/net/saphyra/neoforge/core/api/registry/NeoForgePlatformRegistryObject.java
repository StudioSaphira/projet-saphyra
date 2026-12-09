package net.saphyra.neoforge.core.api.registry;

import net.minecraft.resources.Identifier;
import net.saphyra.common.core.api.registry.PlatformRegistryObject;

import java.util.function.Supplier;

/** Shared NeoForgePlatformRegistryObject implementation for consuming mods. */
public final class NeoForgePlatformRegistryObject<T> implements PlatformRegistryObject<T> {

    private final Supplier<? extends T> supplier;
    private final Supplier<Identifier> idSupplier;

    public NeoForgePlatformRegistryObject(
            Supplier<? extends T> supplier, Supplier<Identifier> idSupplier) {
        this.supplier = supplier;
        this.idSupplier = idSupplier;
    }

    @Override
    public T get() {
        return supplier.get();
    }

    @Override
    public Identifier getId() {
        return idSupplier.get();
    }
}
