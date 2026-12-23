# Stardrift

**The ultimate teleportation companion for PaperMC.**

Stardrift brings the travel and utility features a survival server needs into one lightweight plugin: teleport requests, waystones, warp scrolls and graves. Each feature can be switched off on its own, so you only run what you want.

- **TPA**: ask to teleport to a player, or ask them to come to you.
- **Waystones**: craftable, decorated teleport points with menus, groups and visibility settings.
- **Scrolls**: consumable items that teleport you to a waystone, back to where you were, to your spawn or to your grave.
- **Graves**: your items and experience are kept safe when you die.

## Requirements

- Paper **26.2** or newer
- Java **25**

InvUI (used for the menus) is downloaded automatically the first time the server starts, so the server needs internet access at that point.

## Features

### TPA

| Command | What it does |
| --- | --- |
| `/tpa <player>` | Ask to teleport to another player |
| `/tpahere <player>` | Ask a player to teleport to you |
| `/tpahere *` | Ask every visible player at once |
| `/tpaaccept <player>` | Accept a request |
| `/tpadeny <player>` | Deny a request |
| `/tpacancel <player>` | Withdraw a request you sent |

- Requests have clickable **Accept** and **Deny** buttons in chat.
- Requests expire after a configurable time.
- Teleports have a warmup and a cooldown. Moving too much during the warmup restarts or cancels the teleport.

### Waystones

- Craft a waystone from an **ender eye**, a **lodestone** and a row of the theme's material, then place it anywhere.
- **10 themes**: andesite, sand, nether, mossy, deepslate, copper, prismarine, tuff, red sand and quartz.
- Right-click a waystone to open its menu: pick a destination, rename it, change its visibility, or manage groups.
- **Visibility**: *public*, *discoverable* (listed after you click on it) or *private*.
- **Groups** keep waystones organized, with their own icons. Admins can reorder them.
- **Protection**: optionally limit who can break a waystone to its owner and admins.
- Waystones keep their name, visibility and settings when you break them and place them again.
- Right-click a waystone with a **compass** to link it. The compass points to the waystone, and starts spinning if the waystone is destroyed.

### Scrolls

Every scroll is crafted from **Rift Paper** (Paper + Ender Pearl) plus one more item. Recipes are shapeless (the ingredients can go anywhere in the crafting grid), and the Rift Paper tooltip lists what makes which scroll. Scrolls have a warmup and a cooldown, and are used up on arrival. A cancelled teleport costs nothing.

| Scroll | Recipe | Effect |
| --- | --- | --- |
| **Rift Paper** | Paper + Ender Pearl | Does nothing by itself, but is the base of every scroll |
| **Warp Scroll** | Rift Paper + Compass | Opens a menu of waystones and teleports you to the one you pick |
| **Rewind Scroll** | Rift Paper + Clock | Takes you back to the last place you teleported from, then the one before it, and so on |
| **Spawn Scroll** | Rift Paper + any Bed | Teleports you to your respawn point, or the world spawn |
| **Recovery Scroll** | Rift Paper + Recovery Compass | Teleports you to your latest grave |

### Graves

- When you die, your items and a share of your experience are stored in a grave instead of dropping on the ground.
- The grave appears as a floating head of the owner with a name label, and can be found through walls.
- Right-click it to open a menu laid out like your inventory. Take single stacks, **Take All**, or just the experience.
- **Sneak + right-click** takes everything at once (can be turned off).
- Items go back to the slot they came from when possible.
- The grave timer starts when you **respawn**, so being away from the keyboard on the death screen doesn't cost you your stuff. When it runs out, the contents drop at the grave. The timer pauses while anyone has the grave's menu open (can be turned off).
- Other players can look into your grave, but not take anything from it (can be turned off).
- A new grave is placed at the last safe spot you stood on instead of in lava or the void (can be turned off).

## Commands

The main command is `/stardrift`, with the alias `/sd`. Running it without arguments shows the version and the commands you can use.

| Command | Permission | Description |
| --- | --- | --- |
| `/sd reload` | `stardrift.admin` | Reloads `config.yml` and the language file |
| `/sd give <id> [amount]` | `stardrift.admin` | Gives plugin items: `rift-paper`, `warp-scroll`, `rewind-scroll`, `spawn-scroll`, `recovery-scroll` and `waystone-<theme>` |
| `/sd migrate <target>` | `stardrift.admin` | Brings over data from another plugin or data pack after you confirm. Targets: `kawamoods-waystones` (see below) |
| `/graves` (or `/sd graves`) | `stardrift.admin` | Opens the admin menu to view, teleport to, delay or destroy any grave |

The TPA commands above are available to everyone.

## Permissions

Stardrift keeps it simple, with only one permission:

| Permission | Default | Description |
| --- | --- | --- |
| `stardrift.admin` | OP | Administrative access: edit any waystone, manage graves, give items and reload |

## Configuration

Everything is configured in `plugins/Stardrift/config.yml`, and applied with `/sd reload`. A few examples:

```yaml
tpa:
  enabled: true
  timeout: 60          # seconds before a request expires
  tpa:
    cooldown: 10
    warmup: 3

waystone:
  enabled: true
  cooldown: 10
  warmup: 3
  menu-distance: 5.0   # the menu closes when you walk further away. 0 turns it off

scrolls:
  rewind:
    history: 10        # how many places are remembered

grave:
  enabled: true
  expiry: 30m          # 30m, 1h30m, 2d... or "never"
  retain-xp: 80%
  peek: true
  allow-fast-pickup: true
  safe-placement: true
```

Every feature (`tpa`, `waystone`, `grave` and the `scrolls` `warp`, `rewind`, `spawn` and `recovery`) has its own `enabled` option. Switching a feature off stops new use, but doesn't delete what already exists: placed waystones stay in the world and existing graves can still be opened.

### Migrating

`/sd migrate kawamoods-waystones` brings over the waystones of the Kawamood's Waystones data pack. It shows how many it found and waits for you to click **Confirm**. Each waystone keeps its variant, owner, name, visibility, protection and who discovered it, and goes into *Ungrouped*. Its blocks are replaced, the pack's display entities are removed, and the pack's storage is cleared afterwards (unless some could not be migrated). It needs the [NBT-API](https://modrinth.com/plugin/nbtapi) plugin installed.

### Translations

All messages are in `plugins/Stardrift/lang/<locale>.yml` and use [MiniMessage](https://docs.advntr.dev/minimessage/format.html). Copy the `en-us.yml` to a new name, such as `de-de.yml`, and set `language: de-de` in `config.yml` to add your own language. Missing keys fall back to the bundled English text.

## Known issues

- **Waystones can turn black when boxed in.** The waystone's decorations are display entities, which take their light level from the blocks around them. If the blocks next to the bottom of a waystone are all solid, the waystone looks completely dark. So, keep at least one side open, or if you really want to bury the bottom, add a light source below.  
  Several workarounds were tried:
    - Spawning the parts at different heights - made it black elsewhere
    - Constantly moving the anchor to open sides - flickered
    - Using glass as the top block - broke the break time, particles and sounds

If you have solutions to fix the above, suggestions and pull requests are very welcome!

## About this project

Most of the code in Stardrift was written by [Claude](https://claude.com/claude-code), an AI coding assistant made by Anthropic. I mainly reviewed the code, tested it and decided what the plugin should do. If you find a bug, please report it.

## License

Released under the [Artistic License 2.0](LICENSE.md).
