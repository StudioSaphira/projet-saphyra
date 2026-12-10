package net.saphyra.common.communication.api.networking;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;

import java.util.Objects;
import java.util.function.BiConsumer;
import java.util.function.BiPredicate;

/**
 * A play-stage client request. Its codec must bound the size of all variable-length fields.
 * The server calls the validator and handler consecutively on its game thread, using the
 * player authenticated by the connection. The validator must check the actual server state.
 */
public record ServerboundMessage<T extends CustomPacketPayload>(
        CustomPacketPayload.Type<T> type,
        StreamCodec<? super RegistryFriendlyByteBuf, T> codec,
        BiPredicate<ServerPlayer, T> validator,
        BiConsumer<ServerPlayer, T> handler) {

    public ServerboundMessage {
        PlayNetworking.checkType(type);
        Objects.requireNonNull(codec, "codec");
        Objects.requireNonNull(validator, "validator");
        Objects.requireNonNull(handler, "handler");
    }

    /** Dispatches a decoded request on the server thread. Rejected requests have no handler effects. */
    public void receive(ServerPlayer sender, T payload) {
        if (!sender.level().getServer().isSameThread()) {
            throw new IllegalStateException("Serverbound payload handled outside the server thread: " + type.id());
        }
        if (validator.test(sender, payload)) {
            handler.accept(sender, payload);
        }
    }
}
