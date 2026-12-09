package net.saphyra.fabric.visual.api.rendering;

import net.fabricmc.fabric.api.client.rendering.v1.RenderStateDataKey;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelExtractionEvents;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderEvents;
import net.saphyra.common.visual.api.rendering.geometry.OutlineLine;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.saphyra.common.visual.api.rendering.geometry.OutlineGeometry;
import net.saphyra.common.visual.api.rendering.OutlineDrawing;
import net.saphyra.common.visual.api.rendering.OutlineProviders;

/** Bridges Fabric selection rendering to consumer-supplied block-local geometry. */
public final class FabricOutlineEvents {

    private FabricOutlineEvents() {}

    private static final RenderStateDataKey<java.util.List<OutlineLine>> LINES = RenderStateDataKey.create();

    public static void register() {
        LevelExtractionEvents.AFTER_BLOCK_OUTLINE_EXTRACTION.register((context, hit) -> {
            var state = context.levelState();
            var outline = state.blockOutlineRenderState;
            var lines = java.util.List.<OutlineLine>of();
            if (outline != null) {
                var pos = outline.pos();
                var faces = OutlineProviders.faces(context.level(), pos, context.level().getBlockState(pos));
                if (faces != null) lines = OutlineGeometry.lines(faces);
            }
            state.setData(LINES, lines);
        });
        LevelRenderEvents.BEFORE_BLOCK_OUTLINE.register((context, outline) -> {
            var lines = context.levelState().getData(LINES);
            if (lines == null || lines.isEmpty()) return true;
            var pos = outline.pos();
            var camera = context.levelState().cameraRenderState.pos;
            context.submitNodeCollector().submitCustomGeometry(context.poseStack(), RenderTypes.lines(), (pose, buffer) ->
                    OutlineDrawing.draw(pose, buffer, lines, (float) (pos.getX() - camera.x),
                            (float) (pos.getY() - camera.y), (float) (pos.getZ() - camera.z)));
            return false;
        });
    }
}
