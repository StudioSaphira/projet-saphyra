package net.saphyra.common.visual.api.gui.client;

import net.minecraft.client.core.registries.BuiltInClientRegistries;
import net.minecraft.client.gui.screens.MenuScreens;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.MenuAccess;
import net.minecraft.core.Registry;
import net.minecraft.resources.Identifier;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.MenuType;
import net.saphyra.common.core.api.registry.PlatformRegistryObject;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;

/** Binds native screen constructors to menu registry handles during physical-client initialization. */
public final class MenuScreenBindings {
    private static final Map<Identifier, MenuScreens.ScreenConstructor<?, ?>> PENDING = new LinkedHashMap<>();
    private static boolean ready;

    private MenuScreenBindings() {}

    /**
     * Registers the screen under its menu's identifier, without resolving a deferred menu object.
     * Call once per menu in the owning mod's client initializer, before client registries freeze.
     */
    public static synchronized <M extends AbstractContainerMenu, S extends Screen & MenuAccess<M>> void register(
            PlatformRegistryObject<MenuType<M>> menu, MenuScreens.ScreenConstructor<M, S> constructor) {
        Identifier id = menu.getId();
        Objects.requireNonNull(constructor, "constructor");
        if (ready) {
            Registry.register(BuiltInClientRegistries.MENU_SCREEN, id, constructor);
        } else if (PENDING.putIfAbsent(id, constructor) != null) {
            throw new IllegalStateException("Duplicate menu screen: " + id);
        }
    }

    /** Loader hook for the writable client menu-screen registry. */
    public static synchronized void registryReady() {
        if (ready) return;
        PENDING.forEach((id, constructor) -> Registry.register(BuiltInClientRegistries.MENU_SCREEN, id, constructor));
        PENDING.clear();
        ready = true;
    }
}
