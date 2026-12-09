package net.saphyra.neoforge.visual.api.rendering;

import java.util.function.Function;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.resources.model.ModelBaker;
import net.minecraft.client.resources.model.sprite.Material;
import net.minecraft.client.renderer.block.dispatch.ModelState;
import net.minecraft.client.renderer.block.dispatch.BlockStateModel;
import net.minecraft.resources.Identifier;
import net.saphyra.common.visual.api.rendering.*;
import net.saphyra.common.visual.api.rendering.RenderingPlatform;

/** Translates Saphyra's rendering contract to the NeoForge client API. */
public final class NeoForgeRenderingPlatform implements RenderingPlatform {

    @Override
    public void renderFace(FaceRenderData data, FaceRenderTarget target) {
        if (!(target instanceof BakedQuadTarget destination)) {
            throw new IllegalArgumentException("NeoForge rendering requires a BakedQuadTarget");
        }
        destination.output().accept(NeoForgeFaceBaker.bake(data.face(), data.uv(), data.sprite(),
                data.source(), data.tintIndex()));
    }

    @Override
    public BlockStateModel bakeModel(ModelBaker baker, Identifier id, ModelState state,
                                Function<Material, TextureAtlasSprite> sprites) {
        return NeoForgeModelBaking.bakeModel(baker, id, state, sprites);
    }
}
