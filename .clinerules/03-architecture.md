# Architecture & Systems

## Stardrift.java
Holds `public static Stardrift inst` and the static manager instances. `onEnable()` sets `inst`, then creates `ConfigManager` first because the others read it. `TranslationsManager`, `EventsManager` and `CommandsManager` follow. `onDisable()` nulls everything.

## Configuration (`ConfigManager`)
- Saves the default `config.yml` from resources if missing.
- `reload()` reloads the `FileConfiguration`.
- `getLocale()` reads the `language` key, defaulting to `"en-us"`.

## Feature toggles (`ConfigManager.Feature`)
- `tpa`, `waystone`, `grave` and the scrolls (`scrolls.warp`, `scrolls.rewind`, `scrolls.spawn`, `scrolls.recovery`) each have `enabled` in `config.yml`. Scroll settings all live under `scrolls:`, in a section named after the id without `-scroll` (`ConfigManager.scrollPath`). Read it with `Stardrift.configManager.isEnabled(Feature.x)`, on every use, so `/sd reload` applies without a restart. Warp scrolls are off whenever waystones are, recovery scrolls whenever graves are.
- A subcommand names its feature in `@Subcommand.Info(feature = Feature.x)`. `CommandsManager` then refuses it with `feature.disabled`, and hides it from help and tab completion. No `feature` means always on.
- Listeners check the toggle inside their handlers. Recipes are removed (not added) in `registerRecipe(s)` when off, which also runs on reload.
- Switching a feature off stops new use, not what exists: placed waystones stay protected and breakable, and existing graves still open and expire.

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
- `give <id> [amount]` (admins) gives the player plugin items through `GiveManager`: `rift-paper`, the scroll ids (`warp-scroll`, ...) and `waystone-<theme>`. A new item kind goes into `GiveManager.ids` / `create`.
- A chat message is one line with one prefix. Don't use `<newline>` in lang values: send each line as its own prefixed message (e.g. `tpa.request` and `tpa.request-buttons`).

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
- Each display is a separate entity (`shown` stores a list per waystone), never passengers of one vehicle: riders take the vehicle's light level. Each part has an `anchor` (0 base, 1 middle, 2 top): the entity spawns at that height above the base, in the block's center column, and its transformation holds the remaining offset. The entity's spawn position decides its light, so spawning everything at the base blacks out the waystone when the base is boxed in.
- A repeating task (`startParticles`, every `particleInterval` ticks) sends `particleCount` enchanting table particles flying in to the top of each shown waystone.
- The theme and display files are internal: `ConfigManager.loadBundled(path)` reads them from the jar, and they are never saved to the data folder.
- Menu titles must be short; put longer explanations in the button's lore.
- Items are player heads with the theme id in the PDC. Create them with `createItem(theme)`.
- Heads ignore the item name, so name them with a custom name. Waystone items set both; a custom name that differs from the item name means the player renamed it.
- Persistent data (`waystones.yml`, `graves.yml`) is written the moment it changes, so there is no autosave timer. Write files through `Saves.write(data, file)` (temp file + atomic move), never `data.save(file)`, so a crash mid-write cannot corrupt them.
- Placed waystones and groups are recorded in `waystones.yml`. Use `findBase(block)` / `isPart(block)` / `at(base)`, and call `store(waystone)` after changing one. Older entries that hold only a theme id still load (no owner).
- Any new way of changing blocks must be blocked in `WaystoneListener`.
- The game itself can build over waystones, so `WaystoneListener` breaks them first with `WaystoneManager.breakAway` (the item drops like a normal break): the End platform on `PortalCreateEvent` (`END_PLATFORM`, before it is placed), and the dragon's exit portal and pillar when the dragon starts dying (`EnderDragonChangePhaseEvent` to `DYING`, as the game has no event for the portal itself), within `podiumRadius`/`podiumHeight` of `DragonBattle.getEndPortalLocation()`.
- The owner is whoever placed it. Editing needs `canEdit(pl, waystone)` (owner or admin).
- Anyone can break a waystone unless `protect` is on (default off), which limits it to those who can edit it.
- Visibility is public (default), discoverable (listed after a click on it) or private. Name, visibility, group and protection travel with the dropped item.
- `isVisible(pl, waystone)`: owners see their own; admins see other players' private and undiscovered waystones only in creative mode, so they can play like anyone else otherwise. Admins still edit everything (`canEdit`).
- Groups are server-wide. Anyone can create one; its creator or an admin can rename it, change its icon or delete it (`canEdit(pl, group)`). Call `storeGroup(group)` after changing one. Ungrouped (`group == null`) has none of these, is listed last, and is hidden when empty and other groups exist.
- Groups and waystones are listed by their saved `order`, never by name. New and moved entries go to the back. Only admins reorder (`reorder(moved, target)`); move between groups with `moveToGroup`.
- The list icon is the block under the waystone at placement time, saved as an item (`Waystone.icon`) built by `Items.ofBlock`, which keeps a player head's skin and a banner's patterns. Menus show it through `WaystoneMenuManager.waystoneIcon`. Older saves hold only a material name.
- Teleports go through `teleport(pl, waystone)`; settings are under `waystone:` in `config.yml`.
- Arrival (`landingSpot`) checks only the four sides next to the base, and only that the feet and head blocks are passable, not whether the place is safe. The player arrives `Spots.landingGap` (0.25) above the block, facing the waystone. Sides are tried from the one opposite the player's departure facing (facing north, they arrive on the south side, still looking north). All four blocked gives `waystone.obstructed`.
- Right-clicking a waystone with a compass (not sneaking) calls `linkCompass(pl, hand, waystone)`: one compass gets an untracked `LODESTONE_TRACKER` at `Waystone.center()` (like a lodestone compass), a "Waystone Compass" custom name (a tracked compass is otherwise named "Lodestone Compass") and lore with the waystone's name. The waystone's key is saved in the PDC (`compassKey`). It opens no menu. A task every second (`checkCompasses`) clears the tracker target of online players' compasses whose waystone is gone, so they spin randomly like a lodestone compass with no lodestone. Compasses in containers or on offline players are fixed once they are in an online inventory.

