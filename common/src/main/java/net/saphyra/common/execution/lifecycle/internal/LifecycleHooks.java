package net.saphyra.common.execution.lifecycle.internal;

import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.saphyra.common.core.api.event.EventSource;
import net.saphyra.common.core.api.utilities.ModConstants;

/** Internal publishers used by the loader adapters. Consumers subscribe through ServerLifecycle. */
public final class LifecycleHooks {
    private LifecycleHooks() {}

    public static final EventSource<MinecraftServer> STARTING = source("server_starting");
    public static final EventSource<MinecraftServer> STARTED = source("server_started");
    public static final EventSource<MinecraftServer> END_TICK = source("server_end_tick");
    public static final EventSource<MinecraftServer> STOPPING = source("server_stopping");
    public static final EventSource<MinecraftServer> STOPPED = source("server_stopped");
    public static final EventSource<ServerPlayer> PLAYER_JOIN = source("player_join");
    public static final EventSource<ServerLevel> LEVEL_LOAD = source("level_load");
    public static final EventSource<ServerLevel> LEVEL_UNLOAD = source("level_unload");

    private static <T> EventSource<T> source(String name) {
        return new EventSource<>(Identifier.fromNamespaceAndPath(ModConstants.MOD_ID, name));
    }
}
