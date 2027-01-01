package net.saphyra.common.visual.api.animation;

import io.netty.buffer.Unpooled;
import io.netty.handler.codec.DecoderException;
import net.minecraft.core.RegistryAccess;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.resources.Identifier;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class AnimationChannelTest {
    private static final Identifier CLIP = Identifier.parse("sample:open");
    private static final Identifier TARGET = Identifier.parse("sample:door/7");

    @Test
    void projectsOnlyForwardAndHonorsPause() {
        var state = new AnimationState(CLIP, 7, 100, 4, 1.5, false);
        assertEquals(4, state.cursorAt(Long.MIN_VALUE));
        assertEquals(7, state.cursorAt(102));
        assertEquals(1e12, state.cursorAt(Long.MAX_VALUE));
        assertEquals(4, new AnimationState(CLIP, 8, 100, 4, 1.5, true).cursorAt(105));
    }

    @Test
    void rejectsInvalidClocksAndIdentifiers() {
        for (double speed : new double[]{0, -1, 65, Double.NaN, Double.POSITIVE_INFINITY}) {
            assertThrows(IllegalArgumentException.class, () -> new AnimationState(CLIP, 0, 0, 0, speed, false));
        }
        assertThrows(IllegalArgumentException.class, () -> new AnimationState(CLIP, -1, 0, 0, 1, false));
        assertThrows(IllegalArgumentException.class, () -> new AnimationState(CLIP, 0, -1, 0, 1, false));
        assertThrows(IllegalArgumentException.class, () -> new AnimationState(CLIP, 0, 0, 2e12, 1, false));
        assertThrows(IllegalArgumentException.class, () -> new AnimationChannel(Identifier.parse("minecraft:bad")));
    }

    @Test
    void validatesReceivedBytesBeforeDispatch() {
        var buffer = new RegistryFriendlyByteBuf(Unpooled.buffer(), RegistryAccess.EMPTY);
        var codec = AnimationChannel.CODEC;
        var update = new AnimationChannel.Update(TARGET, new AnimationState(CLIP, 5, 120, 9.5, 2, true));
        try {
            codec.encode(buffer, update);
            assertEquals(update, codec.decode(buffer));
            assertEquals(0, buffer.readableBytes());

            buffer.readerIndex(0);
            buffer.setDouble(buffer.writerIndex() - 9, Double.NaN);
            assertThrows(IllegalArgumentException.class, () -> codec.decode(buffer));

            buffer.clear();
            buffer.writeUtf("sample:" + "a".repeat(250));
            assertThrows(DecoderException.class, () -> codec.decode(buffer));
        } finally {
            buffer.release();
        }
    }
}
