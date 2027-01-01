package net.saphyra.neoforge.execution.lifecycle;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.level.LevelEvent;
import net.neoforged.neoforge.event.server.ServerAboutToStartEvent;
import net.neoforged.neoforge.event.server.ServerStartedEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.server.ServerStoppingEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.saphyra.common.execution.api.task.ServerTasks;
import net.saphyra.common.execution.lifecycle.internal.LifecycleHooks;

/** Maps game bus events to logical server notifications. */
final class NeoForgeLifecycleBridge {
    private NeoForgeLifecycleBridge() {}

    static void register() {
        ServerTasks.install();
        NeoForge.EVENT_BUS.addListener((ServerTickEvent.Post event) -> LifecycleHooks.END_TICK.publish(event.getServer()));
        var bus = NeoForge.EVENT_BUS;
        bus.addListener((ServerAboutToStartEvent event) -> LifecycleHooks.STARTING.publish(event.getServer()));
        bus.addListener((ServerStartedEvent event) -> LifecycleHooks.STARTED.publish(event.getServer()));
        bus.addListener((ServerStoppingEvent event) -> LifecycleHooks.STOPPING.publish(event.getServer()));
        bus.addListener((ServerStoppedEvent event) -> LifecycleHooks.STOPPED.publish(event.getServer()));
        bus.addListener((PlayerEvent.PlayerLoggedInEvent event) -> {
            if (event.getEntity() instanceof ServerPlayer player) LifecycleHooks.PLAYER_JOIN.publish(player);
        });
        bus.addListener((LevelEvent.Load event) -> {
            if (event.getLevel() instanceof ServerLevel level) LifecycleHooks.LEVEL_LOAD.publish(level);
        });
        bus.addListener((LevelEvent.Unload event) -> {
            if (event.getLevel() instanceof ServerLevel level) LifecycleHooks.LEVEL_UNLOAD.publish(level);
        });
    }
}
