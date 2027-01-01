package net.saphyra.common.visual.api.animation.client;

import net.minecraft.resources.Identifier;
import net.saphyra.common.visual.api.model.client.ModelTransform;
import net.saphyra.common.visual.api.animation.AnimationState;

import java.util.*;

/** One client-thread player per visual target and session. Never drives server actions. */
public final class AnimationController {
    private AnimationClip clip;
    private double cursor;
    private double speed = 1;
    private boolean paused;
    private long revision = -1;
    private Map<Identifier, ModelTransform> source = Map.of();
    private double fade;
    private double elapsed;

    /** Starts a local clip, blending from the currently displayed pose over real game ticks. */
    public void play(AnimationClip next, double transitionTicks) {
        Objects.requireNonNull(next);
        if (!Double.isFinite(transitionTicks) || transitionTicks < 0)
            throw new IllegalArgumentException("Invalid transition duration");
        source = transitionTicks > 0 ? pose(0) : Map.of();
        elapsed = cursor = 0;
        fade = transitionTicks;
        clip = next;
        paused = false;
        speed = 1;
    }

    /** Applies a newer server snapshot without replaying past cues. Resolve the clip locally first. */
    public boolean accept(AnimationClip next, AnimationState state, long gameTick) {
        if (state.revision() <= revision || !state.clip().equals(next.id())) return false;
        double position = state.cursorAt(gameTick);
        play(next, 0);
        cursor = position;
        speed = state.speed();
        paused = state.paused();
        revision = state.revision();
        return true;
    }

    /** Freezes or resumes both playback and blending. */
    public void paused(boolean value) {
        paused = value;
    }

    /** Sets playback rate in (0, 64]. */
    public void speed(double rate) {
        if (!Double.isFinite(rate) || rate <= 0 || rate > 64) throw new IllegalArgumentException("Invalid rate");
        speed = rate;
    }

    /** True when a finite timeline has reached its end, including a held pose. */
    public boolean finished() {
        return clip == null || (!repeating() && cursor >= clip.duration());
    }

    private boolean repeating() {
        return clip.mode() == AnimationClip.Mode.LOOP || clip.mode() == AnimationClip.Mode.PING_PONG;
    }

    /** Advance exactly once per game tick. Returns crossed visual cues in playback order. */
    public List<Identifier> tick() {
        if (clip == null || paused) return List.of();
        if (++elapsed >= fade) source = Map.of();
        if (finished()) return List.of();
        double start = cursor;
        double length = clip.duration();
        double end = start + speed;
        if (!repeating()) end = Math.min(end, length);
        cursor = end;
        if (repeating()) cursor %= 2 * length;
        if (clip.markers().isEmpty()) return List.of();

        var events = new ArrayList<Identifier>();
        for (long leg = (long) (start / length); leg * length < end; leg++) {
            boolean reverse = clip.mode() == AnimationClip.Mode.PING_PONG && leg % 2 != 0;
            for (var marker : reverse ? clip.markers().reversed() : clip.markers()) {
                if (reverse && marker.tick() == length) continue;
                double time = leg * length + (reverse ? length - marker.tick() : marker.tick());
                if (start < time && time <= end) events.add(marker.event());
            }
        }
        return List.copyOf(events);
    }

    /** Immutable local offsets for ModelAssembly.Prepared.submit. Sampling cannot emit cues. */
    public Map<Identifier, ModelTransform> pose(double partialTick) {
        if (!(partialTick >= 0 && partialTick <= 1)) throw new IllegalArgumentException("Invalid partial tick");
        if (clip == null) return Map.of();
        double delta = paused ? 0 : partialTick;
        var target = clip.sample(cursor + delta * speed);
        if (elapsed + delta >= fade) return target;

        double weight = (elapsed + delta) / fade;
        var result = new HashMap<Identifier, ModelTransform>();
        var parts = new HashSet<>(source.keySet());
        parts.addAll(target.keySet());
        for (Identifier part : parts) {
            result.put(part, AnimationClip.blend(source.getOrDefault(part, ModelTransform.IDENTITY),
                    target.getOrDefault(part, ModelTransform.IDENTITY), weight));
        }
        return Map.copyOf(result);
    }
}
