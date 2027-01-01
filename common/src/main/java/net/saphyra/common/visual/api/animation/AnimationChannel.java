package net.saphyra.common.visual.api.animation;

import java.util.Objects;
import java.util.function.BiConsumer;
import net.minecraft.network.Connection;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.saphyra.common.communication.api.networking.ClientboundMessage;
import net.saphyra.common.communication.api.networking.PlayNetworking;

/** Optional, server-to-client playback snapshots. Share one channel per mod protocol on both sides. */
public final class AnimationChannel {
    /** The caller resolves the mod-qualified target in the current world and connection. */
    public record Update(Identifier target, AnimationState state) {
        public Update {
            AnimationState.checkId(target);
            Objects.requireNonNull(state, "state");
        }
    }

    private record Packet(CustomPacketPayload.Type<Packet> type, Update update) implements CustomPacketPayload {}

    static final StreamCodec<RegistryFriendlyByteBuf, Update> CODEC = StreamCodec.of((buffer, update) -> {
        AnimationState state = update.state();
        buffer.writeUtf(update.target().toString(), AnimationState.MAX_ID_LENGTH);
        buffer.writeUtf(state.clip().toString(), AnimationState.MAX_ID_LENGTH);
        buffer.writeLong(state.revision());
        buffer.writeLong(state.serverTick());
        buffer.writeDouble(state.cursor());
        buffer.writeDouble(state.speed());
        buffer.writeBoolean(state.paused());
    }, buffer -> {
        Identifier target = Identifier.parse(buffer.readUtf(AnimationState.MAX_ID_LENGTH));
        Identifier clip = Identifier.parse(buffer.readUtf(AnimationState.MAX_ID_LENGTH));
        long revision = buffer.readLong();
        long tick = buffer.readLong();
        double cursor = buffer.readDouble();
        double speed = buffer.readDouble();
        int paused = buffer.readUnsignedByte();
        if (paused > 1) throw new IllegalArgumentException("Invalid animation pause flag");
        return new Update(target, new AnimationState(clip, revision, tick, cursor, speed, paused == 1));
    });

    private final CustomPacketPayload.Type<Packet> type;
    private final ClientboundMessage<Packet> message;

    /** Declares a play channel under the caller's mod namespace. */
    public AnimationChannel(Identifier id) {
        AnimationState.checkId(id);
        type = new CustomPacketPayload.Type<>(id);
        message = new ClientboundMessage<>(type, CODEC.map(update -> new Packet(type, update), Packet::update));
    }

    /** Register once at common initialization on both physical sides. */
    public void register() {
        PlayNetworking.get().register(message);
    }

    /**
     * Send on the server thread when tracking starts or playback changes.
     * The caller selects authorized recipients. Returns false for unsupported peers.
     */
    public boolean send(ServerPlayer player, Identifier target, AnimationState state) {
        return PlayNetworking.get().sendToPlayer(player, new Packet(type, new Update(target, state)));
    }

    /**
     * Bind once during physical client initialization. Resolve only known targets and clips
     * on the client thread. Discard stale revisions and reset tracking on world changes.
     */
    public void onClient(BiConsumer<Connection, Update> receiver) {
        Objects.requireNonNull(receiver, "receiver");
        message.onClientConnection((connection, packet) -> receiver.accept(connection, packet.update()));
    }
}
