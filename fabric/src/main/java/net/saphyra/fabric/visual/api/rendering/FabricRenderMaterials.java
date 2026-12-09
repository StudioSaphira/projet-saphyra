package net.saphyra.fabric.visual.api.rendering;

import net.fabricmc.fabric.api.client.renderer.v1.Renderer;
import net.minecraft.client.renderer.chunk.ChunkSectionLayer;

/** Reusable client rendering utility, independent of consuming mods. */
public final class FabricRenderMaterials {

    private FabricRenderMaterials() {
    }

    /**
     * Returns the active Fabric Renderer.
     */
    public static Renderer getRenderer() {
        Renderer renderer =
                Renderer.get();

        if (renderer == null) {
            throw new IllegalStateException("Fabric Renderer is not available");
        }

        return renderer;
    }

    /**
     * Returns the standard Fabric render material.
     */
    public static ChunkSectionLayer getCutoutMaterial() {
        return ChunkSectionLayer.CUTOUT;
    }
}
