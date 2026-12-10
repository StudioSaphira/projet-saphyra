package net.saphyra.common.communication.api.networking;

import net.minecraft.network.Connection;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import org.junit.jupiter.api.Test;

import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.*;

class PlayMessageTest {
    private record Sample(int value) implements CustomPacketPayload {
        static final Type<Sample> TYPE = new Type<>(Identifier.fromNamespaceAndPath("example", "v1/sample"));
        static final StreamCodec<RegistryFriendlyByteBuf, Sample> CODEC =
                StreamCodec.composite(ByteBufCodecs.VAR_INT, Sample::value, Sample::new);

        @Override
        public Type<Sample> type() {
            return TYPE;
        }
    }

    @Test
    void clientReceiversAreBoundOnceAndReceiveTheOriginatingConnection() {
        var message = new ClientboundMessage<>(Sample.TYPE, Sample.CODEC);
        var connection = new Connection(PacketFlow.CLIENTBOUND);
        var sample = new Sample(7);
        var received = new AtomicReference<Sample>();
        assertThrows(IllegalStateException.class, () -> message.receive(connection, sample));
        message.onClientConnection((origin, value) -> {
            assertSame(connection, origin);
            received.set(value);
        });
        assertThrows(IllegalStateException.class, () -> message.onClient(received::set));
        message.receive(connection, sample);
        assertSame(sample, received.get());
    }

    @Test
    void payloadsRequireAnApplicationNamespaceAndServerAuthorization() {
        var reserved = new CustomPacketPayload.Type<Sample>(Identifier.fromNamespaceAndPath("minecraft", "sample"));
        assertThrows(IllegalArgumentException.class, () -> new ClientboundMessage<>(reserved, Sample.CODEC));
        assertThrows(NullPointerException.class,
                () -> new ServerboundMessage<>(Sample.TYPE, Sample.CODEC, null, (player, value) -> {}));
    }
}
