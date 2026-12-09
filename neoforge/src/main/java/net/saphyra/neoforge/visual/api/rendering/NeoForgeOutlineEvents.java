package net.saphyra.neoforge.visual.api.rendering;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.neoforged.neoforge.client.event.ExtractBlockOutlineRenderStateEvent;
import net.neoforged.neoforge.common.NeoForge;
import net.saphyra.common.visual.api.rendering.geometry.OutlineGeometry;
import net.saphyra.common.visual.api.rendering.OutlineDrawing;
import net.saphyra.common.visual.api.rendering.OutlineProviders;

/** Bridges NeoForge selection rendering to consumer-supplied block-local geometry. */
public final class NeoForgeOutlineEvents {

    private NeoForgeOutlineEvents() {}

    public static void register() {
        NeoForge.EVENT_BUS.addListener(NeoForgeOutlineEvents::render);
    }

    private static void render(ExtractBlockOutlineRenderStateEvent event) {
        var pos = event.getBlockPos();
        var faces = OutlineProviders.faces(event.getLevel(), pos, event.getBlockState());
        if (faces == null) return;
        var lines = OutlineGeometry.lines(faces);
        if (lines.isEmpty()) return;
        event.addCustomRenderer((outline, collector, stack, level) -> {
            var camera = level.cameraRenderState.pos;
            collector.submitCustomGeometry(stack, RenderTypes.lines(), (pose, buffer) ->
                    OutlineDrawing.draw(pose, buffer, lines, (float) (pos.getX() - camera.x),
                            (float) (pos.getY() - camera.y), (float) (pos.getZ() - camera.z)));
            return true;
        });
    }
}
