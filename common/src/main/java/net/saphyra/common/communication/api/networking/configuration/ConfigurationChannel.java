package net.saphyra.common.communication.api.networking.configuration;

import com.mojang.serialization.Codec;
import java.util.Objects;
import java.util.function.BiConsumer;
import net.minecraft.nbt.NbtAccounter;
import net.minecraft.network.Connection;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.saphyra.common.communication.api.networking.ClientboundMessage;
import net.saphyra.common.communication.api.networking.PlayNetworking;

/** An optional server-to-client play channel for a small immutable projection of server-owned settings. */
public final class ConfigurationChannel<T> {
    static final int MAX_BYTES = 64 * 1024;
    private static final long NBT_QUOTA = 512 * 1024;

    private record Snapshot<T>(CustomPacketPayload.Type<Snapshot<T>> type, T value) implements CustomPacketPayload {}

    private final CustomPacketPayload.Type<Snapshot<T>> type;
    private final ClientboundMessage<Snapshot<T>> message;

    /** Binds a namespaced wire ID to the same validated snapshot schema on both peers. */
    public ConfigurationChannel(Identifier id, Codec<T> schema) {
        this.type = new CustomPacketPayload.Type<>(id);
        this.message = new ClientboundMessage<>(type, wireCodec(schema)
                .map(value -> new Snapshot<>(type, value), Snapshot::value));
    }

    static <T> StreamCodec<RegistryFriendlyByteBuf, T> wireCodec(Codec<T> schema) {
        return ByteBufCodecs.fromCodecWithRegistries(Objects.requireNonNull(schema, "schema"),
                () -> NbtAccounter.create(NBT_QUOTA)).apply(ByteBufCodecs.registryFriendlyLengthPrefixed(MAX_BYTES));
    }

    /** Registers the payload on both physical sides during common mod initialization. Call once. */
    public void register() {
        PlayNetworking.get().register(message);
    }

    /**
     * Sends one immutable snapshot on the server thread. Use after play negotiation and after
     * an authoritative reload. Returns false if the peer did not advertise this channel.
     */
    public boolean send(ServerPlayer player, T value) {
        return PlayNetworking.get().sendToPlayer(player,
                new Snapshot<>(type, Objects.requireNonNull(value, "value")));
    }

    /**
     * Installs one client-thread receiver during physical client initialization. The first
     * argument identifies the transport that delivered the snapshot. ClientConfigView supplies
     * an implementation scoped to the current connection.
     */
    public void onClient(BiConsumer<Connection, T> receiver) {
        Objects.requireNonNull(receiver, "receiver");
        message.onClientConnection((connection, snapshot) -> receiver.accept(connection, snapshot.value()));
    }
}
