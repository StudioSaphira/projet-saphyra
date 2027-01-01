package net.saphyra.common.visual.api.animation.client;

import net.minecraft.resources.Identifier;
import net.saphyra.common.visual.api.model.client.ModelTransform;

import java.util.*;

/** Reusable client definition. Time is measured in ticks and track keys are model part IDs. */
public record AnimationClip(Identifier id, double duration, Mode mode,
                            Map<Identifier, Track> tracks, List<Marker> markers) {
    /** ONCE releases offsets at completion. HOLD_LAST_FRAME keeps the final pose. */
    public enum Mode { ONCE, LOOP, PING_PONG, HOLD_LAST_FRAME }

    /** A local pose at an absolute time within the clip. */
    public record Key(double tick, ModelTransform pose) {
        public Key {
            if (!Double.isFinite(tick) || tick < 0) throw new IllegalArgumentException("Invalid key time");
            Objects.requireNonNull(pose);
        }
    }

    /** Visual cue in (0, duration]. A turnaround fires once. */
    public record Marker(double tick, Identifier event) {
        public Marker {
            if (!Double.isFinite(tick) || tick <= 0) throw new IllegalArgumentException("Invalid marker time");
            Objects.requireNonNull(event);
        }
    }

    /** Pure function of local time. Procedural tracks must be safe to sample repeatedly. */
    @FunctionalInterface
    public interface Track {
        ModelTransform sample(double tick);
    }

    /** Ordered keys with linear interpolation and constant endpoints. Rotations use unwrapped degrees. */
    public record Keyframes(List<Key> keys) implements Track {
        public Keyframes {
            keys = List.copyOf(keys);
            if (keys.isEmpty()) throw new IllegalArgumentException("Empty track");
            double previous = -1;
            for (Key key : keys) {
                if (key.tick <= previous) throw new IllegalArgumentException("Keys must increase");
                previous = key.tick;
            }
        }

        @Override
        public ModelTransform sample(double tick) {
            if (tick <= keys.getFirst().tick) return keys.getFirst().pose;
            if (tick >= keys.getLast().tick) return keys.getLast().pose;
            int lo = 0, hi = keys.size() - 1;
            while (hi - lo > 1) {
                int mid = (lo + hi) >>> 1;
                if (keys.get(mid).tick <= tick) lo = mid;
                else hi = mid;
            }
            Key a = keys.get(lo), b = keys.get(hi);
            return blend(a.pose, b.pose, (tick - a.tick) / (b.tick - a.tick));
        }
    }

    public AnimationClip {
        if (id.getNamespace().equals("minecraft") || id.getPath().isEmpty() || id.getNamespace().isEmpty())
            throw new IllegalArgumentException("Expected a mod clip ID");
        Objects.requireNonNull(mode);
        if (!Double.isFinite(duration) || duration < 1) throw new IllegalArgumentException("Expected at least one tick");
        tracks = Map.copyOf(tracks);
        for (Track track : tracks.values()) {
            if (track instanceof Keyframes frames && frames.keys.getLast().tick > duration)
                throw new IllegalArgumentException("Key after clip end");
        }
        markers = markers.stream().sorted(Comparator.comparingDouble(Marker::tick)).toList();
        if (!markers.isEmpty() && markers.getLast().tick > duration)
            throw new IllegalArgumentException("Marker after clip end");
    }

    /** Samples an unwrapped cursor without dispatching events. */
    public Map<Identifier, ModelTransform> sample(double cursor) {
        if (!Double.isFinite(cursor) || cursor < 0) throw new IllegalArgumentException("Invalid cursor");
        if (mode == Mode.ONCE && cursor >= duration) return Map.of();
        double time = switch (mode) {
            case LOOP -> cursor % duration;
            case PING_PONG -> (long) (cursor / duration) % 2 == 0
                    ? cursor % duration : duration - cursor % duration;
            default -> Math.min(cursor, duration);
        };
        var pose = new HashMap<Identifier, ModelTransform>();
        tracks.forEach((part, track) -> pose.put(part, track.sample(time)));
        return Map.copyOf(pose);
    }

    static ModelTransform blend(ModelTransform a, ModelTransform b, double t) {
        return new ModelTransform(mix(a.x(), b.x(), t), mix(a.y(), b.y(), t), mix(a.z(), b.z(), t),
                mix(a.pitch(), b.pitch(), t), mix(a.yaw(), b.yaw(), t), mix(a.roll(), b.roll(), t),
                scale(a.scaleX(), b.scaleX(), t), scale(a.scaleY(), b.scaleY(), t), scale(a.scaleZ(), b.scaleZ(), t));
    }

    private static float mix(float a, float b, double t) {
        return (float) (a * (1 - t) + b * t);
    }

    // Mirroring cannot interpolate through a singular transform.
    private static float scale(float a, float b, double t) {
        return Math.signum(a) == Math.signum(b) ? mix(a, b, t) : (t < 0.5 ? a : b);
    }
}
