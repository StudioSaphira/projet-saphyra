package net.saphyra.common.visual.api.rendering.client;

import com.mojang.blaze3d.vertex.PoseStack;
import java.util.Objects;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.world.phys.Vec3;

/**
 * Borrowed native submission data for one renderer invocation. Position is absolute, poses are
 * already local to the renderer. Time is measured in fractional ticks. Never retain this context.
 */
public record RenderContext(PoseStack poses, SubmitNodeCollector nodes, int light, int overlay,
                            Vec3 position, CameraRenderState camera, double time) {
    public RenderContext {
        Objects.requireNonNull(poses);
        Objects.requireNonNull(nodes);
        Objects.requireNonNull(position);
        Objects.requireNonNull(camera);
        if (!Double.isFinite(time)) throw new IllegalArgumentException("Invalid render time");
    }

    /** Uses extracted block state. Pass the animation clock captured during extraction. */
    public static RenderContext block(BlockEntityRenderState state, PoseStack poses, SubmitNodeCollector nodes,
                                      CameraRenderState camera, double time) {
        return new RenderContext(poses, nodes, state.lightCoords, OverlayTexture.NO_OVERLAY,
                Vec3.atLowerCornerOf(state.blockPos), camera, time);
    }

    /** Uses interpolated entity coordinates and age from the native render state. */
    public static RenderContext entity(EntityRenderState state, PoseStack poses, SubmitNodeCollector nodes,
                                       CameraRenderState camera, int overlay) {
        return new RenderContext(poses, nodes, state.lightCoords, overlay,
                new Vec3(state.x, state.y, state.z), camera, state.ageInTicks);
    }

    /** Accesses the current client resource generation. */
    public RenderResources resources() {
        return Visoria.resources();
    }

    /**
     * Submits custom effect geometry in the current pose. Capture immutable values only.
     * Minecraft provides the pose and vertices when the queued geometry is drawn.
     */
    public void effect(int order, RenderType layer, SubmitNodeCollector.CustomGeometryRenderer geometry) {
        nodes.order(order).submitCustomGeometry(poses, Objects.requireNonNull(layer), Objects.requireNonNull(geometry));
    }

    /** Isolates transforms applied by a part or effect, including on exceptional return. */
    public void scoped(Runnable action) {
        poses.pushPose();
        try {
            action.run();
        } finally {
            poses.popPose();
        }
    }
}
