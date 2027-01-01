package net.saphyra.common.execution.lifecycle;

import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.saphyra.common.core.api.event.Event;
import net.saphyra.common.execution.lifecycle.internal.LifecycleHooks;

/**
 * Logical server and world notifications on Fabric and NeoForge. Subscribe during the
 * consuming mod's initialization. The events do not retain a server, level or event history.
 */
public final class ServerLifecycle {
    private ServerLifecycle() {}

    /** Early server startup. Level access belongs in LEVEL_LOAD or STARTED. */
    public static final Event<MinecraftServer> STARTING = LifecycleHooks.STARTING.event();

    /** The server has finished startup and its initial levels are available. */
    public static final Event<MinecraftServer> STARTED = LifecycleHooks.STARTED.event();

    /** End of a logical server tick, on its owning thread. */
    public static final Event<MinecraftServer> END_TICK = LifecycleHooks.END_TICK.event();

    /** Shutdown has begun. Stop scheduling work and release services that need live levels. */
    public static final Event<MinecraftServer> STOPPING = LifecycleHooks.STOPPING.event();

    /** Shutdown has completed. Release any remaining references to this server. */
    public static final Event<MinecraftServer> STOPPED = LifecycleHooks.STOPPED.event();

    /** A player entered play on the logical server thread. Negotiated play payloads can be sent now. */
    public static final Event<ServerPlayer> PLAYER_JOIN = LifecycleHooks.PLAYER_JOIN.event();

    /** A server level is loading. Initialize resources scoped to this level instance. */
    public static final Event<ServerLevel> LEVEL_LOAD = LifecycleHooks.LEVEL_LOAD.event();

    /** A server level is unloading. Release its resources and references. */
    public static final Event<ServerLevel> LEVEL_UNLOAD = LifecycleHooks.LEVEL_UNLOAD.event();
}
