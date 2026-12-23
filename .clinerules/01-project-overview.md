# Stardrift – Project Overview

Stardrift is a PaperMC 26.2+ plugin (package `dev.huey.stardrift`) that will eventually provide travel and utility features:

- TPA (teleport requests)
- Waystones
- Scrolls (consumable items crafted from Rift Paper that teleport to waystones, graves and more)
- Graves
- similar features

**Current scope: core skeleton, TPA, Waystones (including menus and teleporting), Rift Paper and the Warp, Rewind, Spawn and Recovery Scrolls, and Graves.** Each of TPA, waystones, the four scroll kinds (recovery also needs graves) and graves has an `enabled` option in `config.yml`.

Follow D.R.Y.: put code that other features might reuse in managers or utils.

## Build

- Gradle Kotlin DSL (`build.gradle.kts`). Check it for the Java version and dependencies before adding anything.
- Only use libraries already in use (Paper API with Adventure/MiniMessage and Brigadier; InvUI is declared in `build.gradle.kts`; NBT-API as the optional `NBTAPI` plugin, for migrations only).
- The user builds through IntelliJ. Do not look for Gradle (including `~/.gradle`) or download it or a wrapper.
- `paper-plugin.yml` lives in `src/main/resources`. The project uses it rather than `plugin.yml`.

## Source layout

```
src/main/java/dev/huey/stardrift/
  Stardrift.java        main class: `inst` + static manager fields
  managers/             heavy logic, long names, instances (Config, Translations, Events, Commands, Cooldown, Teleport, Tpa, Waystone, Position, WarpScroll, RecoveryScroll, RewindScroll, SpawnScroll, RiftPaper, Give, Migration, Grave, GraveDisplay, Menu, WaystoneMenu, GraveMenu, GraveAdminMenu)
  utils/                thin static helpers, short names (Trans, Players, Effects, Heads, Items, Spots, Worlds, Durations, Xp, Recipes)
  bases/                abstract base classes (Subcommand, TargetSubcommand, Migration, ScrollManager, ScrollListener)
  commands/             concrete subcommands (Reload, Graves, Give, Migrate, Tpa, Tpahere, Tpaaccept, Tpadeny, Tpacancel)
  migrations/           concrete migrations (KawamoodsWaystones, with KawamoodsStorage reading its NBT), registered by MigrationManager
  listeners/            Bukkit listeners (PlayerListener, WaystoneListener, WarpScrollListener, GraveListener, RecoveryScrollListener, RewindScrollListener, SpawnScrollListener, RiftPaperListener), registered by EventsManager
src/main/resources/
  paper-plugin.yml, config.yml, waystone-themes.yml, waystone-display.yml, lang/en-us.yml
```
