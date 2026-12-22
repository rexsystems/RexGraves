<p align="center">
  <img src=".github/icon.png" alt="RexGraves logo" width="128">
</p>

# RexGraves

Modern death graves for Paper, Purpur, and Folia. When you die, your items (and optional XP) are stored in a protected grave you can reclaim later.

<p>
  <img src="https://img.shields.io/badge/Minecraft-1.20.4%2B-62B47A?style=for-the-badge" alt="Minecraft 1.20.4+">
  <img src="https://img.shields.io/badge/Java-21-blue?style=for-the-badge&logo=openjdk&logoColor=white" alt="Java 21">
  <img src="https://img.shields.io/badge/License-AGPL%20v3-blue?style=for-the-badge" alt="AGPL v3">
</p>

## Features

- **Nothing gets lost.** Inventory, armor, offhand and XP go into the grave, and every item returns to the slot it came from
- **You find it again.** After respawning, an arrow and the distance in the action bar lead to the grave. `/graves` opens a menu with all of them
- **Loot window** with a "take everything" button, or sneak + right click to take it all at once
- Expiration with a warning before it happens. The rest drops, or is destroyed
- Limits and expiration per rank, through permissions
- Teleport with warmup, cooldown and a safe landing spot, never into lava or the void
- Owner-only access. Optionally the killer can loot it right away, or everyone after a while
- Staff can look into a grave, teleport to it, remove it or give it back
- Player-head markers and MiniMessage holograms with death cause and killer
- YAML, SQLite, or MySQL storage with periodic autosave
- Folia support, PlaceholderAPI placeholders and events for developers
- Import from AxGraves

## Storage

Set `storage.type` in `config.yml`:

| Type | Notes |
|------|-------|
| `yaml` | Default. Writes `plugins/RexGraves/graves.yml` atomically |
| `sqlite` | Local `plugins/RexGraves/graves.db` (imports `graves.yml` once, when the database is created) |
| `mysql` | Configure host/database/credentials under `storage.mysql`. Servers that share a database each need their own `table-prefix` |

`storage.autosave-seconds` (default `30`) runs a backup save in addition to saves after create/loot/remove. Set to `0` to disable the timer.

## Requirements

- Java 21
- Paper / Purpur / Folia 1.20.4+

## Installation

1. Drop the JAR into `plugins/`
2. Restart the server
3. Edit `plugins/RexGraves/config.yml`
4. Run `/rexgraves reload`

## Commands

| Command | Description | Permission |
|---------|-------------|------------|
| `/graves` | Menu with your graves | `rexgraves.list` |
| `/rexgraves help` | Show help | `rexgraves.use` |
| `/rexgraves list` | List your graves | `rexgraves.list` |
| `/rexgraves locate` | Locate nearest grave | `rexgraves.locate` |
| `/rexgraves track [index\|off]` | Follow an arrow to a grave | `rexgraves.locate` |
| `/rexgraves tp [index]` | Teleport to a grave | `rexgraves.teleport` |
| `/rexgraves compass [index]` | Point compass to a grave | `rexgraves.compass` |
| `/rexgraves reload` | Reload config | `rexgraves.reload` |
| `/rexgraves admin list [player] [page]` | List all graves or a player's | `rexgraves.admin` |
| `/rexgraves admin open <id>` | Look into any grave. The XP stays in it | `rexgraves.admin` |
| `/rexgraves admin return <id>` | Give a grave back to its owner, wherever they are | `rexgraves.admin` |
| `/rexgraves admin remove <id>` | Remove a grave by id | `rexgraves.admin` |
| `/rexgraves admin tp <id>` | Teleport to any grave | `rexgraves.admin` |
| `/rexgraves admin convert axgraves [path]` | Import AxGraves `data.json` | `rexgraves.admin` |

Aliases: `/rxg`, `/grave`, `/graves`

### Migrating from AxGraves

1. Stop the server (or disable AxGraves) so `plugins/AxGraves/data.json` is on disk
2. Install RexGraves and start
3. Run `/rexgraves admin convert axgraves`
4. Or copy `data.json` to `plugins/RexGraves/axgraves-data.json` / `plugins/RexGraves/import/axgraves-data.json` and convert

Worlds referenced by graves must be loaded.

## Permissions

| Permission | Default |
|------------|---------|
| `rexgraves.use` | true |
| `rexgraves.list` | true |
| `rexgraves.locate` | true |
| `rexgraves.teleport` | op |
| `rexgraves.compass` | true |
| `rexgraves.reload` | op |
| `rexgraves.admin` | op |
| `rexgraves.bypass` | op |
| `rexgraves.break` | op |
| `rexgraves.limit.<number>` | none. Max active graves, `0` = unlimited. The highest one wins |
| `rexgraves.expire.<seconds>` | none. How long graves last, `0` = forever. The longest one wins |

## Placeholders

With PlaceholderAPI: `%rexgraves_count%`, `%rexgraves_has_grave%`, and for the nearest grave `%rexgraves_nearest_<x|y|z|world|id|items|xp|distance|time_left|time_since|public_in|cause|killer>%`.

## For developers

Three events in `me.rexsystems.rexGraves.api`:

- `GraveCreateEvent`: cancel it and the items drop like in vanilla
- `GraveOpenEvent`: cancel it to keep a player out
- `GraveRemoveEvent`: tells you why a grave is gone (looted, expired, replaced, broken, exploded, admin)

## License

GNU Affero General Public License v3.0 - see [LICENSE](LICENSE).

Website: [rexsystems.me](https://rexsystems.me)
