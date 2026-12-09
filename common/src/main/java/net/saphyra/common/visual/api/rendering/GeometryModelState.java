package net.saphyra.common.visual.api.rendering;

import com.mojang.math.Transformation;
import net.minecraft.client.renderer.block.dispatch.ModelState;
import net.minecraft.core.BlockMath;
import net.minecraft.core.Direction;
import org.jetbrains.annotations.NotNull;
import org.joml.Matrix4f;
import org.joml.Matrix4fc;

/** Reusable client rendering utility, independent of consuming mods. */
public final class GeometryModelState implements ModelState {

    private final Transformation rotation;
    private final boolean uvLocked;

    public GeometryModelState(@NotNull Transformation rotation, boolean uvLocked) {
        this.rotation = rotation;
        this.uvLocked = uvLocked;
    }

    @Override
    public @NotNull Transformation transformation() {
        return rotation;
    }

    public boolean isUvLocked() {
        return uvLocked;
    }

    @Override
    public Matrix4fc faceTransformation(Direction face) {
        return uvLocked ? BlockMath.getFaceTransformation(rotation, face).getMatrix() : NO_TRANSFORM;
    }

    @Override
    public Matrix4fc inverseFaceTransformation(Direction face) {
        return uvLocked ? new Matrix4f(faceTransformation(face)).invert() : NO_TRANSFORM;
    }
}
