package net.saphyra.common.core.api.event;

import java.util.Objects;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.Consumer;
import net.minecraft.resources.Identifier;

/**
 * Subscription view of a synchronous event. Each publication uses a snapshot of listeners
 * in registration order. Listener changes during a callback apply to subsequent publications.
 *
 * @param <T> notification payload
 */
public final class Event<T> {
    private final Identifier id;
    private final CopyOnWriteArrayList<Listener<T>> listeners = new CopyOnWriteArrayList<>();

    Event(Identifier id) {
        this.id = Objects.requireNonNull(id, "id");
    }

    /** Returns the publisher's namespaced identifier. */
    public Identifier id() {
        return id;
    }

    /**
     * Registers a callback under the subscribing mod's identifier.
     *
     * @return an idempotent handle that removes this registration when closed
     * @throws IllegalStateException if this listener identifier is already registered on this event
     */
    public synchronized Subscription subscribe(Identifier listenerId, Consumer<? super T> callback) {
        Objects.requireNonNull(listenerId, "listenerId");
        Objects.requireNonNull(callback, "callback");
        for (var entry : listeners) {
            if (listenerId.equals(entry.id())) {
                throw new IllegalStateException("Duplicate listener " + listenerId + " on event " + id);
            }
        }
        var entry = new Listener<T>(listenerId, callback);
        listeners.add(entry);
        return () -> listeners.removeIf(current -> current == entry);
    }

    void publish(T value) {
        Objects.requireNonNull(value, "value");
        for (var entry : listeners) {
            entry.callback().accept(value);
        }
    }

    private record Listener<T>(Identifier id, Consumer<? super T> callback) {}

    /** A single registration. Closing it twice has the same effect as closing it once. */
    @FunctionalInterface
    public interface Subscription extends AutoCloseable {
        @Override
        void close();
    }
}
