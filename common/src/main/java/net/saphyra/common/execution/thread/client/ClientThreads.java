package net.saphyra.common.execution.thread.client;

import com.mojang.blaze3d.systems.RenderSystem;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.RejectedExecutionException;
import net.minecraft.client.Minecraft;
import net.saphyra.common.execution.thread.ThreadManager;

/** Physical-client dispatch. Keep references in client entrypoints and client classes only. */
public final class ClientThreads {
    private ClientThreads() {}

    /** Verifies the physical client's main thread. */
    public static void requireClient() {
        if (!Minecraft.getInstance().isSameThread()) throw new IllegalStateException("Expected the client thread");
    }

    /** Verifies Blaze3D's render thread. A valid render pass is still required for drawing. */
    public static void requireRender() {
        if (!RenderSystem.isOnRenderThread()) throw new IllegalStateException("Expected the render thread");
    }

    /** Submits a client continuation. Runs inline if the native executor permits it. */
    public static CompletableFuture<Void> onClient(ThreadManager manager, Runnable action) {
        Minecraft client = Minecraft.getInstance();
        return manager.dispatchGame(client, () -> {
            requireClient();
            if (!client.isRunning()) throw new RejectedExecutionException("Client stopped");
            action.run();
        });
    }
}
