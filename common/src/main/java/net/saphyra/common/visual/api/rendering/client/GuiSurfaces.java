package net.saphyra.common.visual.api.rendering.client;

import net.minecraft.client.gui.GuiGraphicsExtractor;

/** Client GUI primitives submitted to Minecraft's current extraction pass. Colors are packed ARGB. */
public final class GuiSurfaces {
    private GuiSurfaces() {}

    /** Draws a raised or recessed rectangle using a uniform edge thickness in logical GUI pixels. */
    public static void bevel(GuiGraphicsExtractor graphics, int x, int y, int width, int height,
                             int edge, int topLeft, int bottomRight, int center) {
        if (edge < 1 || width <= 0 || height <= 0 || edge > (Math.min(width, height) - 1) / 2) {
            throw new IllegalArgumentException("Expected a visible beveled interior");
        }
        int right = x + width;
        int bottom = y + height;
        graphics.fill(x, y, right, bottom, bottomRight);
        graphics.fill(x, y, right - edge, bottom - edge, topLeft);
        graphics.fill(x + edge, y + edge, right - edge, bottom - edge, center);
    }
}
