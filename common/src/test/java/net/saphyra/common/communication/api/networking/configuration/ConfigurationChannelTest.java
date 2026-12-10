package net.saphyra.common.communication.api.networking.configuration;

import com.mojang.serialization.Codec;
import io.netty.buffer.Unpooled;
import io.netty.handler.codec.DecoderException;
import io.netty.handler.codec.EncoderException;
import net.minecraft.core.RegistryAccess;
import net.minecraft.network.RegistryFriendlyByteBuf;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class ConfigurationChannelTest {
    @Test
    void snapshotRoundTripsAndChecksSchemaOnEncodeAndDecode() {
        var limited = ConfigurationChannel.wireCodec(Codec.intRange(1, 16));
        var loose = ConfigurationChannel.wireCodec(Codec.INT);
        var buffer = new RegistryFriendlyByteBuf(Unpooled.buffer(), RegistryAccess.EMPTY);
        try {
            limited.encode(buffer, 12);
            assertEquals(12, limited.decode(buffer));
            assertEquals(0, buffer.readableBytes());
            assertThrows(EncoderException.class, () -> limited.encode(buffer, 32));
            buffer.clear();
            loose.encode(buffer, 32);
            assertThrows(DecoderException.class, () -> limited.decode(buffer));
        } finally {
            buffer.release();
        }
    }

    @Test
    void refusesOversizedInputBeforeReadingTheBody() {
        var codec = ConfigurationChannel.wireCodec(Codec.STRING);
        var buffer = new RegistryFriendlyByteBuf(Unpooled.buffer(), RegistryAccess.EMPTY);
        try {
            buffer.writeVarInt(ConfigurationChannel.MAX_BYTES + 1);
            assertThrows(DecoderException.class, () -> codec.decode(buffer));
        } finally {
            buffer.release();
        }
    }
}
