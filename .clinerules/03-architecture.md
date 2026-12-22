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
- Sounds and particles live in `utils/Effects` (`ding`, `teleport`, `click`, `success`, `deny`, ...). `MenuManager.button` already clicks, so add `success`/`deny` only for an outcome. `TeleportManager` already plays the teleport effect at both ends.
- Spawn particles with Paper's `ParticleBuilder` (`particle.builder()`), not `World.spawnParticle`.

## TPA (`TpaManager`)
- One pending request per ordered sender → target pair, whatever the type.
- Accept/Deny buttons are click callbacks bound to one request.
- The receiver hears a ding. The sender can withdraw an unanswered request with `/tpacancel <player>`.
- Expired, cancelled and similar notices have `.sent` / `.incoming` variants (use `tell(request, viewer, key)`).
- `/tpahere *` sends to every visible player on one cooldown. The sender gets one summary and no expiry notices for those requests.
- The cooldown starts when a request is sent. Settings are under `tpa:` in `config.yml`.

## Waystones (`WaystoneManager` + `listeners/WaystoneListener`)
- A waystone is a `BARRIER` base with the theme's block above it.
- Themes are data, not code: `waystone-themes.yml` holds each id, recipe ingredient, block, head skin and what each display part shows. `WaystoneThemeManager` reads it. Ids are saved in items and data, so don't rename them.
- Decorations are item displays laid out by `waystone-display.yml` (offsets from the base block's lower corner). `WaystoneDisplayManager` spawns them non-persistent, on chunk entity load, placement and reload.
- The theme and display files are internal: `ConfigManager.loadBundled(path)` reads them from the jar, and they are never saved to the data folder.
- Menu titles must be short; put longer explanations in the button's lore.
- Items are player heads with the theme id in the PDC. Create them with `createItem(theme)`.
- Heads ignore the item name, so name them with a custom name. Waystone items set both; a custom name that differs from the item name means the player renamed it.
- Placed waystones and groups are recorded in `waystones.yml`. Use `findBase(block)` / `isPart(block)` / `at(base)`, and call `store(waystone)` after changing one. Older entries that hold only a theme id still load (no owner).
- Any new way of changing blocks must be blocked in `WaystoneListener`.
- The owner is whoever placed it. Editing needs `canEdit(pl, waystone)` (owner or admin).
- Anyone can break a waystone unless `protect` is on (default off), which limits it to those who can edit it.
- Visibility is public (default), discoverable (listed after a click on it) or private. Name, visibility, group and protection travel with the dropped item.
- Groups are server-wide. Anyone can create one; its creator or an admin can rename it, change its icon or delete it (`canEdit(pl, group)`). Call `storeGroup(group)` after changing one. Ungrouped (`group == null`) has none of these, is listed last, and is hidden when empty and other groups exist.
- Groups and waystones are listed by their saved `order`, never by name. New and moved entries go to the back. Only admins reorder (`reorder(moved, target)`); move between groups with `moveToGroup`.
- The list icon is the block under the waystone at placement time.
- Teleports go through `teleport(pl, waystone)`; settings are under `waystone:` in `config.yml`.

## Warp Scrolls (`WarpScrollManager` + `listeners/WarpScrollListener`)
- A `FLOW_BANNER_PATTERN` with a glint, stacking to 16, marked by `warp_scroll` in the PDC. Create it with `createItem()`; the shapeless recipe is paper + ender pearl.
- Right-clicking one (air, or a block that isn't interactable or a waystone, unless sneaking) opens `WaystoneMenuManager.openScroll`: group > waystone, with no waystone of its own and no edit options.
- `use(pl, waystone)` goes through `WaystoneManager.teleport(pl, waystone, allowed, onSuccess)`. The teleport is cancelled if the player no longer holds a scroll, and one scroll (the held one first) is used up on arrival. A cancelled teleport costs nothing.
- It shares the waystone cooldown, warmup and messages (`Prefix.waystone`).

## Menus (`MenuManager`, `WaystoneMenuManager`)
- InvUI 2.3.2 (the line for Paper 26.2), downloaded at runtime by `StardriftLoader`. Keep its version in step with `build.gradle.kts`.
- Build menus from `MenuManager` (`icon`, `button`, `backButton`, `openList`, `openReorder`, `prompt`, `confirm`, `pickItem`, `close`). It opens windows a tick later.
- Every menu takes an `onBack` task for when the player presses Esc (`Reason.PLAYER` only). Pass the previous menu; null only for a root menu.
- Reordering is click to pick up, then click the entry to insert before, because Minecraft reports no drag with an empty cursor.
- A menu can be stale when clicked, so re-check existence and permission inside each action.
- `pickItem` shows `Back | slot | Confirm`. The slot only previews; nothing is saved before Confirm.
- Page and scroll buttons are arrow heads (`MenuManager.upArrow` etc.). Make custom-skin heads with `utils/Heads`.
- Buttons that toggle a state use a different icon per state.

## Permissions
- Only one permission: `stardrift.admin`, default `op` (declared in `paper-plugin.yml`).
- **Do not** put permission checks in `Subcommand` constructors or in `CommandsManager`. Roles can change what a subcommand allows (e.g. players use it on themselves, admins on others).
- Check inside the subcommand body with `Players.isAdmin(pl)` (`Player` overload) or `Players.isAdmin(sender)` (`CommandSender` overload, which includes the console).
- On failure, send `Trans.$(Prefix.system, "command.no-permission")`.
