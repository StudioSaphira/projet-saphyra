package net.saphyra.common.visual.api.rendering.client;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.renderpearl.api.device.DeviceInfo;
import java.util.Optional;
import java.util.function.Predicate;
import net.saphyra.common.execution.thread.client.ClientThreads;

/** Client entry point for device capabilities and reload-owned resources. */
public final class Visoria {
    private static final RenderResources RESOURCES = new RenderResources(ClientThreads::requireRender);

    private Visoria() {}

    /** Returns the shared owner. Its contents are confined to the render thread. */
    public static RenderResources resources() {
        return RESOURCES;
    }

    /** Queries the live device, allowing an absent device during initialization. */
    public static Optional<DeviceInfo> device() {
        ClientThreads.requireRender();
        return Optional.ofNullable(RenderSystem.tryGetDevice()).map(device -> device.getDeviceInfo());
    }

    /** Chooses a registered pipeline or renderer using a feature test against the current device. */
    public static <T> T select(Predicate<DeviceInfo> supported, T preferred, T fallback) {
        return device().filter(supported).isPresent() ? preferred : fallback;
    }

    /** Loader hook for resource reload application. Releases the previous generation. */
    public static void reload() {
        RESOURCES.reset(false);
    }

    /** Loader shutdown hook. Call before the graphics device is destroyed. */
    public static void shutdown() {
        RESOURCES.reset(true);
    }
}
