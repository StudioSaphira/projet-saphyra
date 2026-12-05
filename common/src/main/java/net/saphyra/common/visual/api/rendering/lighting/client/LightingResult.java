package net.saphyra.common.visual.api.rendering.lighting.client;

import net.minecraft.core.BlockPos;

/** Completed light field, associated with the world generation that requested it. */
public record LightingResult(int generation, BlockPos origin, byte[] levels) {}
