# Changelog

All notable changes to RexGraves are documented in this file.

## [1.1.0] - 2026-12-22

### Added
- `/graves` opens a menu with your graves. Left click follows one, right click teleports to it (`rexgraves.teleport`)
- `/graves track [index|off]`: an arrow and the distance in the action bar. Starts on its own after respawning (`tracking.after-respawn`)
- A message after respawning with the place of the grave
- "Take everything" button and grave info in the loot window (`gui.buttons`)
- Warnings before a grave expires (`settings.expiry-warnings`)
- Limits and expiration per rank: `rexgraves.limit.<number>` and `rexgraves.expire.<seconds>`
- `{cause}` and `{killer}` placeholders, also for PlaceholderAPI
- `settings.killer-access` (off by default): the player who killed the owner can loot the grave right away
- Teleport warmup and cooldown. Teleports now land on a safe spot next to the grave
- `/graves admin open <id>` and `/graves admin return <id>`
- `storage.mysql.table-prefix` for servers that share a database
- Events for other plugins: `GraveCreateEvent`, `GraveOpenEvent`, `GraveRemoveEvent`
- Sounds can also be written as `block.chest.open` or `mypack:grave.open`

### Fixed
- **Item duplication**: a grave that expired or was removed while its window was open dropped its items and still let the player take them
- **Item duplication**: with SQLite or MySQL, an old `graves.yml` was imported again after every restart with an empty database
- **Item loss**: graves that failed to load (broken item, damaged file, database error) were deleted by the next save. They are now left alone, and a damaged `graves.yml` is backed up
- **Item loss**: servers sharing one MySQL database deleted each other's graves
- **Item loss**: the oldest grave was destroyed at the limit even with `expire-action: drop`
- Stored XP now drops too when a grave expires, breaks or explodes
- `max-graves-per-player` did nothing with `remove-oldest-when-full: false`. Now no new grave is made and the items drop
- Taking everything with a few slots already in use no longer shuffles all other items
- Players could store items in a grave
- Staff opening somebody's grave took its XP
- "That grave belongs to..." could show up on your own grave, because one click counts twice
- Graves in worlds that are not loaded no longer expire without dropping their items

## [1.0.2] - 2026-09-24

### Added
- `settings.public-access` (off by default): graves become lootable by anyone after `after-seconds` (default 24h)
- `{public_in}` / `%rexgraves_nearest_public_in%` placeholder and `denied-public-in` message showing when a grave becomes public
- Startup/reload warning when graves would expire before becoming public

## [1.0.1] - 2026-09-19

### Added
- Storage backends: YAML (default), SQLite, and MySQL
- Periodic autosave (`storage.autosave-seconds`, default 30)
- Atomic YAML writes (temp file + replace)
- `blacklisted-death-causes` (empty by default)
- AxGraves converter via `/rexgraves admin convert axgraves [path]`

### Performance
- Saves are coalesced into one write per tick and autosave skips when nothing changed
- Grave items are serialized once when they change, so saves no longer re-serialize every item of every grave
- A failed save (e.g. MySQL down) is retried by the next autosave instead of being treated as written
- SQL storage only upserts changed rows and deletes removed ones instead of rewriting the whole table
- Grave tick skips unloaded graves, and holograms/particles only update when a player is within 64 blocks
- Holograms skip MiniMessage parsing and entity updates when their text did not change
- AxGraves convert reads and parses the file async, and no longer force-loads chunks to spawn visuals
- `/rexgraves admin list <player>` scans offline players async
- Interacting with non-grave armor stands no longer scans every world

### Fixed
- Experience graves now store the player's real total XP (not vanilla death-drop, which is capped at 100)
- Graves stay exactly where the player died (lava, fire, mid-air) instead of being moved to a "safe" spot, which could end up on the Nether roof
- Void deaths place the grave on the same X/Z at the first standable Y above the void
- Out-of-order async saves could overwrite newer grave data with an older snapshot (e.g. restoring already-looted XP/items after a restart)
- Grave GUI changes are saved on every click, not only on close, so a crash with the GUI open cannot duplicate items
- Open grave GUIs are synced and closed on shutdown
- A grave no longer stays locked forever if another plugin cancels opening its GUI
- Duplicate markers/holograms after restarts (visuals are now reconciled when chunk entities load)
- Curse of Vanishing items are destroyed on death like vanilla instead of being stored in the grave
- Items other plugins keep on death (soulbound etc.) stay in the inventory
- XP is not taken into the grave when another plugin keeps the player's level on death
- AxGraves import no longer expires graves instantly (expiry starts from import time)
- AxGraves item decode no longer silently drops every stack
- AxGraves convert on Paper/Purpur 26+ (use ItemStack.deserializeBytes)
- Keep-inventory and disabled-world messages now send on death
- Nearest-grave lookup no longer crashes across worlds
- `protect-from-explosions` is respected (destroy + drop when disabled)

## [1.0.0] - 2026-07-25

### Added
- Death graves that store inventory, armor, and offhand
- Optional experience storage and restore
- Player-head grave markers with MiniMessage holograms
- Right-click loot GUI and auto-loot option
- Grave list, locate, teleport, and compass commands
- Expiration with drop or destroy modes
- Max graves per player and world blacklist
- Owner-only access with admin bypass
- Persistent graves across restarts and chunk loads
- Folia-compatible scheduling
- Hot reload via `/rexgraves reload`
- PlaceholderAPI soft-depend for hologram placeholders
- GitHub release and nightly workflows
