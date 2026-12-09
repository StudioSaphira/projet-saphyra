package net.saphyra.common.core.api.registry;

import net.minecraft.resources.Identifier;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntityType;

import net.saphyra.common.core.api.platform.PlatformServices;

import java.util.function.Supplier;

/**
 * Loader-neutral registrations scoped to the consuming mod's namespace.
 *
 * <p>Declare content in dependency order, then call {@link #register()} once. Fabric registers
 * values immediately; NeoForge resolves deferred suppliers on its registry events. Never resolve a
 * deferred handle during static initialization.
 */
public interface PlatformRegistry {

    /** Opens the active loader's registry for a mod after Saphyra initialization. */
    static PlatformRegistry forMod(String modId) {
        return PlatformServices.extension(PlatformRegistryFactory.class).create(modId);
    }

    /** Returns the namespace owned by this registry instance. */
    String namespace();

    <T extends net.minecraft.world.entity.Entity>
            PlatformRegistryObject<net.minecraft.world.entity.EntityType<T>> registerEntityType(
                    String id, Supplier<net.minecraft.world.entity.EntityType<T>> supplier);

    <T extends Block> PlatformRegistryObject<T> registerBlock(String id, Supplier<T> supplier);

    <T extends Item> PlatformRegistryObject<T> registerItem(String id, Supplier<T> supplier);

    /** Supplies the resource key before the block constructor reads its properties. */
    default <T extends Block> PlatformRegistryObject<T> registerBlock(String id,
            java.util.function.Function<net.minecraft.world.level.block.state.BlockBehaviour.Properties, T> factory) {
        var key = net.minecraft.resources.ResourceKey.create(net.minecraft.core.registries.Registries.BLOCK,
                Identifier.fromNamespaceAndPath(namespace(), id));
        return registerBlock(id, () -> factory.apply(net.minecraft.world.level.block.state.BlockBehaviour.Properties.of().setId(key)));
    }

    /** Supplies the resource key before the item constructor reads its properties. */
    default <T extends Item> PlatformRegistryObject<T> registerItem(String id,
            java.util.function.Function<Item.Properties, T> factory) {
        var key = net.minecraft.resources.ResourceKey.create(net.minecraft.core.registries.Registries.ITEM,
                Identifier.fromNamespaceAndPath(namespace(), id));
        return registerItem(id, () -> factory.apply(new Item.Properties().setId(key)));
    }

    PlatformRegistryObject<Item> registerBlockItem(
            String id, PlatformRegistryObject<? extends Block> block);

    <T extends BlockEntityType<?>> PlatformRegistryObject<T> registerBlockEntity(
            String id, Supplier<T> supplier);

    PlatformCreativeModeTabBuilder createCreativeModeTabBuilder();

    PlatformRegistryObject<CreativeModeTab> registerCreativeModeTab(
            String id, Supplier<PlatformCreativeModeTabBuilder> builder);

    PlatformRegistryObject<CreativeModeTab> registerCreativeModeTab(
            String id, Identifier before, Supplier<PlatformCreativeModeTabBuilder> builder);

    <T extends net.minecraft.world.inventory.AbstractContainerMenu>
            PlatformRegistryObject<net.minecraft.world.inventory.MenuType<T>> registerMenu(
                    String id,
                    java.util.function.BiFunction<
                                    Integer, net.minecraft.world.entity.player.Inventory, T>
                            factory);

    <T extends net.minecraft.world.level.block.entity.BlockEntity>
            PlatformRegistryObject<BlockEntityType<T>> registerBlockEntity(
                    String id,
                    java.util.function.BiFunction<
                                    net.minecraft.core.BlockPos,
                                    net.minecraft.world.level.block.state.BlockState,
                                    T>
                            factory,
                    Supplier<Block[]> blocks);

    /**
     * Finishes registration; NeoForge attaches deferred registries to the owning mod's event bus.
     */
    void register();
}
