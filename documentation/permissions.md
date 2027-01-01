# Permissions

The Common package `net.saphyra.common.communication.api.permissions` authorizes commands and player actions on the logical server. Minecraft supplies effective permission sets and command contexts. Saphyra adds mod-owned names, defaults, an optional [service provider](core-tools.md), and validation for [play messages](networking-gui.md). A consumer owns gameplay restrictions such as distance, ownership and machine state.

## Declare permissions

Create one registry per mod during common initialization. Share its handles with command and packet registration. The following members belong to a consumer class.

```java
static final PermissionRegistry ACCESS = new PermissionRegistry(new ModNamespace("example"));
static final PermissionNode CONFIGURE = ACCESS.register("machine.configure", Permissions.COMMANDS_ADMIN);
static final PermissionNode VIEW = ACCESS.register("machine.view", true);
static final PermissionNode MAINTENANCE = ACCESS.register("machine.maintenance", false);
```

`CONFIGURE.id()` is `example:machine.configure`. Its external `key()` is `example.machine.configure`. Use one namespace segment and nonempty lowercase path segments with digits, underscores or hyphens separated by dots. The registry rejects the vanilla namespace, duplicate registrations and handles from another registry. Keep a single authoritative registry per mod. Duplicate checks apply within that instance.

## Authorize on the server

Pass the command's effective CommandSourceStack to `allows(source, node)`. This preserves vanilla permission changes during command execution. A console or command block may have no player. `requires` returns a Brigadier predicate for command visibility and execution.

```java
dispatcher.register(Commands.literal("configure_machine")
        .requires(ACCESS.requires(CONFIGURE))
        .executes(context -> configureMachine(context.getSource())));
```

Use `allows(player, node)` for an interaction with an authenticated ServerPlayer. For network actions, `guard` evaluates the permission before the consumer's mandatory payload validator. The following example assumes a consumer-defined SetMode payload, bounded codec and MachineMenu.

```java
PlayNetworking.get().register(new ServerboundMessage<SetMode>(
        SetMode.TYPE, SetMode.CODEC,
        ACCESS.guard(CONFIGURE, (player, request) ->
                request.mode() >= 0 && request.mode() <= 2
                && MenuRequests.matches(player, request.containerId(), MachineMenu.class)
                && ((MachineMenu) player.containerMenu).mayEdit(player)),
        (player, request) -> ((MachineMenu) player.containerMenu).setMode(request.mode())));
```

Validate the actual target from the open menu. The server chooses the permission and the authenticated actor. Never trust a client-supplied permission, UUID or operator flag. Guards evaluate at request time. If an action is delayed, recheck authorization and target validity immediately before applying it.

## Optional providers

The shared ServiceDirectory accepts one active PermissionProvider. Install a bridge in an integration mod when its dependencies are available. Keep optional library classes inside that bridge. Register once, then withdraw the same object when its owner shuts down.

```java
PermissionProvider policy = (source, node) -> {
    if (!node.key().equals("example.machine.maintenance")) {
        return PermissionProvider.Decision.UNDEFINED;
    }
    return maintenanceAllowed(source)
            ? PermissionProvider.Decision.ALLOW
            : PermissionProvider.Decision.DENY;
};
ServiceDirectory.shared().publish(PermissionProvider.KEY, PermissionProvider.class, policy);
// During teardown
ServiceDirectory.shared().withdraw(PermissionProvider.KEY, policy);
```

The example policy uses a consumer-owned synchronous check. Inspect the effective source, level, position and optional entity. Avoid blocking I/O, recursive authorization and retaining server references across sessions. Providers run on the server thread. ALLOW and DENY override defaults. UNDEFINED or an absent provider delegates to the registered boolean or native Permission. A runtime exception or null decision denies access. The first failure is logged per registry. `ACCESS.diagnostics()` supplies the registration count and failure count to Diagnostics.inspect.

Permission decisions are evaluated on each call. If online players need an updated client command tree after a policy change, refresh it through Minecraft's command synchronization facilities. Permission persistence and group management belong to the external provider.
