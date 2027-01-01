package net.saphyra.common.visual.api.model.client;

import com.mojang.blaze3d.vertex.PoseStack;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.function.Function;
import net.minecraft.client.renderer.block.dispatch.BlockStateModel;
import net.minecraft.client.renderer.block.dispatch.BlockStateModelPart;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.resources.Identifier;
import net.minecraft.util.RandomSource;
import net.saphyra.common.visual.api.rendering.ModelParts;
import net.saphyra.common.visual.api.rendering.client.RenderContext;
import net.saphyra.common.visual.api.rendering.client.Visoria;

/** Ordered, immutable composition for a single resource generation. Keep all parts in client state. */
public record ModelAssembly(List<Part> parts) {
    /** One named baked model and its base transform relative to the assembly origin. */
    public record Part(Identifier id, BlockStateModel model, ModelTransform transform) {
        public Part {
            Objects.requireNonNull(id);
            Objects.requireNonNull(model);
            Objects.requireNonNull(transform);
        }
    }

    /** Visits a borrowed pose while its part transform is active. */
    @FunctionalInterface
    public interface Visitor {
        void accept(Identifier id, BlockStateModel model, PoseStack poses);
    }

    public ModelAssembly {
        parts = List.copyOf(parts);
        var names = new HashSet<Identifier>();
        for (Part part : parts) {
            if (!names.add(part.id())) throw new IllegalArgumentException("Duplicate model part: " + part.id());
        }
    }

    /** Builds a flat assembly in submission order. Nested assemblies can be visited inside a visitor. */
    public static ModelAssembly of(Part... parts) {
        return new ModelAssembly(List.of(parts));
    }

    /** Traverses the base pose of each part. Every callback has its own pose frame. */
    public void visit(PoseStack poses, Visitor visitor) {
        for (Part part : parts) {
            poses.pushPose();
            try {
                part.transform().apply(poses);
                visitor.accept(part.id(), part.model(), poses);
            } finally {
                poses.popPose();
            }
        }
    }

    /**
     * Extracts native model parts once per visual state and seed, retaining their baked materials.
     * Each part gets a stable random source independent of the order of its siblings.
     */
    public Prepared prepare(long seed) {
        return prepare(seed, Visoria.resources().generation());
    }

    Prepared prepare(long seed, long generation) {
        var extracted = new ArrayList<PreparedPart>(parts.size());
        for (Part part : parts) {
            var random = RandomSource.create(seed ^ part.id().hashCode());
            var geometry = ModelParts.collect(part.model(), random);
            if (!geometry.isEmpty()) {
                extracted.add(new PreparedPart(part.id(), part.transform(), List.copyOf(geometry)));
            }
        }
        return new Prepared(List.copyOf(extracted), generation);
    }

    private record PreparedPart(Identifier id, ModelTransform base, List<BlockStateModelPart> geometry) {}

    /** Frame-independent geometry. Discard this snapshot when the underlying models or seed change. */
    public static final class Prepared {
        private final List<PreparedPart> extracted;

        private final long generation;

        private Prepared(List<PreparedPart> extracted, long generation) {
            this.extracted = extracted;
            this.generation = generation;
        }

        /** Compare with Visoria.resources().generation() before retaining a prepared model across frames. */
        public boolean isCurrent(long currentGeneration) {
            return generation == currentGeneration;
        }

        /**
         * Submits via Minecraft's collector. Optional per-part poses are local offsets after the base pose.
         * Returns false and skips stale geometry after a reload. Resolve the new models and prepare again.
         * Select a native block sheet per part and provide the tint values required by its baked geometry.
         */
        public boolean submit(RenderContext context, Map<Identifier, ModelTransform> offsets,
                           Function<Identifier, RenderType> layers, Function<Identifier, int[]> tints,
                           int outlineColor) {
            if (!isCurrent(context.resources().generation())) return false;
            for (var part : extracted) {
                context.scoped(() -> {
                    var poses = context.poses();
                    part.base().apply(poses);
                    var offset = offsets.get(part.id());
                    if (offset != null) offset.apply(poses);
                    var layer = Objects.requireNonNull(layers.apply(part.id()), "Missing render layer");
                    int[] colors = Objects.requireNonNull(tints.apply(part.id()), "Missing tint array");
                    context.nodes().submitBlockModel(poses, layer, part.geometry(), colors.clone(),
                            context.light(), context.overlay(), outlineColor);
                });
            }
            return true;
        }
    }
}
