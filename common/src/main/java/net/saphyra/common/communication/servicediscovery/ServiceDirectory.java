package net.saphyra.common.communication.servicediscovery;

import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.HashMap;
import net.minecraft.resources.Identifier;

/**
 * Discovers named implementations of shared Java contracts. Use a separate directory for each
 * independent lifetime (for example one server); publish process-lifetime services in shared().
 * Platform backend selection remains the responsibility of PlatformServices.
 */
public final class ServiceDirectory {

    private static final ServiceDirectory SHARED = new ServiceDirectory();
    private final Map<Identifier, Binding> services = new HashMap<>();

    /** Returns the process-lifetime directory visible to mods using this Saphyra installation. */
    public static ServiceDirectory shared() {
        return SHARED;
    }

    /** Publishes once under an owner-qualified identifier. Duplicate publication never replaces a service. */
    public synchronized <T> void publish(Identifier id, Class<T> contract, T service) {
        Objects.requireNonNull(id, "id");
        T checked = contract.cast(Objects.requireNonNull(service, "service"));
        if (services.putIfAbsent(id, new Binding(contract, checked)) != null) {
            throw new IllegalStateException("Service already published: " + id);
        }
    }

    /** Returns empty for an absent provider. A mismatched contract is a programming error. */
    public synchronized <T> Optional<T> find(Identifier id, Class<T> contract) {
        Objects.requireNonNull(contract, "contract");
        Binding binding = services.get(Objects.requireNonNull(id, "id"));
        if (binding == null) return Optional.empty();
        if (!contract.isAssignableFrom(binding.contract())) {
            throw new ClassCastException("Service " + id + " is published as " + binding.contract().getName()
                    + ", requested " + contract.getName());
        }
        return Optional.of(contract.cast(binding.service()));
    }

    /** Withdraws only the exact published instance. Existing references held by callers remain valid. */
    public synchronized boolean withdraw(Identifier id, Object service) {
        Objects.requireNonNull(id, "id");
        Objects.requireNonNull(service, "service");
        Binding binding = services.get(id);
        if (binding == null || binding.service() != service) return false;
        services.remove(id);
        return true;
    }

    private record Binding(Class<?> contract, Object service) {}
}
