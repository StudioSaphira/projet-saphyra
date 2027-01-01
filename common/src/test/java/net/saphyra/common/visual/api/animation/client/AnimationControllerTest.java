package net.saphyra.common.visual.api.animation.client;

import net.minecraft.resources.Identifier;
import net.saphyra.common.visual.api.model.client.ModelTransform;
import net.saphyra.common.visual.api.animation.AnimationState;
import net.saphyra.common.visual.api.animation.client.AnimationClip.*;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class AnimationControllerTest {
    private static final Identifier DOOR = Identifier.parse("sample:door");
    private static final Identifier PANEL = Identifier.parse("sample:panel");
    private static final Identifier END = Identifier.parse("sample:end");
    private final AnimationController player = new AnimationController();

    private static AnimationClip door(Mode mode) {
        var keys = new Keyframes(List.of(new Key(0, ModelTransform.IDENTITY),
                new Key(12, ModelTransform.translation(1, 0, 0))));
        return new AnimationClip(DOOR, 12, mode, Map.of(PANEL, keys),
                List.of(new Marker(12, END), new Marker(6, PANEL)));
    }

    @Test
    void slidingDoorFreezesResumesAndHoldsWithoutReplayingCues() {
        player.play(door(Mode.HOLD_LAST_FRAME), 0);
        player.speed(6);
        assertEquals(.25f, player.pose(.5).get(PANEL).x());
        assertEquals(List.of(PANEL), player.tick());
        player.paused(true);
        assertTrue(player.tick().isEmpty());
        assertEquals(.5f, player.pose(1).get(PANEL).x());
        player.paused(false);
        assertEquals(List.of(END), player.tick());
        assertTrue(player.finished());
        assertTrue(player.tick().isEmpty());
        assertEquals(1f, player.pose(0).get(PANEL).x());
        assertTrue(door(Mode.ONCE).sample(12).isEmpty());
    }

    @Test
    void pingPongTurnsOnlyOnceAndLoopKeepsAllCrossings() {
        player.play(door(Mode.PING_PONG), 0);
        player.speed(24);
        assertEquals(List.of(PANEL, END, PANEL), player.tick());
        assertEquals(0f, player.pose(0).get(PANEL).x());
        player.play(door(Mode.LOOP), 0);
        player.speed(24);
        assertEquals(List.of(PANEL, END, PANEL, END), player.tick());
        assertFalse(player.finished());
    }

    @Test
    void rotorBlendsAcrossDifferentPartsAndPreservesFullRevolutions() {
        var rotor = Identifier.parse("sample:rotor");
        var spin = new AnimationClip(rotor, 20, Mode.LOOP, Map.of(rotor,
                t -> new ModelTransform(0, 0, 0, 0, (float) t * 36, 0, 2, 1, 1)), List.of());
        player.play(door(Mode.HOLD_LAST_FRAME), 0);
        player.speed(12);
        player.tick();
        player.play(spin, 2);
        player.tick();
        var offsets = player.pose(0);
        assertEquals(.5f, offsets.get(PANEL).x());
        assertEquals(18f, offsets.get(rotor).yaw());
        assertEquals(1.5f, offsets.get(rotor).scaleX());
        assertThrows(UnsupportedOperationException.class, offsets::clear);
        player.tick();
        assertFalse(player.pose(0).containsKey(PANEL));
        assertEquals(540f, spin.sample(15).get(rotor).yaw());
    }

    @Test
    void networkCatchupSkipsOldEventsAndRejectsStaleState() {
        var clip = door(Mode.LOOP);
        assertTrue(player.accept(clip, new AnimationState(DOOR, 4, 10, 0, 1, false), 21));
        assertFalse(player.accept(clip, new AnimationState(DOOR, 3, 10, 0, 1, true), 21));
        assertFalse(player.accept(clip, new AnimationState(END, 5, 10, 0, 1, true), 21));
        assertEquals(List.of(END), player.tick());
        assertEquals(0f, player.pose(0).get(PANEL).x());
    }

    @Test
    void invalidTimelinesAreRejected() {
        var key = new Key(1, ModelTransform.IDENTITY);
        assertThrows(IllegalArgumentException.class, () -> new Keyframes(List.of(key, key)));
        assertThrows(IllegalArgumentException.class, () -> player.speed(Double.NaN));
        assertThrows(IllegalArgumentException.class, () -> player.pose(-1));
        assertThrows(IllegalArgumentException.class, () -> player.play(door(Mode.ONCE), -1));
        assertThrows(IllegalArgumentException.class, () -> new AnimationClip(DOOR, 0, Mode.LOOP, Map.of(), List.of()));
    }

    @Test
    void sharedClipKeepsIndependentPlayersInSyncOverManyCycles() {
        var clip = door(Mode.PING_PONG);
        var fleet = new AnimationController[256];
        for (int i = 0; i < fleet.length; i++) {
            fleet[i] = new AnimationController();
            fleet[i].play(clip, 0);
        }
        fleet[0].paused(true);
        long crossings = 0;
        double distance = 0;
        for (int tick = 0; tick < 960; tick++) {
            for (var instance : fleet) {
                crossings += instance.tick().size();
                distance += instance.pose(.5).get(PANEL).x();
            }
        }
        assertEquals(255 * 40 * 3, crossings);
        assertEquals(255 * 960 * .5, distance, .01);
        assertEquals(0f, fleet[0].pose(0).get(PANEL).x());
    }
}