## Warp Scrolls (`WarpScrollManager` + `listeners/WarpScrollListener`)
- A `FLOW_BANNER_PATTERN` with a glint, stacking to 16, marked by `warp_scroll` in the PDC. Create it with `createItem()`; the shapeless recipe is Rift Paper + compass.
- Right-clicking one (air, or a block that isn't interactable or a waystone, unless sneaking) opens `WaystoneMenuManager.openScroll`: group > waystone, with no waystone of its own and no edit options.
- `use(pl, waystone)` goes through `WaystoneManager.teleport(pl, waystone, allowed, onSuccess)`. The teleport is cancelled if the player no longer holds a scroll, and one scroll (the held one first) is used up on arrival. A cancelled teleport costs nothing.
- It shares the waystone cooldown, warmup and messages (`Prefix.waystone`).

- Every scroll (warp, recovery, rewind, spawn) extends `bases/ScrollManager` and has a listener extending `bases/ScrollListener`.
  - `ScrollManager` holds the item (`createItem`, `isScroll`, `has`, `consume`), the shapeless recipe and `registerRecipe`. A scroll gives its `id` (the lang and config section, like `rewind-scroll`), its banner pattern, `isEnabled` and `addIngredients`. Every scroll is made from Rift Paper and gives `ingredientName()` for the Rift Paper tooltip. The recipe takes any paper and `RiftPaperListener.onPrepare` rejects it unless it is Rift Paper (and the reverse for the Rift Paper recipe). `Items.scrolls()` lists every scroll.
  - Scrolls that teleport call `isReady(pl)` (held, past the cooldown) then `travel(pl, target, record, onBlocked, onArrive)`: async chunk load, `Spots.near`, the scroll's `cooldown`, `warmup` and `movement` under `scrolls.<name>`, cancelled if the scroll is dropped, cooldown and `onArrive` on success. Messages use `Prefix.scroll` and `<id>.*` keys.
  - Rift Paper (`RiftPaperManager`, id `rift-paper`) is a `PAPER` with a glint and `rift_paper` in the PDC, crafted from paper + ender pearl while any scroll is enabled. It does nothing; its tooltip lists one line per enabled scroll (`rift-paper.lore.recipe`). Create the manager after the scrolls, and call its `registerRecipe` on reload.
  - Recipes unlock on their own: `Recipes.unlock(pl)` (on join) and `Recipes.unlockAll()` (after `/sd reload`) add every recipe in the plugin's namespace to the recipe book, so a new recipe needs no extra wiring.
  - Using an item swings the hand (`pl.swingHand`): `ScrollListener` for scrolls, `linkCompass` for compasses.
  - `ScrollListener` holds the right-click rules and has the subclass give `manager()` and `activate`. `Items.isAnyScroll` and `Items.slotOf` / `consumeOne` find and use up the held-first scroll.

## Rewind and Spawn Scrolls (`PositionManager`, `RewindScrollManager`, `SpawnScrollManager`)
- `PositionManager` is in-memory only. A task every `trackInterval` ticks stores each online player's last safe standing spot (`Spots.isSafe`, on the ground, not flying, gliding or riding), only while graves are on; it is dropped on quit.
- It also keeps a history stack per player, newest first, capped by `scrolls.rewind.history` (default 10). `TeleportManager.complete` pushes the departure after every successful teleport made through `TeleportManager.start`, unless `record` is false. Teleports by other plugins or portals are not recorded. It is not cleared on quit, but is lost on restart.
- Rewind Scroll (`BORDURE_INDENTED_BANNER_PATTERN`, Rift Paper + clock) goes to the top of the history with `record = false`, so it never pushes itself. The entry is removed on arrival, so each use goes one place further back. A cancelled teleport costs nothing and keeps the entry. If nothing near it is safe, the entry is forgotten.
- Spawn Scroll (`FLOWER_BANNER_PATTERN`, Rift Paper + any bed via `Tag.BEDS`) goes to `Player.getRespawnLocation()`, else the first world's spawn. It does record its departure.
- Both have `cooldown`, `warmup` and `movement` under their own config section.

## Graves (`GraveManager`, `GraveDisplayManager`, `GraveMenuManager` + `listeners/GraveListener`)
- On `PlayerDeathEvent` (HIGHEST), `GraveManager.create(ev)` moves what the server would drop into a grave: inventory items keyed by their slot (0-35 storage, 36-39 boots to helmet, 40 off-hand), taken out of `ev.getDrops()` only if they were in it. Other plugins' drops, and kept items, are left alone. Experience is `Xp.total(pl)` times `grave.retain-xp`; the vanilla drop is set to 0. No items and no XP means no grave.
- `Grave.occupied` remembers every slot that held an item at death, which gives "slots that were empty before death".
- Graves are in `graves.yml` (`store(grave)` after a change). The countdown starts when the owner respawns, not at death: until then the grave is `waiting` (with its `lifetime` in seconds) and cannot expire, so a player AFK on the death screen keeps it. `startCountdown(pl)` (called from `announce`) turns that into `expires`, an absolute time, so downtime counts. `delay` adds to `lifetime` while waiting. A half-second task expires graves: contents drop at the grave, XP pops out as an orb, the owner is told. A grave in an unloaded chunk waits for the chunk.
- With `grave.pause-while-open` (default true), the half-second task pushes `expires` back by the time since the last tick while `MenuManager.isOpen(grave.id)` (a watching player has a menu open). The grave is saved once when the menu closes (`paused`). Graves still `waiting` are unaffected.
- Restoring (`take` for one stack, `takeAll`): original slot if empty, then a slot that was empty before death, then any free storage slot or the off-hand (never armor slots as a fallback). All original slots are tried before any fallback. What does not fit stays; the XP is given by Take All. An emptied grave is removed, handing over any XP left.
- Owner and admins take (`canTake`); others may only look when `grave.peek` is on (`canPeek`).
- Displays (`GraveDisplayManager`) are an `ItemDisplay` showing the owner's head (skin saved in the grave), an invisible `Interaction` box that takes the clicks (displays have no hitbox) and three centered text displays spawned at one point and offset only by their translation, so they turn around a shared center (only the top, name line is see-through, so a grave can be found through walls), never persisted and respawned on chunk entity load. Every entity carries the grave id in the PDC (`graveOf(entity)`), and `GraveListener` opens the menu on right-click. A repeating task sets the head's next turn every `turnInterval` ticks and the client interpolates it (`turnStep` degrees per step, multiplied onto a quaternion so it never flips; keep the step under 180); the half-second task refreshes the text and respawns lost entities.
- The menu is the inventory layout (armor and off-hand on top, backpack, hotbar), with Take All and Destroy for those who can take. Each slot is its own InvUI `Item` with a structure key from `slotKeys`.
- The Recovery Scroll (`RecoveryScrollManager`) is a `SKULL_BANNER_PATTERN`, made shapeless from Rift Paper and a recovery compass. Using it goes through `GraveManager.recover`, not `ScrollManager.travel`: grave cooldown and warmup (`scrolls.recovery`), one scroll used up on arrival.
- Two options, both default true: `grave.safe-placement` puts a new grave at the death spot when it is safe (`Spots.isSafe`), else at the owner's last safe spot, else the death spot anyway (so a fall puts the grave at the bottom of the cliff); `scrolls.recovery.safe-teleport` makes arrival use that safe spot instead of the grave's own position (only differs when placement is off).
- Arrival is `Spots.near` the grave's safe spot when `scrolls.recovery.safe-teleport` is on and the grave has one, else near the grave. The safe spot is `PositionManager.lastSafe(pl)` at death, saved in the grave (`hasSafe`, `safeX/Y/Z`; older graves have none). Only a spot in the death world counts. If it has been built over, arrival falls back to the death spot. Admin `tp` uses it too.
- The "your grave is at ..." message is sent on respawn, not at death: `create` adds the player to `unannounced`, and `GraveListener.onRespawn` calls `announce(pl)` a tick later.
- Sneak + right-click on a grave takes everything (`GraveMenuManager.fastPickup`) when `grave.allow-fast-pickup` is on and the player `canTake`; anyone else gets the menu. Clicking the experience bottle in the menu takes only the XP (`takeXp`).
- `/sd graves` is admin only and works with graves switched off. For players, `/sd graves` and `list` open `GraveAdminMenuManager`: a list of graves with Destroy All, and per grave a screen to view (back returns to it), teleport, delay (`delay(grave, seconds)`, left click +10m, right click +1h, no effect on graves that never expire) or destroy. The console gets a text list. `view <id>` and `tp <id>` stay; `<id>` is the first 8 characters of the grave's id. `tp` has no warmup.
- Shared helpers: `Spots` (safe landing), `Worlds.name` (dimension names, `dimension.*` in the lang file), `Durations` (`30m`-style config values), `Heads.skinOf` / `Heads.ofPlayer`.

## Menus (`MenuManager`, `WaystoneMenuManager`)
- InvUI 2.3.2 (the line for Paper 26.2), downloaded at runtime by `StardriftLoader`. Keep its version in step with `build.gradle.kts`.
- Build menus from `MenuManager` (`icon`, `button`, `backButton`, `openList`, `openReorder`, `prompt`, `confirm`, `pickItem`, `close`). It opens windows a tick later.
- Every menu takes an `onBack` task for when the player presses Esc (`Reason.PLAYER` only). Pass the previous menu; null only for a root menu.
- Menus tied to a place close when the player walks too far: after opening the root menu from a click, call `MenuManager.watch(pl, subject, location, distance)`. A task every 10 ticks closes the player's window (no `onBack`) beyond the distance or in another world, and forgets the player after two checks with no menu open. Used by waystones (subject `waystone.key()`, `waystone.menu-distance`, `Waystone.center()`) and graves (subject `grave.id`, `grave.menu-distance`, `Grave.location()`), both default 5, 0 turns the distance check off (the subject is still watched). The warp scroll and admin menus have none.
- `MenuManager.closeFor(subject)` closes the menu of everyone watching it. `WaystoneManager.forget` (waystone broken or found stale) and `GraveManager.remove` (expired, destroyed or emptied) call it, so no one keeps a menu for something that is gone.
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

## Migrations (`MigrationManager`, `bases/Migration`, `migrations/`, `commands/MigrateSubcommand`)
- `/sd migrate <target>` (admins, players only) brings data over from another plugin or data pack. `MigrationManager` holds the targets by id (`kawamoods-waystones`); a new one extends `Migration` (`id`, `preview(onCount, onFail)`, `migrate(onDone, onFail)`, both asynchronous), is registered in the manager's constructor, and needs `migrate.target.<id>` and `migrate.warning.<id>` in the lang files.
- `propose` reads the source and shows what was found, then a `[Confirm]` click callback (one use, five minutes). The click re-checks admin and runs one migration at a time. Failures are a `Migration.Failure` holding a lang key (`migrate.error.*`). `migrate` finishes on the main thread, usually after async chunk loads.
- NBT-API is the optional `NBTAPI` plugin (`paper-plugin.yml`, `required: false`). Only classes that touch it (like `KawamoodsStorage`) may import it, so the plugin loads without it; check `isPluginEnabled("NBTAPI")` first.
- Commands go through `utils/Commands.runQuietly(command, onDone)`: it runs them as a `Bukkit.createCommandSender` sender, with `SEND_COMMAND_FEEDBACK` and `LOG_ADMIN_COMMANDS` off in every world, and waits for the command's first feedback (or a timeout) before restoring them and calling `onDone`. Commands like `save-all flush` finish after they return, so anything that needs their result (reading the saved storage) must wait for `onDone`.
- Kawamood's Waystones keeps its data in command storage `pk:waystones`, `database.waystones`, which is only on disk after `save-all flush`; the migration reads `world/data/pk/command_storage.dat`, whose storage `pk:waystones` is at `data.contents.waystones` (the world folder is two folders above the overworld's own, `world/dimensions/overworld`). The confirm step warns that it cannot be undone and to back up first (`migrate.warning.*`). Waystones are registered through `WaystoneManager.register`, ungrouped; the pack's display entities (tag `pk.waystones.waystone`) near them are removed, and the containers at their two blocks (a barrel holding a marker item) are emptied first, as replacing a container drops its contents; the storage is cleared with `data remove storage pk:waystones database.waystones` only if nothing was skipped. Entries already registered are left alone, so it can be run again.
