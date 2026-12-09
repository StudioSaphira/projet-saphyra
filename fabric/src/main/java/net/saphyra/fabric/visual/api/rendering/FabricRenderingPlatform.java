package net.saphyra.fabric.visual.api.rendering;

import java.util.function.Function;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.resources.model.ModelBaker;
import net.minecraft.client.resources.model.sprite.Material;
import net.minecraft.client.renderer.block.dispatch.ModelState;
import net.minecraft.client.renderer.block.dispatch.BlockStateModel;
import net.minecraft.resources.Identifier;
import net.saphyra.common.visual.api.rendering.*;
import net.saphyra.common.visual.api.rendering.RenderingPlatform;

/** Translates Saphyra's rendering contract to the Fabric client API. */
public final class FabricRenderingPlatform implements RenderingPlatform {

    @Override
    public void renderFace(FaceRenderData data, FaceRenderTarget target) {
        if (!(target instanceof FabricFaceTarget destination)) {
            throw new IllegalArgumentException("Fabric rendering requires a FabricFaceTarget");
        }
        if (data.source() == null) {
            FabricFaceEmitter.empty(destination.emitter(), data.face(), data.uv(), data.sprite(), data.tintIndex(),
                    destination.material(), destination.nominalFace());
        } else {
            FabricFaceEmitter.retexture(destination.emitter(), data.face(), data.uv(), data.source(), data.sprite(),
                    data.tintIndex(), destination.material(), destination.nominalFace());
        }
    }

    @Override
    public BlockStateModel bakeModel(ModelBaker baker, Identifier id, ModelState state,
                                Function<Material, TextureAtlasSprite> sprites) {
        return FabricModelBaking.bakeModel(baker, id, state, sprites);
    }
}
