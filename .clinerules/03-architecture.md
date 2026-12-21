# Architecture & Systems

## Stardrift.java
Holds `public static Stardrift inst` and the static manager instances. `onEnable()` sets `inst`, then creates `ConfigManager` first because the others read it. `TranslationsManager`, `EventsManager` and `CommandsManager` follow. `onDisable()` nulls everything.

## Configuration (`ConfigManager`)
- Saves the default `config.yml` from resources if missing.
- `reload()` reloads the `FileConfiguration`.
- `getLocale()` reads the `language` key, defaulting to `"en-us"`.

## Translations (`TranslationsManager` + `utils/Trans`)
- Loads `lang/<locale>.yml` from the plugin data folder. The locale comes from `Stardrift.configManager`.
- Saves the bundled `lang/en-us.yml` if missing. Falls back to `en-us` with a warning if the configured locale file is missing.
- Parses values with Adventure `MiniMessage`.
- The bundled `en-us.yml` supplies any key missing from the loaded file.
- `Trans.$("foo.bar")` and `Trans.$("foo.bar", TagResolver...)` return a `Component`. A missing key returns the raw key as text.
- Add every user-facing message to `lang/en-us.yml`.
- Send chat messages with a prefix: `Trans.$(Prefix.tpa, key, ...)` for a feature, `Prefix.system` for general ones. A new feature adds a value to `TranslationsManager.Prefix` and `prefix.<name>` to the lang file. Fragments (buttons, names, route), help and action bars take no prefix.
- Uncolored text defaults to gray (`colorIfAbsent`), so don't write `<gray>` in lang files.
- Show player names with `Players.placeholder(tag, pl, viewer)`, which colors the viewer's own name differently. Build the message once per recipient.

## Commands (`CommandsManager` + `bases/Subcommand`)
- `/stardrift <action> <args...>` (alias `/sd`) is routed to registered `Subcommand`s, with tab completion.
- Commands are registered in code with Paper's `LifecycleEvents.COMMANDS` (Brigadier). `paper-plugin.yml` has no `commands:` block.
- Add a feature command by extending `Subcommand`, annotating it with `@Subcommand.Info(name = "...")`, implementing `execute(sender, args)` and optionally `tabComplete`, then calling `register(...)` in the `CommandsManager` constructor.
- `standalone = true` in the annotation also registers `/<name>`, with the same `execute` and `tabComplete`.
- A bare `/stardrift` shows the version, authors and help. Add `help.commands.<name>` for each new subcommand, and override `arguments()` / `isListed(sender)` when needed.
- Use our own messages for usage and errors (`command.syntax` with `syntax(...)`).
- Built-in: `reload` reloads `config.yml` and the active lang file.

## Events (`EventsManager`)
- `register(Listener)` helper. Register feature listeners in its constructor.

## Teleporting (`TeleportManager`)
- Every delayed teleport goes through `Stardrift.teleportManager.start(pl, prefix, destination, warmup, onEnd)`.
- Moving past `restartDistance` restarts the warmup; moving past `cancelDistance` from the start cancels it. One pending teleport per player.
- `Stardrift.cooldownManager` handles cooldowns for any `(uuid, key)`.
- Subcommands that take one player extend `TargetSubcommand`.
- Show the full warmup number as soon as a countdown starts or restarts.
- Sounds and particles live in `utils/Effects` (`ding(pl)`, `teleport(location)`). `TeleportManager` already plays the teleport effect at both ends.
- Spawn particles with Paper's `ParticleBuilder` (`particle.builder()`), not `World.spawnParticle`.

## TPA (`TpaManager`)
- One pending request per ordered sender → target pair, whatever the type.
- Accept/Deny buttons are click callbacks bound to one request.
- The receiver hears a ding. The sender can withdraw an unanswered request with `/tpacancel <player>`.
- Expired, cancelled and similar notices have `.sent` / `.incoming` variants (use `tell(request, viewer, key)`).
- `/tpahere *` sends to every visible player on one cooldown. The sender gets one summary and no expiry notices for those requests.
- The cooldown starts when a request is sent. Settings are under `tpa:` in `config.yml`.

## Permissions
- Only one permission: `stardrift.admin`, default `op` (declared in `paper-plugin.yml`).
- **Do not** put permission checks in `Subcommand` constructors or in `CommandsManager`. Roles can change what a subcommand allows (e.g. players use it on themselves, admins on others).
- Check inside the subcommand body with `Players.isAdmin(pl)` (`Player` overload) or `Players.isAdmin(sender)` (`CommandSender` overload, which includes the console).
- On failure, send `Trans.$(Prefix.system, "command.no-permission")`.
