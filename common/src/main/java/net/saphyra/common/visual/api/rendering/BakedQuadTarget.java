package net.saphyra.common.visual.api.rendering;

import java.util.function.Consumer;
import net.minecraft.client.resources.model.geometry.BakedQuad;

/** Receives baked quads from the NeoForge rendering backend without exposing NeoForge types. */
public record BakedQuadTarget(Consumer<BakedQuad> output) implements FaceRenderTarget {}
