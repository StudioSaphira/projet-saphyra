package net.saphyra.fabric.visual.api.rendering;

import java.util.List;
import net.saphyra.common.visual.api.rendering.ModelParts;
import java.util.function.Supplier;
import net.minecraft.client.renderer.chunk.ChunkSectionLayer;
import net.fabricmc.fabric.api.client.renderer.v1.mesh.MutableQuadView;
import net.fabricmc.fabric.api.client.renderer.v1.mesh.QuadEmitter;
import net.minecraft.client.resources.model.geometry.BakedQuad;
import net.minecraft.client.renderer.block.dispatch.BlockStateModel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.client.renderer.block.BlockAndTintGetter;
import net.minecraft.world.level.block.state.BlockState;
import net.saphyra.common.visual.api.rendering.BlockModelProvider;
import org.jetbrains.annotations.NotNull;

/** Retextures supplied models without knowing the consumer block or material slots. */
public final class FabricQuadRetexturing {

    private FabricQuadRetexturing() {
    }

    /**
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
     * Emits a vanilla BakedQuad through the Fabric Renderer API.
     */
    public static void emitQuad(
            @NotNull QuadEmitter emitter,
            @NotNull BakedQuad quad,
            @NotNull ChunkSectionLayer material
    ) {
        emitter.fromBakedQuad(quad).chunkLayer(material);

        emitter.emit();
    }

    /**
     * Emits a geometry quad retextured using the sprite of a copied quad.
     *
     * <p>This is the Fabric equivalent of NeoForge's
     * {@code remapQuad()}.</p>
     *
     * <p>The geometry itself always comes from {@code geometryQuad}.
     * Only its UV coordinates are remapped from the geometry sprite
     * to the copied sprite.</p>
     */
    public static void emitRetexturedQuad(
            @NotNull QuadEmitter emitter,
            @NotNull BakedQuad geometryQuad,
            @NotNull BakedQuad copiedQuad,
            int tintOffset
    ) {
        emitter.fromBakedQuad(geometryQuad).chunkLayer(copiedQuad.materialInfo().layer());

        emitter.materialBake(
                new net.minecraft.client.resources.model.sprite.Material.Baked(copiedQuad.materialInfo().sprite(), false),
                MutableQuadView.BAKE_LOCK_UV
        );

        emitter.tintIndex(
                encodeTintIndex(
                        copiedQuad.materialInfo().tintIndex(),
                        tintOffset
                )
        );

        emitter.emit();
    }

    private static List<BakedQuad> getAllGeometryQuads(
            @NotNull BlockStateModel model,
            @NotNull BlockState state,
            @NotNull RandomSource random
    ) {

        List<BakedQuad> result = new java.util.ArrayList<>();
        for (var part : ModelParts.collect(model, random)) {
            result.addAll(part.getQuads(null));
            for (Direction side : Direction.values()) result.addAll(part.getQuads(side));
        }
        return result;
    }

    public static void emitBaseModel(
            @NotNull BlockStateModel model,
            @NotNull BlockState state,
            @NotNull Supplier<RandomSource> randomSupplier,
            @NotNull QuadEmitter emitter
    ) {
        RandomSource random = randomSupplier.get();



        ChunkSectionLayer material =
                FabricRenderMaterials.getCutoutMaterial();

        List<BakedQuad> quads =
                getAllGeometryQuads(
                        model,
                        state,
                        random
                );

        for (BakedQuad quad : quads) {
            emitQuad(
                    emitter,
                    quad,
                    material
            );
        }
    }

    /**
     * Emits a retextured material model through Fabric Renderer.
     */
    public static void retextureModel(
            @NotNull BlockStateModel geometryModel,
            @SuppressWarnings("unused") @NotNull BlockAndTintGetter blockView,
            @NotNull BlockState copycatState,
            @SuppressWarnings("unused") @NotNull BlockPos pos,
            @NotNull BlockState copiedState,
            @NotNull Supplier<RandomSource> randomSupplier,
            @NotNull QuadEmitter emitter,
            int tintOffset
    ) {
        BlockStateModel copiedModel =
                BlockModelProvider.getModel(copiedState);



        RandomSource random =
                randomSupplier.get();

        List<BakedQuad> geometryQuads =
                getAllGeometryQuads(
                        geometryModel,
                        copycatState,
                        random
                );

        if (geometryQuads.isEmpty()) {
            return;
        }

        for (BakedQuad geometryQuad : geometryQuads) {

            Direction direction =
                    geometryQuad.direction();

            List<BakedQuad> copiedQuads =
                    FabricModelQueries.findMatchingCopiedQuads(
                            copiedModel,
                            copiedState,
                            direction,
                            geometryQuad,
                            random
                    );

            if (copiedQuads.isEmpty()) {
                emitQuad(
                        emitter,
                        geometryQuad,
                        FabricRenderMaterials.getCutoutMaterial()
                );

                continue;
            }

            for (BakedQuad copiedQuad : copiedQuads) {
                emitRetexturedQuad(
                        emitter,
                        geometryQuad,
                        copiedQuad,
                        tintOffset
                );
            }
        }
    }
}
