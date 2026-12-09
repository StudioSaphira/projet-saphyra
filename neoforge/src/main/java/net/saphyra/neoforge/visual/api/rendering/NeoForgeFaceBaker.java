package net.saphyra.neoforge.visual.api.rendering;

import net.minecraft.client.resources.model.geometry.BakedQuad;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.saphyra.common.visual.api.rendering.geometry.GeometryFace;
import net.saphyra.common.visual.api.rendering.geometry.GeometryMath;
import net.saphyra.common.visual.api.rendering.geometry.GeometryUV;
import net.saphyra.common.visual.api.rendering.geometry.GeometryVector;
import net.saphyra.common.visual.api.rendering.geometry.GeometryVertex;
import org.jetbrains.annotations.Nullable;

/** Packs custom triangular or quadrilateral faces into NeoForge's baked vertex format. */
public final class NeoForgeFaceBaker {
    private NeoForgeFaceBaker() {}

    public static BakedQuad bake(GeometryFace face, GeometryUV[] uv, TextureAtlasSprite sprite,
                                 @Nullable BakedQuad source, int tintIndex) {
        int count = face.vertices().length;
        if ((count != 3 && count != 4) || uv.length != count) {
            throw new IllegalArgumentException("Expected a triangle or quad with matching UVs");
        }
        var positions = new org.joml.Vector3f[4];
        long[] packed = new long[4];
        for (int i = 0; i < 4; i++) {
            int index = Math.min(i, count - 1);
            var vertex = face.vertices()[index];
            positions[i] = new org.joml.Vector3f(vertex.x(), vertex.y(), vertex.z());
            packed[i] = net.minecraft.client.model.geom.builders.UVPair.pack(
                    sprite.getU(uv[index].u()), sprite.getV(uv[index].v()));
        }
        var info = BakedQuad.MaterialInfo.of(new net.minecraft.client.resources.model.sprite.Material.Baked(sprite, false),
                sprite.transparency(), tintIndex, source == null ? null : source.materialInfo().shadeDirectionOverride(),
                source == null ? 0 : source.materialInfo().lightEmission(), source == null || source.materialInfo().ambientOcclusion());
        return new BakedQuad(positions[0], positions[1], positions[2], positions[3],
                packed[0], packed[1], packed[2], packed[3], face.direction(), info,
                net.neoforged.neoforge.client.model.quad.BakedNormals.UNSPECIFIED,
                source == null ? net.neoforged.neoforge.client.model.quad.BakedColors.DEFAULT : source.bakedColors());
    }
}
