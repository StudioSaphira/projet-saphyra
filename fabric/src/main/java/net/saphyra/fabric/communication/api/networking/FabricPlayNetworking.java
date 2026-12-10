package net.saphyra.fabric.communication.api.networking;

import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.saphyra.common.communication.api.networking.ClientboundMessage;
import net.saphyra.common.communication.api.networking.PlayNetworking;
import net.saphyra.common.communication.api.networking.ServerboundMessage;

import java.util.ArrayList;
import java.util.List;

/** Registers play schemas on both sides, keeping the client receivers in the client entry point. */
public final class FabricPlayNetworking implements PlayNetworking {
    private final List<ClientboundMessage<?>> clientbound = new ArrayList<>();
    private boolean clientReceiversInstalled;

    @Override
    public <T extends CustomPacketPayload> void register(ServerboundMessage<T> message) {
        PayloadTypeRegistry.serverboundPlay().register(message.type(), message.codec());
        if (!ServerPlayNetworking.registerGlobalReceiver(message.type(),
                (payload, context) -> message.receive(context.player(), payload))) {
            throw new IllegalStateException("Server receiver already registered: " + message.type().id());
        }
    }

    @Override
    public synchronized <T extends CustomPacketPayload> void register(ClientboundMessage<T> message) {
        if (clientReceiversInstalled) {
            throw new IllegalStateException("Register payload schemas during common initialization: " + message.type().id());
        }
        PayloadTypeRegistry.clientboundPlay().register(message.type(), message.codec());
        clientbound.add(message);
    }

    /** Called once on physical clients after common entry points have declared the schemas. */
    public synchronized List<ClientboundMessage<?>> takeClientReceivers() {
        clientReceiversInstalled = true;
        List<ClientboundMessage<?>> snapshot = List.copyOf(clientbound);
        clientbound.clear();
        return snapshot;
    }

    @Override
    public boolean canSend(ServerPlayer player, CustomPacketPayload.Type<?> type) {
        return ServerPlayNetworking.canSend(player, type);
    }
}
