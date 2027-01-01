package net.saphyra.common.visual.api.animation;

import net.minecraft.resources.Identifier;

/**
 * An authoritative visual snapshot in game ticks. Increase the revision for each change
 * to a target within a session. The cursor counts elapsed clip ticks before loop mapping.
 * No game action is inferred from this state.
 */
public record AnimationState(Identifier clip, long revision, long serverTick, double cursor,
                             double speed, boolean paused) {
    private static final double MAX_CURSOR = 1.0e12;
    static final int MAX_ID_LENGTH = 256;

    /** Requires a mod clip ID, nonnegative revision and tick, and a speed in (0, 64]. */
    public AnimationState {
        checkId(clip);
        if (revision < 0 || serverTick < 0 || !Double.isFinite(cursor) || cursor < 0 || cursor > MAX_CURSOR
                || !Double.isFinite(speed) || speed <= 0 || speed > 64) {
            throw new IllegalArgumentException("Invalid animation timing or revision");
        }
    }

    static void checkId(Identifier id) {
        if (id.getNamespace().equals("minecraft") || id.getNamespace().isEmpty()
                || id.getPath().isEmpty() || id.toString().length() > MAX_ID_LENGTH) {
            throw new IllegalArgumentException("Expected a mod animation identifier of at most 256 characters");
        }
    }

    /**
     * Projects the cursor to an estimated server game tick. Earlier samples and pauses
     * retain the supplied cursor. Projection saturates at the wire limit of 10^12 ticks.
     */
    public double cursorAt(long gameTick) {
        if (paused || gameTick <= serverTick) return cursor;
        return Math.min(MAX_CURSOR, cursor + (gameTick - serverTick) * speed);
    }
}
