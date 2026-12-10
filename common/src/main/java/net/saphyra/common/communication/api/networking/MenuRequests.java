package net.saphyra.common.communication.api.networking;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.inventory.AbstractContainerMenu;

/** Authorization checks for requests issued from an open container screen. */
public final class MenuRequests {
    private MenuRequests() {}

    /**
     * Checks the server-owned active menu, its synchronization ID, and its vanilla access rule.
     * Call on the server thread, then validate any action-specific permissions and bounds.
     */
    public static boolean matches(ServerPlayer player, int containerId, Class<? extends AbstractContainerMenu> menuClass) {
        AbstractContainerMenu open = player.containerMenu;
        return open.containerId == containerId && menuClass.isInstance(open) && open.stillValid(player);
    }
}
