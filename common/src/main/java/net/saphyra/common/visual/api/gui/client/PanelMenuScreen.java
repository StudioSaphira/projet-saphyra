package net.saphyra.common.visual.api.gui.client;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.Slot;

/** A texture-free container screen with a framed panel and recessed active menu slots. */
public class PanelMenuScreen<M extends AbstractContainerMenu> extends AbstractContainerScreen<M> {
    /**
     * Creates a screen with the supplied pixel dimensions. Slot positions come from the menu.
     * The inventory label offset is relative to the top edge of the panel.
     */
    public PanelMenuScreen(M menu, Inventory inventory, Component title, int width, int height, int inventoryLabelY) {
        super(menu, inventory, title, width, height);
        this.inventoryLabelY = inventoryLabelY;
    }

    /** Draws the panel beneath vanilla's item, focus, tooltip and accessibility layers. */
    @Override
    public void extractBackground(GuiGraphicsExtractor graphics) {
        super.extractBackground(graphics);
        int right = leftPos + imageWidth;
        int bottom = topPos + imageHeight;
        graphics.fill(leftPos, topPos, right, bottom, 0xFF373737);
        graphics.fill(leftPos + 1, topPos + 1, right - 1, bottom - 1, 0xFFFFFFFF);
        graphics.fill(leftPos + 3, topPos + 3, right - 3, bottom - 3, 0xFFC6C6C6);
        for (Slot slot : menu.slots) {
            if (slot.isActive()) drawSlot(graphics, leftPos + slot.x - 1, topPos + slot.y - 1);
        }
    }

    /** Draws an 18-by-18 backing at absolute GUI coordinates. Override to change slot presentation. */
    protected void drawSlot(GuiGraphicsExtractor graphics, int x, int y) {
        graphics.fill(x, y, x + 18, y + 18, 0xFFFFFFFF);
        graphics.fill(x, y, x + 17, y + 17, 0xFF373737);
        graphics.fill(x + 1, y + 1, x + 17, y + 17, 0xFF8B8B8B);
    }
}
