package net.saphyra.common.visual.api.model.client;

import com.mojang.blaze3d.vertex.PoseStack;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.atomic.AtomicInteger;
import net.minecraft.SharedConstants;
import net.minecraft.client.renderer.block.dispatch.BlockStateModel;
import net.minecraft.client.renderer.block.dispatch.BlockStateModelPart;
import net.minecraft.client.resources.model.sprite.Material;
import net.minecraft.resources.Identifier;
import net.minecraft.server.Bootstrap;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.Blocks;
import org.joml.Vector3f;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class ModelAssemblyTest {
    private static final Identifier BASE = Identifier.fromNamespaceAndPath("sample", "frame");
    private static final Identifier ROTOR = Identifier.fromNamespaceAndPath("sample", "rotor");

    @BeforeAll
    static void bootstrap() {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
    }

    private static final class SampleModel implements BlockStateModel {
        final List<Integer> variants = new ArrayList<>();

        @Override
        public void collectParts(RandomSource random, List<BlockStateModelPart> parts) {
            variants.add(random.nextInt());
        }

        @Override
        public Material.Baked particleMaterial() {
            throw new UnsupportedOperationException();
        }

        @Override
        public int materialFlags() {
            return 0;
        }
    }

    @Test
    void localPosesDoNotLeakBetweenPartsOrAfterFailure() {
        var poses = new PoseStack();
        poses.translate(10, 0, 0);
        var model = new SampleModel();
        var frame = new ModelAssembly.Part(BASE, model, ModelTransform.translation(1, 2, 3));
        var rotor = new ModelAssembly.Part(ROTOR, model, new ModelTransform(0, 0, 0, 0, 0, 90, 2, 1, 1));
        var assembly = ModelAssembly.of(frame, rotor);
        var points = new ArrayList<Vector3f>();
        assembly.visit(poses, (id, value, stack) ->
                points.add(stack.last().pose().transformPosition(new Vector3f(1, 0, 0))));
        assertEquals(new Vector3f(12, 2, 3), points.getFirst());
        assertTrue(points.getLast().equals(new Vector3f(10, 2, 0), 0.0001f));
        assertThrows(IllegalStateException.class, () -> assembly.visit(poses, (id, value, stack) -> {
            throw new IllegalStateException("Test failure");
        }));
        assertEquals(10, poses.last().pose().m30());
        assertTrue(poses.isEmpty());
        assertThrows(IllegalArgumentException.class, () -> ModelAssembly.of(frame, frame));
        assertThrows(IllegalArgumentException.class, () -> ModelTransform.translation(Float.NaN, 0, 0));
        assertThrows(IllegalArgumentException.class, () -> new ModelTransform(0, 0, 0, 0, 0, 0, 0, 1, 1));
    }

    @Test
    void extractionVariantsStayStableAcrossReordering() {
        var model = new SampleModel();
        var frame = new ModelAssembly.Part(BASE, model, ModelTransform.IDENTITY);
        var rotor = new ModelAssembly.Part(ROTOR, model, ModelTransform.IDENTITY);
        var snapshot = ModelAssembly.of(frame, rotor).prepare(27, 8);
        assertTrue(snapshot.isCurrent(8));
        assertFalse(snapshot.isCurrent(9));
        ModelAssembly.of(rotor, frame).prepare(27, 8);
        assertEquals(4, model.variants.size());
        assertEquals(model.variants.get(0), model.variants.get(3));
        assertEquals(model.variants.get(1), model.variants.get(2));
    }

    @Test
    void cacheSeparatesVariantsAndEvictsLeastRecentlyUsed() {
        var stone = Blocks.STONE.defaultBlockState();
        var dirt = Blocks.DIRT.defaultBlockState();
        var loads = new AtomicInteger();
        var cache = new ModelCache(2);
        var model = cache.resolve(stone, BASE, SampleModel::new);
        cache.resolve(stone, ROTOR, SampleModel::new);
        assertSame(model, cache.resolve(stone, BASE, () -> fail("Should be a cache hit")));
        cache.resolve(dirt, BASE, SampleModel::new);
        cache.resolve(stone, ROTOR, () -> {
            loads.incrementAndGet();
            return new SampleModel();
        });
        assertEquals(1, loads.get());
        assertEquals(2, cache.size());
        cache.invalidate(stone);
        assertEquals(1, cache.size());
        CompletableFuture.runAsync(() -> assertThrows(IllegalStateException.class, cache::size)).join();
        cache.close();
        assertTrue(cache.isClosed());
        assertEquals(0, cache.size());
        assertThrows(IllegalStateException.class, () -> cache.resolve(dirt, BASE, SampleModel::new));
    }
}
