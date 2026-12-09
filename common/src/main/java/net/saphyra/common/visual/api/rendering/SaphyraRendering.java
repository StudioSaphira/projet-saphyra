package net.saphyra.common.visual.api.rendering;

import java.util.function.Function;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.renderer.block.dispatch.BlockStateModel;
import net.minecraft.client.resources.model.sprite.Material;
import net.minecraft.client.resources.model.ModelBaker;
import net.minecraft.client.renderer.block.dispatch.ModelState;
import net.minecraft.resources.Identifier;
import net.saphyra.common.core.api.platform.PlatformServices;

/** Client facade selecting the renderer installed by Saphyra's active loader. */
public final class SaphyraRendering {

    private SaphyraRendering() {}

    public static void renderFace(FaceRenderData data, FaceRenderTarget target) {
        PlatformServices.extension(RenderingPlatform.class).renderFace(data, target);
    }

    public static BlockStateModel bakeModel(ModelBaker baker, Identifier id, ModelState state,
                                       Function<Material, TextureAtlasSprite> sprites) {
        return PlatformServices.extension(RenderingPlatform.class).bakeModel(baker, id, state, sprites);
    }
}
