package net.saphyra.common.communication.api.networking.client;

import net.minecraft.client.Minecraft;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.saphyra.common.core.api.platform.PlatformServices;

/** Physical-client transport for requests sent during play. */
@FunctionalInterface
public interface ClientPacketSender {

    /** Sends a client request on the client thread. Returns false when disconnected or unsupported. */
    static boolean send(CustomPacketPayload payload) {
        Minecraft client = Minecraft.getInstance();
        if (!client.isSameThread()) {
            throw new IllegalStateException("Payload send outside the client thread");
        }
        return client.getConnection() != null
                && PlatformServices.extension(ClientPacketSender.class).sendIfSupported(payload);
    }

    /** Loader hook for a connected client. */
    boolean sendIfSupported(CustomPacketPayload payload);
}
