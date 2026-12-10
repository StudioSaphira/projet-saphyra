package net.saphyra.neoforge.communication.api.networking;

import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.registration.NetworkRegistry;
import net.neoforged.neoforge.network.registration.PayloadRegistrar;
import net.saphyra.common.communication.api.networking.ClientboundMessage;
import net.saphyra.common.communication.api.networking.PlayNetworking;
import net.saphyra.common.communication.api.networking.ServerboundMessage;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

/** Collects schemas from mod constructors and binds them during NeoForge's play registration event. */
public final class NeoForgePlayNetworking implements PlayNetworking {
    private final List<Consumer<PayloadRegistrar>> pending = new ArrayList<>();
    private boolean registered;

    public NeoForgePlayNetworking(IEventBus modBus) {
        modBus.addListener(this::registerPayloads);
    }

    @Override
    public <T extends CustomPacketPayload> void register(ServerboundMessage<T> message) {
        enqueue(registrar -> registrar.playToServer(message.type(), message.codec(),
                (payload, context) -> message.receive((ServerPlayer) context.player(), payload)));
    }

    @Override
    public <T extends CustomPacketPayload> void register(ClientboundMessage<T> message) {
        enqueue(registrar -> registrar.playToClient(message.type(), message.codec(),
                (payload, context) -> message.receive(context.connection(), payload)));
    }

    private synchronized void enqueue(Consumer<PayloadRegistrar> binding) {
        if (registered) throw new IllegalStateException("Payload registration has already finished");
        pending.add(binding);
    }

    private synchronized void registerPayloads(RegisterPayloadHandlersEvent event) {
        registered = true;
        PayloadRegistrar registrar = event.registrar("1").optional();
        pending.forEach(binding -> binding.accept(registrar));
        pending.clear();
    }

    @Override
    public boolean canSend(ServerPlayer player, CustomPacketPayload.Type<?> type) {
        return NetworkRegistry.hasChannel(player.connection, type.id());
    }
}
