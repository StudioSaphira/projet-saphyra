package net.saphyra.common.execution.api.task;

import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.saphyra.common.communication.servicediscovery.ServiceDirectory;
import net.saphyra.common.execution.lifecycle.ServerLifecycle;
import net.saphyra.common.execution.thread.ThreadManager;

/** Owns one worker manager per logical server and a separate task scope per loaded level. */
public final class ServerTasks {
    private static final Map<MinecraftServer, ServerTasks> SESSIONS = new ConcurrentHashMap<>();
    private final Map<ServerLevel, TaskScheduler> levels = new IdentityHashMap<>();
    private List<TaskScheduler> loaded = List.of();
    private final SchedulingPolicy policy;
    private final ThreadManager workers;
    private final TaskScheduler global;

    private ServerTasks(MinecraftServer server) {
        policy = ServiceDirectory.shared().find(SchedulingPolicy.KEY, SchedulingPolicy.class)
                .orElseGet(() -> new SchedulingPolicy() {});
        workers = ThreadManager.create();
        try {
            global = createScope(server);
        } catch (RuntimeException | Error failure) {
            workers.close();
            throw failure;
        }
    }

    private TaskScheduler createScope(MinecraftServer server) {
        return new TaskScheduler(workers, server::isSameThread, System::nanoTime, policy);
    }

    /** Loader bootstrap hook. Install once before any server starts. */
    public static void install() {
        var id = Identifier.fromNamespaceAndPath("saphyra", "server_tasks");
        ServerLifecycle.STARTING.subscribe(id, server -> SESSIONS.computeIfAbsent(server, ServerTasks::new));
        ServerLifecycle.LEVEL_LOAD.subscribe(id, level -> {
            var server = level.getServer();
            var session = session(server);
            session.levels.computeIfAbsent(level, key -> session.createScope(server));
            session.loaded = List.copyOf(session.levels.values());
        });
        ServerLifecycle.LEVEL_UNLOAD.subscribe(id, level -> {
            var session = SESSIONS.get(level.getServer());
            if (session == null) return;
            var scope = session.levels.remove(level);
            session.loaded = List.copyOf(session.levels.values());
            if (scope != null) scope.shutdown();
        });
        ServerLifecycle.END_TICK.subscribe(id, server -> {
            var session = SESSIONS.get(server);
            if (session == null) return;
            var dimensions = session.loaded;
            session.global.prepareTick();
            for (var scope : dimensions) scope.prepareTick();
            session.global.dispatchTick();
            for (var scope : dimensions) scope.dispatchTick();
        });
        ServerLifecycle.STOPPING.subscribe(id, ServerTasks::stop);
        ServerLifecycle.STOPPED.subscribe(id, ServerTasks::stop);
    }

    private static void stop(MinecraftServer server) {
        var session = SESSIONS.remove(server);
        if (session == null) return;
        try {
            session.global.shutdown();
            session.levels.values().forEach(TaskScheduler::shutdown);
            session.levels.clear();
        } finally {
            session.workers.close();
        }
    }

    private static ServerTasks session(MinecraftServer server) {
        ThreadManager.requireServer(server);
        var session = SESSIONS.get(server);
        if (session == null) throw new IllegalStateException("Server task session is inactive");
        return session;
    }

    /** Looks up a live, server-owned scope on the server thread, normally from STARTED onwards. */
    public static TaskScheduler forServer(MinecraftServer server) {
        return session(server).global;
    }

    /** Looks up a loaded dimension by instance. A reloaded dimension receives a fresh scope. */
    public static TaskScheduler forLevel(ServerLevel level) {
        var scope = session(level.getServer()).levels.get(level);
        if (scope == null) throw new IllegalStateException("Level task scope is inactive");
        return scope;
    }

    /** Borrows the shared manager on the server thread. Its lifetime belongs to Saphyra. */
    public static ThreadManager workers(MinecraftServer server) {
        return session(server).workers;
    }
}
