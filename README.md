# 🌍 Eco Stack Manager

![Eco Stack Manager Versions](http://cf.way2muchnoise.eu/versions/Minecraft_1067929_all.svg)

[![Download on CurseForge](http://cf.way2muchnoise.eu/title/1067929.svg)](https://www.curseforge.com/minecraft/mc-mods/eco-stack-manager)
[![CurseForge Downloads](http://cf.way2muchnoise.eu/full_1067929_downloads.svg)](https://www.curseforge.com/minecraft/mc-mods/eco-stack-manager)

[![Download on Modrinth](https://img.shields.io/badge/dynamic/json?labelColor=black&color=grey&label=&query=title&url=https://api.modrinth.com/v2/project/YfTOSsIw&style=flat&logo=modrinth)](https://modrinth.com/mod/eco-stack-manager)
[![Modrinth Downloads](https://img.shields.io/badge/dynamic/json?labelColor=black&color=grey&label=&suffix=%20downloads&query=downloads&url=https://api.modrinth.com/v2/project/YfTOSsIw&style=flat&logo=modrinth)](https://modrinth.com/mod/eco-stack-manager)

[![Report an Issue](https://img.shields.io/badge/dynamic/json?label=Report%20an%20Issue%20%2F%20Bug%20%2F%20Crash%20%2F%20Feature%20Request&labelColor=black&color=grey&query=title&url=https://api.modrinth.com/v2/project/YfTOSsIw&style=flat&logo=github)][issues]
[![Open Issues](https://img.shields.io/github/issues/MarkusBordihn/BOs-Eco-Stack-Manager?style=flat&logo=Github&color=red)](https://github.com/MarkusBordihn/BOs-Eco-Stack-Manager/issues?q=is%3Aopen+%21label%3Aenhancement)
[![Closed Issues](https://img.shields.io/github/issues-closed/MarkusBordihn/BOs-Eco-Stack-Manager?style=flat&logo=Github)](https://github.com/MarkusBordihn/BOs-Eco-Stack-Manager/issues?q=is%3Aclosed)

[![Wiki](https://img.shields.io/badge/dynamic/json?label=Wiki&labelColor=black&color=grey&query=title&url=https://api.modrinth.com/v2/project/YfTOSsIw&style=flat&logo=github)][wiki]

Eco Stack Manager keeps dropped items and XP orbs under control on busy servers. It merges drops,
limits item entities and can pack thousands of items into one pile on the ground. It runs on the
server only and works with vanilla clients on Forge, Fabric and NeoForge.

## ✨ Features

- **Item merging**: Drops of the same item within `collect_radius` merge into one entity. Merges
  never lose items, never reach through walls and keep the younger despawn timer. Drops already
  lying on the ground merge every `resting_merge_interval_seconds`. A short green sparkle shows
  where drops merged (`merge_particles`).
- **Oversized piles** (opt-in): With `oversized_stacks=true`, up to `max_oversized_count` items
  (default 4,096) share one entity, labeled like `Cobblestone ×1,024`. Players and hoppers take
  normal stacks from it, and the pile is saved with the world.
- **Item limits**: Caps item entities per dimension (default 256) and per item type (default 128).
  Only new drops trigger the limits, loading a chunk never removes items. Resting drops merge first,
  then the smallest stacks in the most crowded area go. Piles, container contents, items dropped by
  players, items with data like names or enchantments and drops younger than
  `minimum_removal_age_seconds` are never removed.
- **Decoration stays**: Named, tagged, floating, invulnerable or never-pickup items are left alone.
- **XP orb merging**: Nearby orbs merge and their values add up, so no experience is lost. Orbs
  left lying for 100 minutes are removed. If Clumps is installed, orbs are left to Clumps.
- **Death drop protection**: Items a player drops on death are never merged or removed by the
  limits, and `death_drop_despawn_seconds` sets how long they stay.
- **Despawn times**: `despawn_seconds` sets the despawn time per item, item tag or namespace, from
  seconds up to never.
- **Flexible lists**: Allow, deny and despawn lists accept item names, item tags like
  `#minecraft:logs` and whole mods like `create:*`. Whole dimensions can be skipped.

## ⚖️ Compared to Clumps and Adaptive Performance Tweaks

|                                        | Eco Stack Manager | Clumps | [APT][aptweaks] |
| -------------------------------------- | :---------------: | :----: | :-------------: |
| Merges XP orbs                         |        ✅         |   ✅   |       ✅        |
| Merges dropped items                   |        ✅         |   ❌   |       ✅        |
| Thousands of items in one pile         |        ✅         |   ❌   |       ❌        |
| Protects player death drops            |        ✅         |   ❌   |       ✅        |
| Despawn time per item, tag or mod      |        ✅         |   ❌   |       ❌        |
| Item tags and mod wildcards in lists   |        ✅         |   ❌   |       ❌        |
| `collect` and `compact` commands       |        ✅         |   ❌   |       ❌        |
| Tuning of ticks, spawns and view range |        ❌         |   ❌   |       ✅        |

APT turns off its own item and XP features when Eco Stack Manager is installed, so both mods can
run together.

## 💬 Commands

- `/eco_stack_manager collect [radius]` pulls nearby drops and XP orbs to you.
- `/eco_stack_manager compact` turns items in your inventory into blocks, e.g. 9 iron ingots into
  1 iron block.
- `/eco_stack_manager stats` shows tracked items, XP orbs, piles and the busiest chunks.
- `/eco_stack_manager reload` reloads the configuration.

Permissions and details are on the [Commands][wiki-commands] wiki page.

## ⚙️ Configuration

The settings are in `config/eco_stack_manager/` and can be reloaded with
`/eco_stack_manager reload`. Every option with its default, range and examples is on the
[Configuration][wiki-configuration] wiki page.

## ❓ FAQ

**Can I disable the automatic cleanup?**
Yes. Set `max_number_of_items_per_world` and `max_number_of_items_per_type` to `0`. Merging stays
active.

**What happens to oversized piles if I remove the mod?**
Each pile keeps only its visible stack of up to 64 items, the rest is lost. Pick up or store large
piles before removing the mod.

## 🐛 Report Issues, Bugs, Crashes, or Feature Requests

Report any issues or feature requests using the [issues link][issues]. Your feedback helps improve
the mod!

## ⚖️ License

The [MIT LICENSE](LICENSE.md) applies to the code in this repository. All images, models, and other
assets are explicitly excluded.

[wiki]: https://github.com/MarkusBordihn/BOs-Eco-Stack-Manager/wiki

[wiki-commands]: https://github.com/MarkusBordihn/BOs-Eco-Stack-Manager/wiki/Commands

[wiki-configuration]: https://github.com/MarkusBordihn/BOs-Eco-Stack-Manager/wiki/Configuration

[issues]: https://github.com/MarkusBordihn/BOs-Eco-Stack-Manager/issues

[aptweaks]: https://www.curseforge.com/minecraft/mc-mods/adaptive-performance-tweaks
