package net.saphyra.common.visual.api.rendering.lighting.client;

import java.util.List;
import net.saphyra.common.visual.api.rendering.lighting.GridLight;

/** Immutable input arrays owned by the client snapshot cache and read by the propagation worker. */
public record LightSectionSnapshot(LightSectionKey key, byte[] opacity, List<GridLight> sources) {}
