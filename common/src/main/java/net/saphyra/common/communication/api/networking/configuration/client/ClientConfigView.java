package net.saphyra.common.communication.api.networking.configuration.client;

import java.util.Map;
import java.util.Optional;
import java.util.WeakHashMap;
import net.minecraft.client.Minecraft;
import net.minecraft.network.Connection;
import net.saphyra.common.communication.api.networking.configuration.ConfigurationChannel;

/** Client-thread view of the latest settings received on each connection. Values must be immutable DTOs. */
public final class ClientConfigView<T> {
    private final Map<Connection, T> snapshots = new WeakHashMap<>();

    ClientConfigView() {}

    /** Binds one receiver. Call once from the physical client initializer, before joining a server. */
    public static <T> ClientConfigView<T> bind(ConfigurationChannel<T> channel) {
        var view = new ClientConfigView<T>();
        channel.onClient(view::accept);
        return view;
    }

    void accept(Connection connection, T value) {
        snapshots.put(connection, value);
    }

    Optional<T> forConnection(Connection connection) {
        return Optional.ofNullable(snapshots.get(connection));
    }

    /**
     * Reads the current play connection's snapshot on the Minecraft client thread. Returns empty
     * when disconnected, before the first snapshot, or when the server does not support the channel.
     */
    public Optional<T> current() {
        var client = Minecraft.getInstance();
        if (!client.isSameThread()) throw new IllegalStateException("Configuration view requires the client thread");
        var listener = client.getConnection();
        return listener == null ? Optional.empty() : forConnection(listener.getConnection());
    }
}
