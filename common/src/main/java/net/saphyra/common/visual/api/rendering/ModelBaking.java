package net.saphyra.common.visual.api.rendering;

import java.util.HashSet;
import java.util.Set;
import java.util.function.Function;
import net.minecraft.client.renderer.block.dispatch.BlockStateModel;
import net.minecraft.client.renderer.block.dispatch.ModelState;
import net.minecraft.client.renderer.block.dispatch.SingleVariant;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.resources.model.ModelBaker;
import net.minecraft.client.resources.model.ResolvedModel;
import net.minecraft.client.resources.model.SimpleModelWrapper;
import net.minecraft.client.resources.model.sprite.Material;
import net.minecraft.client.resources.model.sprite.TextureSlots;
import net.minecraft.resources.Identifier;

/** Bakes a model with the caller's sprite substitutions, including inherited texture slots. */
public final class ModelBaking {
    private ModelBaking() {}

    public static BlockStateModel bake(ModelBaker baker, Identifier id, ModelState state,
                                       Function<Material, TextureAtlasSprite> sprites) {
        ResolvedModel model = baker.getModel(id);
        TextureSlots original = model.getTopTextureSlots();
        var replacements = new TextureSlots.Data.Builder();
        Set<String> visited = new HashSet<>();
        for (ResolvedModel parent = model; parent != null; parent = parent.parent()) {
            for (String name : parent.wrapped().textureSlots().values().keySet()) {
                Material material = original.getMaterial(name);
                if (material == null || !visited.add(name)) continue;
                TextureAtlasSprite sprite = sprites.apply(material);
                replacements.addTexture(name, new Material(sprite.contents().name(), material.forceTranslucent()));
            }
        }
        var textures = new TextureSlots.Resolver().addLast(replacements.build()).resolve(model);
        var geometry = model.getTopGeometry().bake(textures, baker, state, model);
        return new SingleVariant(new SimpleModelWrapper(geometry, model.getTopAmbientOcclusion(),
                model.resolveParticleMaterial(textures, baker)));
    }
}
