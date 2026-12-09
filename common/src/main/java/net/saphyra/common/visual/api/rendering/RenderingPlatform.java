package net.saphyra.common.visual.api.rendering;

import java.util.function.Function;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.renderer.block.dispatch.BlockStateModel;
import net.minecraft.client.resources.model.sprite.Material;
import net.minecraft.client.resources.model.ModelBaker;
import net.minecraft.client.renderer.block.dispatch.ModelState;
import net.minecraft.resources.Identifier;

/** Client-only rendering contract. Never resolve this service from a dedicated server. */
public interface RenderingPlatform {

    /** Converts one generic face into the active renderer's native representation. */
    void renderFace(FaceRenderData data, FaceRenderTarget target);

    /** Bakes a base model with the loader's sprite-aware baking API. */
    BlockStateModel bakeModel(ModelBaker baker, Identifier id, ModelState state,
                         Function<Material, TextureAtlasSprite> sprites);
}
