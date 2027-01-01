# Animation API

Saphyra 0.4 targets Minecraft 26.4.1 and Java 25. Use this API to animate named parts of a [model assembly](models.md) on Fabric and NeoForge. Native entity animations remain appropriate for vanilla skeletons. This API has no game rules, scheduler, loader-specific clock or mandatory network channel.

## Client setup

Use `net.saphyra.common.visual.api.animation.client` only from physical client classes. Create reusable clips during client setup. Create one controller per visible target and tracking session. Keep all mutations on the client thread. This example uses `net.minecraft.resources.Identifier`, Java collections and `net.saphyra.common.visual.api.model.client.ModelTransform`.

```java
var panel = Identifier.parse("example:panel");
var open = new AnimationClip(Identifier.parse("example:open"), 12,
        AnimationClip.Mode.HOLD_LAST_FRAME,
        Map.of(panel, new AnimationClip.Keyframes(List.of(
                new AnimationClip.Key(0, ModelTransform.IDENTITY),
                new AnimationClip.Key(12, ModelTransform.translation(1, 0, 0))))),
        List.of(new AnimationClip.Marker(6, Identifier.parse("example:halfway"))));
var player = new AnimationController();
player.play(open, 0);
```

Call `play(clip, transitionTicks)` when the state changes or an event starts a new clip. Calling it every frame restarts playback. A positive duration blends from the last sampled tick pose. Absent parts blend to or from identity. Starting a clip resets the rate to one and unpauses it. Use `speed(rate)` for a finite multiplier in (0, 64] and `paused(true)` or `paused(false)` for both playback and transitions. Blending uses game ticks independently of rate.

Call `player.tick()` once per unpaused game tick. Consume its returned identifiers for cosmetic cues only. Each marker belongs to (0, duration] and fires on crossing, including reverse traversal and multiple cycles within a tick. The end marker fires once per turnaround. Trigger initial effects when starting the clip. Multiple calls to `pose(partialTick)` never emit events.

During extraction, store the immutable pose for the current partial tick in [0, 1] alongside the prepared geometry. Submit it through [Visoria](visoria.md) using the part keys declared on the assembly.

```java
var offsets = player.pose(partialTick);
// In the submission callback, use the captured offsets and prepared geometry.
boolean current = prepared.submit(context, offsets, layers, tints, outlineColor);
```

Rebuild expired geometry on the next extraction if submission returns false. Never retain a render context or a borrowed pose stack. Share pure clips between targets. Recreate any definitions capturing reload-owned resources when the generation changes. Definitions are Java values. No additional resource format or automatic asset scanner is installed.

## Timing and transforms

- `AnimationClip.sample(cursor)` maps nonnegative elapsed ticks to an immutable part map. Each track receives local time. Supply at least one tick of finite duration.
- `ONCE` releases offsets at the end. `HOLD_LAST_FRAME` keeps the final pose. Both report `finished()` at completion. `LOOP` wraps and `PING_PONG` alternates directions.
- `Keyframes` requires strictly increasing nonnegative times within the clip. Endpoints clamp. Translation in blocks, unwrapped Euler angles in degrees and scales interpolate linearly. A mirrored scale switches sign halfway to avoid a singular matrix. Invalid inputs throw an exception.
- Implement `AnimationClip.Track` as a pure function for procedural motion. Avoid world reads and expensive model baking. For a rotor making two turns per 20 ticks, use the following track in a looping clip.

```java
AnimationClip.Track rotor = tick ->
        new ModelTransform(0, 0, 0, 0, (float) (36 * tick), 0, 1, 1, 1);
```

## Optional server synchronization

Use `net.saphyra.common.visual.api.animation` on both sides. Declare one shared channel instance per consumer and call `register()` once during common initialization after Saphyra installs [play networking](networking-gui.md).

```java
var channel = new AnimationChannel(Identifier.parse("example:visual_state"));
channel.register();
```

On the server thread, validate the action and recipient independently. Send when tracking begins and when state changes, including pause, rate or resume. Use the same game-time clock on both peers. Increase the nonnegative revision for each update to the same target. Use a unique target ID for each tracked instance, scoped to the current world.

```java
var state = new AnimationState(Identifier.parse("example:open"),
        revision, level.getGameTime(), 0, 1, false);
boolean supported = channel.send(recipient, targetId, state);
```

An unsupported peer returns false. Gameplay must remain correct without these packets. The bounded payload carries mod-qualified target and clip identifiers (up to 256 characters each), revision, nonnegative server tick, elapsed cursor (0 to 10^12 ticks), rate and pause flag. It never contains executable tracks, geometry or client actions.

Bind one receiver in the client initializer. The example uses consumer-owned maps, a session connection and a synchronized game tick supplier.

```java
channel.onClient((connection, update) -> {
    if (connection != session.connection()) return;
    var controller = players.get(update.target());
    var clip = clips.get(update.state().clip());
    if (controller != null && clip != null) {
        controller.accept(clip, update.state(), session.gameTick());
    }
});
```

`accept` ignores stale revisions and mismatched clips. It snaps to `AnimationState.cursorAt(gameTick)` without replaying missed cues. Earlier clock readings retain the supplied cursor. It does not schedule future starts. Keep local-only and synchronized ownership separate. Discard controllers on untracking, world changes and disconnect. Never unlock doors, consume items or grant permissions based on a client marker or completion.
