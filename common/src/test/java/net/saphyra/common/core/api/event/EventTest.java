package net.saphyra.common.core.api.event;

import static org.junit.jupiter.api.Assertions.*;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.function.Consumer;
import net.minecraft.resources.Identifier;
import org.junit.jupiter.api.Test;

class EventTest {
    private static final Identifier SOURCE = Identifier.fromNamespaceAndPath("example", "balance_changed");
    private static final Identifier FIRST = Identifier.fromNamespaceAndPath("example", "first");
    private static final Identifier SECOND = Identifier.fromNamespaceAndPath("example", "second");
    private final EventSource<String> source = new EventSource<>(SOURCE);

    @Test
    void keepsCurrentPublicationStableWhenListenersChange() {
        var received = new ArrayList<String>();
        Event.Subscription[] subscriptions = new Event.Subscription[2];
        subscriptions[0] = source.event().subscribe(FIRST, value -> {
            received.add("first/" + value);
            subscriptions[0].close();
            subscriptions[1].close();
            source.event().subscribe(SECOND, next -> received.add("replacement/" + next));
        });
        subscriptions[1] = source.event().subscribe(SECOND, value -> received.add("second/" + value));

        source.publish("one");
        source.publish("two");

        assertEquals(List.of("first/one", "second/one", "replacement/two"), received);
    }

    @Test
    void staleHandleCannotCloseReplacementEvenIfCallbackAndIdAreReused() {
        var values = new ArrayList<String>();
        Consumer<String> callback = values::add;
        var old = source.event().subscribe(FIRST, callback);
        assertThrows(IllegalStateException.class, () -> source.event().subscribe(FIRST, callback));
        old.close();
        var replacement = source.event().subscribe(FIRST, callback);
        old.close();
        source.publish("live");
        replacement.close();
        source.publish("closed");
        assertEquals(List.of("live"), values);
    }

    @Test
    void duplicateIdsAreLocalToEachSourceAndFailuresPropagate() {
        var other = new EventSource<String>(Identifier.fromNamespaceAndPath("example", "other"));
        var received = new ArrayList<String>();
        var failure = new IllegalStateException("Listener failed");
        source.event().subscribe(FIRST, value -> { throw failure; });
        source.event().subscribe(SECOND, received::add);
        other.event().subscribe(FIRST, received::add);
        assertSame(failure, assertThrows(IllegalStateException.class, () -> source.publish("failed")));
        other.publish("independent");
        assertEquals(List.of("independent"), received);
        assertEquals(SOURCE, source.event().id());
    }

    @Test
    void concurrentSubscriptionsCannotClaimTheSameId() throws Exception {
        var start = new CountDownLatch(1);
        try (var pool = Executors.newFixedThreadPool(2)) {
            java.util.concurrent.Callable<Boolean> register = () -> {
                start.await();
                try {
                    source.event().subscribe(FIRST, value -> {});
                    return true;
                } catch (IllegalStateException expected) {
                    return false;
                }
            };
            var a = pool.submit(register);
            var b = pool.submit(register);
            start.countDown();
            assertNotEquals(a.get(5, TimeUnit.SECONDS), b.get(5, TimeUnit.SECONDS));
        }
    }
}
