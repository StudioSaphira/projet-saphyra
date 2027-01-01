package net.saphyra.fabric.execution.lifecycle;

import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLevelEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.saphyra.common.execution.api.task.ServerTasks;
import net.saphyra.common.execution.lifecycle.internal.LifecycleHooks;

/** Installs the server callbacks during the normal Fabric mod entry point. */
final class FabricLifecycleBridge {
    private FabricLifecycleBridge() {}

    static void register() {
        ServerTasks.install();
        ServerTickEvents.END_SERVER_TICK.register(LifecycleHooks.END_TICK::publish);
        ServerLifecycleEvents.SERVER_STARTING.register(LifecycleHooks.STARTING::publish);
        ServerLifecycleEvents.SERVER_STARTED.register(LifecycleHooks.STARTED::publish);
        ServerLifecycleEvents.SERVER_STOPPING.register(LifecycleHooks.STOPPING::publish);
        ServerLifecycleEvents.SERVER_STOPPED.register(LifecycleHooks.STOPPED::publish);
        ServerPlayConnectionEvents.JOIN.register((connection, sender, server) -> LifecycleHooks.PLAYER_JOIN.publish(connection.player));
        ServerLevelEvents.LOAD.register((server, level) -> LifecycleHooks.LEVEL_LOAD.publish(level));
        ServerLevelEvents.UNLOAD.register((server, level) -> LifecycleHooks.LEVEL_UNLOAD.publish(level));
    }
}
