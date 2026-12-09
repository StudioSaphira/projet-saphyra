package net.saphyra.fabric.visual.api.rendering;

import net.minecraft.client.renderer.chunk.ChunkSectionLayer;
import net.fabricmc.fabric.api.client.renderer.v1.mesh.QuadEmitter;
import net.minecraft.core.Direction;
import net.saphyra.common.visual.api.rendering.FaceRenderTarget;
import org.jetbrains.annotations.Nullable;

/** Fabric destination retaining the caller's material and culling policy. */
public record FabricFaceTarget(QuadEmitter emitter, ChunkSectionLayer material,
                                @Nullable Direction nominalFace) implements FaceRenderTarget {}
