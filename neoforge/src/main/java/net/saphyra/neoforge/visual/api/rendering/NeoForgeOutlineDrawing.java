package net.saphyra.neoforge.visual.api.rendering;

import com.mojang.blaze3d.vertex.PoseStack;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.resources.model.geometry.BakedQuad;
import net.minecraft.client.renderer.block.dispatch.BlockStateModel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.state.BlockState;
import net.saphyra.common.visual.api.rendering.ModelParts;
import net.saphyra.common.visual.api.rendering.geometry.GeometryFace;
import net.saphyra.common.visual.api.rendering.geometry.GeometryVertex;
import net.saphyra.common.visual.api.rendering.geometry.OutlineGeometry;
import net.saphyra.common.visual.api.rendering.OutlineDrawing;

/** Adapts NeoForge baked model data to the shared custom outline renderer. */
public final class NeoForgeOutlineDrawing {
    private NeoForgeOutlineDrawing() {}

    /** Draws all baked face edges, including unculled faces and degenerate triangle quads. */
    public static void render(PoseStack stack, SubmitNodeCollector collector, BlockPos pos,
                              BlockState state) {
        Minecraft minecraft = Minecraft.getInstance();
        var camera = minecraft.gameRenderer.mainCamera().position();
        BlockStateModel model = minecraft.getModelManager().getBlockStateModelSet().get(state);
        var quads = collectQuads(model);
        GeometryFace[] faces = new GeometryFace[quads.size()];
        for (int i = 0; i < faces.length; i++) {
            BakedQuad quad = quads.get(i);

            GeometryVertex[] vertices = new GeometryVertex[4];
            for (int j = 0; j < 4; j++) {
                var vertex = quad.position(j);
                vertices[j] = new GeometryVertex(vertex.x(), vertex.y(), vertex.z());
            }
            faces[i] = new GeometryFace(quad.direction(), vertices);
        }
        var lines = OutlineGeometry.lines(faces);
        if (lines.isEmpty()) return;
        stack.pushPose();
        try {
            stack.translate(pos.getX() - camera.x, pos.getY() - camera.y, pos.getZ() - camera.z);
            collector.submitCustomGeometry(stack, RenderTypes.lines(), (pose, buffer) -> OutlineDrawing.draw(pose, buffer, lines, 0, 0, 0));
        } finally {
            stack.popPose();
        }
    }

    private static List<BakedQuad> collectQuads(BlockStateModel model) {
        List<BakedQuad> result = new ArrayList<>();
        RandomSource random = RandomSource.create(42L);
        for (var part : ModelParts.collect(model, random)) {
            for (Direction side : Direction.values()) result.addAll(part.getQuads(side));
            result.addAll(part.getQuads(null));
        }
        return result;
    }
}
