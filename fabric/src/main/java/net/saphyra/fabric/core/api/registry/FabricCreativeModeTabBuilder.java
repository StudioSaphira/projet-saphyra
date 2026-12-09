package net.saphyra.fabric.core.api.registry;

import net.fabricmc.fabric.api.creativetab.v1.FabricCreativeModeTab;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.ItemStack;
import net.saphyra.common.core.api.registry.PlatformCreativeModeTabBuilder;

import java.util.function.Supplier;

/** Shared FabricCreativeModeTabBuilder implementation for consuming mods. */
public final class FabricCreativeModeTabBuilder implements PlatformCreativeModeTabBuilder {

    private final CreativeModeTab.Builder builder;
    private boolean searchBar;
    private Identifier predecessor;

    public FabricCreativeModeTabBuilder() {
        this.builder = FabricCreativeModeTab.builder();
    }

    @Override
    public PlatformCreativeModeTabBuilder title(Component title) {
        builder.title(title);
        return this;
    }

    @Override
    public PlatformCreativeModeTabBuilder icon(Supplier<ItemStack> icon) {
        builder.icon(icon);
        return this;
    }

    @Override
    public PlatformCreativeModeTabBuilder displayItems(
            CreativeModeTab.DisplayItemsGenerator generator) {
        builder.displayItems(generator);
        return this;
    }

    @Override
    public PlatformCreativeModeTabBuilder withSearchBar() {
        searchBar = true;
        builder.backgroundTexture(
                Identifier.withDefaultNamespace(
                        "textures/gui/container/creative_inventory/tab_item_search.png"));
        return this;
    }

    @Override
    public PlatformCreativeModeTabBuilder withTabsBefore(Identifier before) {
        predecessor = before;
        return this;
    }

    @Override
    public CreativeModeTab build() {
        CreativeModeTab tab = builder.build();
        FabricTabSettings.configure(tab, searchBar, predecessor);
        return tab;
    }
}
