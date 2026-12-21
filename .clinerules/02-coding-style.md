# Coding Style & Rules

- 2-space indentation.
- Self-documenting code. Comment only where the logic isn't obvious.
- Use `public` for classes, methods and fields so access stays simple and direct.
- **Never pass the plugin instance through constructors.** Use `Stardrift.inst`.
- Managers are static fields on `Stardrift` (`Stardrift.configManager`, `Stardrift.translationsManager`, `Stardrift.eventsManager`, `Stardrift.commandsManager`).
- No `SHOUTING_SNAKE_CASE`. Name constants in camelCase like any variable (e.g. `defaultLocale`). IDE colors already tell them apart.
- Abbreviations: **player → `pl`**, **event → `ev`** (e.g. `Player pl`, `PlayerJoinEvent ev`).
- Managers: long names, instance classes, hold the heavy logic.
- Utils: short names, `final`, private constructor, all static, delegating to managers (e.g. `Trans` → `Stardrift.translationsManager`).
- Bases: abstract classes for future extension.
- Match the existing code's conventions and verify the build compiles after changes.
