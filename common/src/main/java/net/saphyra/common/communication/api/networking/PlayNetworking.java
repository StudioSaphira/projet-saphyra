package net.saphyra.common.communication.api.networking;

import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.saphyra.common.core.api.platform.PlatformServices;

import java.util.Objects;

/** Optional, namespaced, play-stage payload channels for the active loader. */
public interface PlayNetworking {

    /** Accesses the transport from a mod initializer or an active game session. */
    static PlayNetworking get() {
        return PlatformServices.extension(PlayNetworking.class);
    }

    /** Declares a bounded request and its server-side authorization rule during common mod initialization. */
    <T extends CustomPacketPayload> void register(ServerboundMessage<T> message);

    /** Declares a bounded server-to-client schema during common mod initialization. */
    <T extends CustomPacketPayload> void register(ClientboundMessage<T> message);

    /** Queries the live connection on the server thread. */
    boolean canSend(ServerPlayer player, CustomPacketPayload.Type<?> type);

    /** Sends on the server thread. Returns false if the peer did not advertise this payload. */
    default boolean sendToPlayer(ServerPlayer player, CustomPacketPayload payload) {
        if (!player.level().getServer().isSameThread()) {
            throw new IllegalStateException("Payload send outside the server thread");
        }
        if (!canSend(player, payload.type())) return false;
        PlatformServices.get().sendToPlayer(player, payload);
        return true;
    }

    /** Verifies that an application payload uses a mod namespace. */
    static void checkType(CustomPacketPayload.Type<?> type) {
        if (Objects.requireNonNull(type, "type").id().getNamespace().equals("minecraft")) {
            throw new IllegalArgumentException("Use a mod namespace for payload " + type.id());
        }
    }
}
