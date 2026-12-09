package net.saphyra.fabric.visual.api.rendering;

import net.minecraft.client.renderer.chunk.ChunkSectionLayer;
import net.fabricmc.fabric.api.client.renderer.v1.mesh.MutableQuadView;
import net.fabricmc.fabric.api.client.renderer.v1.mesh.QuadEmitter;
import net.minecraft.client.resources.model.geometry.BakedQuad;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.core.Direction;
import net.saphyra.common.visual.api.rendering.geometry.GeometryFace;
import net.saphyra.common.visual.api.rendering.geometry.GeometryMath;
import net.saphyra.common.visual.api.rendering.geometry.GeometryUV;
import net.saphyra.common.visual.api.rendering.geometry.GeometryVector;
import net.saphyra.common.visual.api.rendering.geometry.GeometryVertex;
import org.jetbrains.annotations.Nullable;

/** Emits triangular or quadrilateral custom faces; callers supply their own culling policy. */
public final class FabricFaceEmitter {
    private FabricFaceEmitter() {}

    /** Copies material appearance, then replaces geometry and normalized UVs. */
    public static void retexture(QuadEmitter emitter, GeometryFace face, GeometryUV[] uv,
                                 BakedQuad source, TextureAtlasSprite sprite, int tintIndex, ChunkSectionLayer material,
                                 @Nullable Direction cullFace) {
        emitter.fromBakedQuad(source).chunkLayer(material).cullFace(cullFace);
        geometry(emitter, face, uv);
        emitter.materialBake(new net.minecraft.client.resources.model.sprite.Material.Baked(sprite, false), MutableQuadView.BAKE_NORMALIZED);
        emitter.nominalFace(cullFace);
        emitter.tintIndex(tintIndex);
        emitter.emit();
    }

    /** Emits a face without a source quad, retaining the default mesh's unculled behavior. */
    public static void empty(QuadEmitter emitter, GeometryFace face, GeometryUV[] uv,
                             TextureAtlasSprite sprite, int tintIndex, ChunkSectionLayer material,
                             @Nullable Direction nominalFace) {
        geometry(emitter, face, uv);
        emitter.color(-1, -1, -1, -1);
        emitter.materialBake(new net.minecraft.client.resources.model.sprite.Material.Baked(sprite, false), MutableQuadView.BAKE_NORMALIZED);
        emitter.chunkLayer(material);
        emitter.nominalFace(nominalFace);
        emitter.tintIndex(tintIndex);
        emitter.emit();
    }

    /** A triangle repeats its last vertex because Fabric always consumes four vertices. */
    private static void geometry(QuadEmitter emitter, GeometryFace face, GeometryUV[] uv) {
        int count = face.vertices().length;
        if ((count != 3 && count != 4) || uv.length != count) {
            throw new IllegalArgumentException("custom faces require 3 or 4 vertices with matching UVs");
        }
        GeometryVector normal = GeometryMath.normalize(GeometryMath.normal(face));
        for (int i = 0; i < 4; i++) {
            int index = Math.min(i, count - 1);
            GeometryVertex vertex = face.vertices()[index];
            emitter.pos(i, vertex.x(), vertex.y(), vertex.z());
            emitter.normal(i, normal.x(), normal.y(), normal.z());
            emitter.uv(i, uv[index].u(), uv[index].v());
        }
    }
}
