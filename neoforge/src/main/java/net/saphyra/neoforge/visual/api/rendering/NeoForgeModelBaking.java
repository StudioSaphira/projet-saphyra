package net.saphyra.neoforge.visual.api.rendering;

import java.util.function.Function;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.renderer.block.dispatch.BlockStateModel;
import net.minecraft.client.resources.model.sprite.Material;
import net.minecraft.client.resources.model.ModelBaker;
import net.minecraft.client.renderer.block.dispatch.ModelState;
import net.minecraft.resources.Identifier;

/** Reusable client rendering utility, independent of consuming mods. */
public final class NeoForgeModelBaking {

    public static BlockStateModel bakeModel(
            ModelBaker baker,
            Identifier modelLocation,
            ModelState modelState,
            Function<Material, TextureAtlasSprite> spriteGetter
    ) {
        return net.saphyra.common.visual.api.rendering.ModelBaking.bake(baker, modelLocation, modelState, spriteGetter);
    }
}
