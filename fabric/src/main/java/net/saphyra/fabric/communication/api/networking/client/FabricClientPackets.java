package net.saphyra.fabric.communication.api.networking.client;

import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.saphyra.common.communication.api.networking.ClientboundMessage;
import net.saphyra.common.communication.api.networking.PlayNetworking;
import net.saphyra.common.communication.api.networking.client.ClientPacketSender;
import net.saphyra.common.core.api.platform.PlatformServices;
import net.saphyra.fabric.communication.api.networking.FabricPlayNetworking;

/** Connects Fabric's client-thread play handlers to registered Saphyra payloads. */
public final class FabricClientPackets {
    private FabricClientPackets() {}

    public static void initialize() {
        FabricPlayNetworking network = (FabricPlayNetworking) PlayNetworking.get();
        network.takeClientReceivers().forEach(FabricClientPackets::register);
        PlatformServices.registerExtension(ClientPacketSender.class, payload -> {
            if (!ClientPlayNetworking.canSend(payload.type())) return false;
            ClientPlayNetworking.send(payload);
            return true;
        });
    }

    private static <T extends CustomPacketPayload> void register(ClientboundMessage<T> message) {
        if (!ClientPlayNetworking.registerGlobalReceiver(message.type(), (payload, context) -> {
            var listener = context.client().getConnection();
            // A queued callback can outlive its play session. Fabric supplies its originating sender.
            if (listener != null && ClientPlayNetworking.getSender() == context.responseSender()) {
                message.receive(listener.getConnection(), payload);
            }
        })) {
            throw new IllegalStateException("Client receiver already registered: " + message.type().id());
        }
    }
}
