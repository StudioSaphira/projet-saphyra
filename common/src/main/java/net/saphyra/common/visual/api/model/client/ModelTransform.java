package net.saphyra.common.visual.api.model.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;

/**
 * Immutable local transform in block units and degrees. Appends translation, X/Y/Z rotations
 * and scale in that order to a native pose. The pivot is the part's local origin.
 */
public record ModelTransform(float x, float y, float z, float pitch, float yaw, float roll,
                             float scaleX, float scaleY, float scaleZ) {
    public static final ModelTransform IDENTITY = translation(0, 0, 0);

    public ModelTransform {
        if (!Float.isFinite(x) || !Float.isFinite(y) || !Float.isFinite(z)
                || !Float.isFinite(pitch) || !Float.isFinite(yaw) || !Float.isFinite(roll)
                || !Float.isFinite(scaleX) || !Float.isFinite(scaleY) || !Float.isFinite(scaleZ)
                || scaleX == 0 || scaleY == 0 || scaleZ == 0) {
            throw new IllegalArgumentException("Model transforms require finite values and nonzero scales");
        }
    }

    /** Creates a translation with unit scale. */
    public static ModelTransform translation(float x, float y, float z) {
        return new ModelTransform(x, y, z, 0, 0, 0, 1, 1, 1);
    }

    /** Applies to the current frame. The caller owns its push and pop. */
    public void apply(PoseStack poses) {
        poses.translate(x, y, z);
        if (pitch != 0) poses.rotateDegrees(Axis.XP, pitch);
        if (yaw != 0) poses.rotateDegrees(Axis.YP, yaw);
        if (roll != 0) poses.rotateDegrees(Axis.ZP, roll);
        if (scaleX != 1 || scaleY != 1 || scaleZ != 1) poses.scale(scaleX, scaleY, scaleZ);
    }
}
