package net.saphyra.common.core.api.event;

import net.minecraft.resources.Identifier;

/**
 * Publisher for one typed notification. Keep this object private and expose {@link #event()}
 * to subscribers. Publications run on the calling thread. Concurrent publishers may invoke
 * the same subscriber concurrently.
 *
 * @param <T> notification payload
 */
public final class EventSource<T> {
    private final Event<T> event;

    /** Creates an independent source under the publishing mod's identifier. */
    public EventSource(Identifier id) {
        event = new Event<>(id);
    }

    /** Returns the stable subscription view for this source. */
    public Event<T> event() {
        return event;
    }

    /**
     * Dispatches a non-null payload to the current snapshot of listeners in order.
     * A callback exception propagates to the publisher and ends this dispatch.
     */
    public void publish(T value) {
        event.publish(value);
    }
}
