package net.saphyra.common.communication.api.permissions;

import java.util.Map;
import java.util.Objects;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.LongAdder;
import java.util.function.BiPredicate;
import java.util.function.Predicate;
import java.util.regex.Pattern;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.permissions.Permission;
import net.minecraft.server.permissions.PermissionSet;
import net.saphyra.common.communication.servicediscovery.ServiceDirectory;
import net.saphyra.common.core.api.utilities.ModNamespace;
import net.saphyra.common.diagnostics.api.debug.DiagnosticResult;
import net.saphyra.common.diagnostics.api.logging.SaphyraLog;
import net.saphyra.common.execution.thread.ThreadManager;

/** One registry per consuming mod. Register during initialization and authorize on the logical server. */
public final class PermissionRegistry {
    private static final Pattern PATH = Pattern.compile("[a-z0-9_-]+(?:[.][a-z0-9_-]+)*");
    private final ModNamespace owner;
    private final Map<String, PermissionNode> nodes = new ConcurrentHashMap<>();
    private final LongAdder failures = new LongAdder();

    /** The first dotted segment is reserved for the mod ID. */
    public PermissionRegistry(ModNamespace owner) {
        this.owner = Objects.requireNonNull(owner);
        if (owner.value().contains(".") || owner.value().equals("minecraft")) {
            throw new IllegalArgumentException("Expected a single mod namespace: " + owner.value());
        }
    }

    /** Uses a constant fallback when the optional provider has no opinion. */
    public PermissionNode register(String path, boolean fallback) {
        return define(path, permissions -> fallback);
    }

    /** Evaluates a native permission against the current source on every fallback. */
    public PermissionNode register(String path, Permission fallback) {
        Objects.requireNonNull(fallback);
        return define(path, permissions -> permissions.hasPermission(fallback));
    }

    private PermissionNode define(String path, Predicate<PermissionSet> fallback) {
        if (!PATH.matcher(path).matches()) throw new IllegalArgumentException("Invalid permission path: " + path);
        var node = new PermissionNode(owner.id(path), fallback);
        if (nodes.putIfAbsent(path, node) != null) {
            throw new IllegalStateException("Duplicate permission: " + node.key());
        }
        return node;
    }

    /** Uses the effective command permissions, including vanilla execution-context changes. */
    public boolean allows(CommandSourceStack source, PermissionNode node) {
        ThreadManager.requireServer(source.getServer());
        requireRegistered(node);
        try {
            var provider = ServiceDirectory.shared().find(PermissionProvider.KEY, PermissionProvider.class);
            var decision = provider.isPresent() ? provider.get().check(source, node) : PermissionProvider.Decision.UNDEFINED;
            return resolve(node, source.permissions(), decision);
        } catch (RuntimeException error) {
            failures.increment();
            if (failures.sum() == 1) {
                SaphyraLog.forMod(owner).error("Authorization failed for {}. Denying access.", node.key(), error);
            }
            return false;
        }
    }

    static boolean resolve(PermissionNode node, PermissionSet permissions, PermissionProvider.Decision decision) {
        return switch (decision) {
            case ALLOW -> true;
            case DENY -> false;
            case UNDEFINED -> node.fallback(permissions);
        };
    }

    /** Checks an authenticated player in their current server context. */
    public boolean allows(ServerPlayer player, PermissionNode node) {
        ThreadManager.requireServer(player.level().getServer());
        return allows(player.createCommandSourceStack(), node);
    }

    /** Brigadier requirement for use with Commands.literal(...).requires(...). */
    public Predicate<CommandSourceStack> requires(PermissionNode node) {
        requireRegistered(node);
        return source -> allows(source, node);
    }

    /** Combines permission and mandatory application checks for a ServerboundMessage validator. */
    public <T> BiPredicate<ServerPlayer, T> guard(PermissionNode node, BiPredicate<ServerPlayer, T> validator) {
        requireRegistered(node);
        Objects.requireNonNull(validator);
        return (player, payload) -> allows(player, node) && validator.test(player, payload);
    }

    private void requireRegistered(PermissionNode node) {
        if (nodes.get(node.id().getPath()) != node) {
            throw new IllegalArgumentException("Foreign permission handle: " + node.key());
        }
    }

    /** Snapshot suitable for Diagnostics.inspect. Ordinary denials are expected outcomes. */
    public DiagnosticResult diagnostics() {
        long count = failures.sum();
        return new DiagnosticResult(count == 0 ? DiagnosticResult.Severity.OK : DiagnosticResult.Severity.ERROR,
                "Registered permissions: " + nodes.size() + ", authorization errors: " + count);
    }
}
