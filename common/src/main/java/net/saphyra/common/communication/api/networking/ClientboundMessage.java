package net.saphyra.common.communication.api.networking;

import net.minecraft.network.Connection;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

import java.util.Objects;
import java.util.function.BiConsumer;
import java.util.function.Consumer;

/**
 * A server-to-client play payload. Declare and register the schema on both physical sides.
 * Attach the client implementation from the mod's client initializer before connecting.
 */
public final class ClientboundMessage<T extends CustomPacketPayload> {
    private final CustomPacketPayload.Type<T> type;
    private final StreamCodec<? super RegistryFriendlyByteBuf, T> codec;
    private volatile BiConsumer<Connection, T> receiver;

    public ClientboundMessage(CustomPacketPayload.Type<T> type, StreamCodec<? super RegistryFriendlyByteBuf, T> codec) {
        PlayNetworking.checkType(type);
        this.type = type;
        this.codec = Objects.requireNonNull(codec, "codec");
    }

    /** Returns the namespaced wire type used by both peers. */
    public CustomPacketPayload.Type<T> type() {
        return type;
    }

    /** Returns the codec shared between the encoder and decoder. */
    public StreamCodec<? super RegistryFriendlyByteBuf, T> codec() {
        return codec;
    }

    /** Installs one client-thread receiver. Keep references to client classes inside the client initializer. */
    public void onClient(Consumer<T> handler) {
        Objects.requireNonNull(handler, "handler");
        onClientConnection((connection, payload) -> handler.accept(payload));
    }

    /** Binds a client-thread receiver scoped to the exact connection that received the packet. */
    public synchronized void onClientConnection(BiConsumer<Connection, T> handler) {
        Objects.requireNonNull(handler, "handler");
        if (receiver != null) {
            throw new IllegalStateException("Client receiver already bound: " + type.id());
        }
        receiver = handler;
    }

    /** Loader hook for a decoded payload on the client thread. */
    public void receive(Connection connection, T payload) {
        BiConsumer<Connection, T> handler = receiver;
        if (handler == null) {
            throw new IllegalStateException("Missing client receiver: " + type.id());
        }
        handler.accept(connection, payload);
    }
}
