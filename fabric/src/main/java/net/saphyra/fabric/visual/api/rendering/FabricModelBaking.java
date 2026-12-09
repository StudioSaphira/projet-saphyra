package net.saphyra.fabric.visual.api.rendering;

import java.util.function.Function;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.renderer.block.dispatch.BlockStateModel;
import net.minecraft.client.resources.model.sprite.Material;
import net.minecraft.client.resources.model.ModelBaker;
import net.minecraft.client.renderer.block.dispatch.ModelState;
import net.minecraft.resources.Identifier;
import org.jetbrains.annotations.NotNull;

/** Reusable client rendering utility, independent of consuming mods. */
public final class FabricModelBaking {

    private FabricModelBaking() {}

    public static @NotNull BlockStateModel bakeModel(
            @NotNull ModelBaker baker,
            @NotNull Identifier modelLocation,
            @NotNull ModelState modelState,
            @NotNull Function<Material, TextureAtlasSprite> spriteGetter
    ) {
        return net.saphyra.common.visual.api.rendering.ModelBaking.bake(baker, modelLocation, modelState, spriteGetter);
    }
}
