package net.saphyra.fabric.visual.api.rendering;

import java.util.List;
import net.saphyra.common.visual.api.rendering.ModelParts;
import net.minecraft.client.resources.model.geometry.BakedQuad;
import net.minecraft.client.renderer.block.dispatch.BlockStateModel;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/** Reusable client rendering utility, independent of consuming mods. */
public final class FabricModelQueries {

    private FabricModelQueries() {
    }

    public static @NotNull List<BakedQuad> getCopiedQuads(
            @NotNull BlockStateModel copiedModel,
            @NotNull BlockState copiedState,
            @Nullable Direction direction,
            @NotNull RandomSource random
    ) {
        var parts = ModelParts.collect(copiedModel, random);
        var quads = parts.stream().flatMap(part -> part.getQuads(direction).stream()).toList();
        if (!quads.isEmpty() || direction == null) return quads;
        return parts.stream().flatMap(part -> part.getQuads(null).stream()).toList();
    }

    public static @NotNull List<BakedQuad> findMatchingCopiedQuads(
            @NotNull BlockStateModel copiedModel,
            @NotNull BlockState copiedState,
            @Nullable Direction geometryDirection,
            @NotNull BakedQuad geometryQuad,
            @NotNull RandomSource random
    ) {
        Direction direction =
                geometryDirection != null
                        ? geometryDirection
                        : geometryQuad.direction();

        return getCopiedQuads(
                copiedModel,
                copiedState,
                direction,
                random
        );
    }
}
