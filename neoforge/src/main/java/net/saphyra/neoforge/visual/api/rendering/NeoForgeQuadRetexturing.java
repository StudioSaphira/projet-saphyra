package net.saphyra.neoforge.visual.api.rendering;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.renderer.chunk.ChunkSectionLayer;
import net.minecraft.client.model.geom.builders.UVPair;
import net.saphyra.common.visual.api.rendering.ModelParts;
import net.minecraft.client.resources.model.geometry.BakedQuad;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.renderer.block.dispatch.BlockStateModel;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.state.BlockState;
import net.saphyra.common.visual.api.rendering.BlockModelProvider;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/** Retextures supplied models without knowing the consumer block or material slots. */
public final class NeoForgeQuadRetexturing {

    private NeoForgeQuadRetexturing() {}

    /**
     * <h1>TINT</h1>
     * ================================================================
     * Encodes the tint index of a material slot.
     */
    public static int encodeTintIndex(
            int tintIndex,
            int tintOffset
    ) {
        if (tintIndex < 0) {
            return tintIndex;
        }

        return tintIndex + tintOffset;
    }

    /**
     * <h1>QUAD REMAPPING</h1>
     * ================================================================
     * Remaps the UV coordinates of a material quad from its original
     * sprite to the sprite of the copied block.
     *
     * <p>The geometry remains unchanged. Only its texture mapping
     * is replaced.</p>
     */
    public static @NotNull BakedQuad remapQuad(
            @NotNull BakedQuad sourceQuad,
            @NotNull TextureAtlasSprite sourceSprite,
            @NotNull BakedQuad copiedQuad,
            int tintOffset
    ) {
        var material = copiedQuad.materialInfo();
        var target = material.sprite();
        var info = new BakedQuad.MaterialInfo(target, material.layer(), material.itemRenderType(),
                material.itemGlintRenderType(), material.itemGlintSpecialRenderType(),
                encodeTintIndex(material.tintIndex(), tintOffset), material.shadeDirectionOverride(),
                material.lightEmission(), material.ambientOcclusion());
        long[] uv = new long[4];
        for (int i = 0; i < uv.length; i++) {
            long packed = sourceQuad.packedUV(i);
            float u = (UVPair.unpackU(packed) - sourceSprite.getU0()) / (sourceSprite.getU1() - sourceSprite.getU0());
            float v = (UVPair.unpackV(packed) - sourceSprite.getV0()) / (sourceSprite.getV1() - sourceSprite.getV0());
            uv[i] = UVPair.pack(target.getU(u), target.getV(v));
        }
        return new BakedQuad(sourceQuad.position0(), sourceQuad.position1(), sourceQuad.position2(),
                sourceQuad.position3(), uv[0], uv[1], uv[2], uv[3], sourceQuad.direction(), info,
                sourceQuad.bakedNormals(), sourceQuad.bakedColors());
    }

    /**
     * <h1>RETEXTURING</h1>
     * ================================================================
     * Retextures a material geometry model using the corresponding
     * copied block model.
     */
    public static @NotNull List<BakedQuad> retextureModel(
            @NotNull BlockStateModel geometryModel,
            @Nullable BlockState copycatState,
            @NotNull BlockState copiedState,
            @Nullable Direction side,
            @NotNull RandomSource random,
            @Nullable ChunkSectionLayer renderType,
            int tintOffset
    ) {
        BlockStateModel copiedModel =
                BlockModelProvider.getModel(copiedState);

        List<BakedQuad> geometryQuads =
                ModelParts.collect(geometryModel, random).stream()
                        .flatMap(part -> part.getQuads(side).stream())
                        .filter(quad -> renderType == null || quad.materialInfo().layer() == renderType).toList();

        if (geometryQuads.isEmpty()) {
            return List.of();
        }

        List<BakedQuad> result =
                new ArrayList<>();

        for (BakedQuad geometryQuad : geometryQuads) {

            Direction direction =
                    side != null
                            ? side
                            : geometryQuad.direction();

            List<BakedQuad> copiedQuads =
                    NeoForgeModelQueries.findMatchingCopiedQuads(
                            copiedModel,
                            copiedState,
                            direction,
                            geometryQuad,
                            random,
                            renderType
                    );

            if (copiedQuads.isEmpty()) {
                result.add(geometryQuad);
                continue;
            }

            for (BakedQuad copiedQuad : copiedQuads) {

                result.add(
                        remapQuad(
                                geometryQuad,
                                geometryQuad.materialInfo().sprite(),
                                copiedQuad,
                                tintOffset
                        )
                );
            }
        }

        return result;
    }
}
