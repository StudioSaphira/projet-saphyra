# Play networking and menu screens

## Register a play protocol

Use `net.saphyra.common.communication.api.networking` to exchange typed Minecraft payloads after a player joins a world. The common API uses Minecraft's `CustomPacketPayload`, `RegistryFriendlyByteBuf` and `StreamCodec`. Fabric and NeoForge supply transport and channel negotiation through Platform Services. Saphyra registers optional channels. A connecting peer can omit the consumer mod.

Register each payload once in common mod initialization on both physical sides, before play begins. Give each direction its own identifier in the owning mod's namespace. Change the identifier when making a wire-incompatible change so that older peers do not decode a new format with an old codec. Payload registration does not migrate protocols or synchronize game state automatically.

```java
public record SelectMode(int containerId, int mode) implements CustomPacketPayload {
    public static final Type<SelectMode> TYPE =
            new Type<>(Identifier.fromNamespaceAndPath("example", "v1/select_mode"));
    public static final StreamCodec<RegistryFriendlyByteBuf, SelectMode> CODEC =
            StreamCodec.composite(ByteBufCodecs.VAR_INT, SelectMode::containerId,
                    ByteBufCodecs.VAR_INT, SelectMode::mode, SelectMode::new);

    @Override
    public Type<SelectMode> type() {
        return TYPE;
    }
}
```

The following example assumes the consumer owns `SettingsMenu` and implements its `mayConfigure` and `selectMode` methods. The open menu provides the authoritative target. The request contains only the menu ID and the user's selection.

```java
PlayNetworking.get().register(new ServerboundMessage<>(
        SelectMode.TYPE, SelectMode.CODEC,
        (player, request) -> request.mode() >= 0 && request.mode() <= 2
                && MenuRequests.matches(player, request.containerId(), SettingsMenu.class)
                && ((SettingsMenu) player.containerMenu).mayConfigure(player),
        (player, request) -> ((SettingsMenu) player.containerMenu).selectMode(request.mode())
));
```

`MenuRequests.matches` checks the current container ID, runtime menu type and `stillValid(player)`. Use the [permission guard](permissions.md) to combine a named server permission with the validator. Add action-specific checks for ownership, permissions, distance, current resources and allowable transitions. Use bounded codecs for strings, collections and byte arrays before allocation. A successfully decoded packet remains untrusted.

The loader supplies the authenticated server player. The validator and handler run consecutively on the Minecraft server thread. A negative decision skips the handler. Keep both callbacks short. In a client-only button callback send the request with `ClientPacketSender.send(new SelectMode(menu.containerId, selectedMode))`. The boolean reports whether the connection supported sending the packet. Rely on server state or an explicit response for the result of the action.

## Send server state to a client

Define the response record and codec in common code in the same manner as `SelectMode`. This example uses a response called `ModeChanged`.

```java
// Common class, initialized on both physical sides
public static final ClientboundMessage<ModeChanged> MODE_CHANGED =
        new ClientboundMessage<>(ModeChanged.TYPE, ModeChanged.CODEC);

// Common mod initializer
PlayNetworking.get().register(MODE_CHANGED);

// Physical-client initializer, before joining a server
MODE_CHANGED.onClient(update -> SettingsOverlay.showMode(update.mode()));

// Authoritative server callback
boolean submitted = PlayNetworking.get().sendToPlayer(player, new ModeChanged(mode));
```

`PlayNetworking.canSend(player, type)` queries peer support on the server thread. `sendToPlayer` performs this check itself. Both send directions must run on their respective game thread. The response handler runs on the client thread. For connection-specific state, bind `onClientConnection((connection, update) -> ...)` instead of `onClient`. A message accepts one physical-client receiver. Scope received snapshots to the originating connection and discard obsolete state after disconnect. For typed configuration snapshots see [Data APIs](data.md).

The loader dispatch methods `receive` and `ClientPacketSender.sendIfSupported` support transport implementations. Consumers register handlers and call the checked send methods. Login negotiation, bulk streaming and automatic retry are outside this play-stage API.

## Bind a client-only menu screen

Register the server menu through the existing Registry API. Keep menu logic and its registered handle in common code. Place screen subclasses and their binding calls in the physical-client initializer or a client-only class. Dedicated servers must be able to load common initialization without resolving a Minecraft client class.

```java
public final class SettingsScreen extends PanelMenuScreen<SettingsMenu> {
    public SettingsScreen(SettingsMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title, 176, 166, 72);
    }
}

// In the physical-client initializer (SETTINGS is the registered menu handle)
MenuScreenBindings.register(ExampleMenus.SETTINGS, SettingsScreen::new);
```

Both classes reside in `net.saphyra.common.visual.api.gui.client`. The binding accepts a typed menu handle and a Minecraft screen constructor. Saphyra defers the binding until the loader opens its client menu-screen registry. `registryReady()` is the loader lifecycle hook. Concrete constructor references keep Java's menu and screen type inference straightforward.

`PanelMenuScreen` extracts a beveled background and a recess behind every active menu slot. Its width, height and inventory-label Y offset use logical GUI pixels. The server menu supplies slot positions. Lay out widgets relative to the vanilla screen origin and use Minecraft labels, keyboard navigation and focus handling. Provide player-facing labels with `Component.translatable` and supply the keys in the consumer's `en_us` and `fr_fr` files. Mods can bind any vanilla-compatible screen independently of this panel component.

Open the menu from the server with Minecraft's normal menu provider. Keep all item movement, permission checks and gameplay mutations on the server. Use vanilla menu slot/data synchronization whenever it already covers the change.
