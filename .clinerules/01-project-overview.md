# Stardrift – Project Overview

Stardrift is a PaperMC 26.2+ plugin (package `dev.huey.stardrift`) that will eventually provide travel and utility features:

- TPA (teleport requests)
- Waystones
- Warp Scrolls (items with durability that teleport to waystones)
- Graves
- similar features

**Current scope: core skeleton, TPA, Waystones (including menus and teleporting) and Warp Scrolls.** Do not implement Graves until asked.

Follow D.R.Y.: put code that other features might reuse in managers or utils.

## Build

- Gradle Kotlin DSL (`build.gradle.kts`). Check it for the Java version and dependencies before adding anything.
- Only use libraries already in use (Paper API with Adventure/MiniMessage and Brigadier; InvUI is declared in `build.gradle.kts`).
- The user builds through IntelliJ. Do not look for Gradle (including `~/.gradle`) or download it or a wrapper.
- `paper-plugin.yml` lives in `src/main/resources`. The project uses it rather than `plugin.yml`.

## Source layout

```
src/main/java/dev/huey/stardrift/
  Stardrift.java        main class: `inst` + static manager fields
  managers/             heavy logic, long names, instances (Config, Translations, Events, Commands, Cooldown, Teleport, Tpa, Waystone, WarpScroll, Menu, WaystoneMenu)
  utils/                thin static wrappers, short names (Trans, Players, Effects)
  bases/                abstract base classes (Subcommand, TargetSubcommand)
  commands/             concrete subcommands (Reload, Tpa, Tpahere, Tpaaccept, Tpadeny, Tpacancel)
  listeners/            Bukkit listeners (PlayerListener, WaystoneListener, WarpScrollListener), registered by EventsManager
src/main/resources/
  paper-plugin.yml, config.yml, waystone-themes.yml, waystone-display.yml, lang/en-us.yml
```
