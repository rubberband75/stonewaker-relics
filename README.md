# Stonewaker Relics

A server-side [Paper](https://papermc.io/) plugin that adds offhand relics which break extra
blocks in delayed, visible waves. Vanilla clients only — no mods, no resource pack required.

Hold a relic in your offhand, mine a block with a pickaxe, and the reaction ripples outward:
each wave shows a cracking preview, then breaks in rings that sweep across the wave's shell
like fire burning across a surface.

## Relics

Every relic combines a **pattern**, an **attunement**, and a **depth** (e.g.
*Attuned Shatter Relic III*).

| Pattern | Spread | Blocks at depth 3 (max) |
| --- | --- | --- |
| **Bore** | A straight line through the face you mined | 12 (depth × configurable multiplier) |
| **Fault** | The six orthogonally adjacent blocks, per wave | 62 |
| **Shatter** | All 26 touching blocks, per wave | 342 |

| Attunement | Rule |
| --- | --- |
| **Attuned** | Only blocks matching the originally mined block spread the reaction |
| **Unbounded** | Any eligible mineable block spreads it |

**Depth** is the number of waves after the block you mined. Server config caps the
effective depth, total blocks, and blocks broken per tick.

## Behavior notes

- Every secondary block is broken **as if you mined it**: Fortune, Silk Touch, Unbreaking,
  durability, drops, and XP all behave vanilla, and other plugins' protection checks run
  for every block.
- **Shatter is probabilistic**: each candidate block breaks with a configurable chance
  (default 90%) that decays each wave (default ×0.75), so blasts leave jagged, organic
  cavities instead of hollowing out a perfect cube. Skipped blocks are never retried.
- **Sneak while mining** to bypass the relic and break just one block.
- Switching your main-hand item mid-reaction does *not* stop the reaction — but your tool
  breaking does. Moving the relic out of your offhand (press **F**) cancels instantly.
- A boss bar shows reaction progress; nearby players see the same crack previews.
- Containers, spawners, and other block entities are protected by default; denylisted
  blocks (bedrock, portals, command blocks, ...) never break.

## Commands and permissions

```
/stonewaker give <player> <bore|fault|shatter> <attuned|unbounded> <depth> [amount]
/stonewaker cancel
/stonewaker reload
/stonewaker debug <on|off>
```

| Permission | Default | Grants |
| --- | --- | --- |
| `stonewaker.use` | everyone | Relic reactions, `/stonewaker cancel` |
| `stonewaker.command.give` | op | `/stonewaker give` |
| `stonewaker.command.reload` | op | `/stonewaker reload` |
| `stonewaker.command.debug` | op | `/stonewaker debug` |

Relics are currently obtained only through `/stonewaker give`; crafting recipes are planned.

## Configuration

See [`src/main/resources/config.yml`](src/main/resources/config.yml). Highlights:

- `activation` — sneak bypass, per-game-mode and per-world toggles
- `reaction` — wave/ring tick delays, max depth, Bore length multiplier, Shatter break
  chance and per-wave decay, total and per-tick block budgets (per reaction and global)
- `preview` — crack-preview radius, per-viewer packet cap, sound
- `ui` — boss bar and action-bar feedback
- `safety` — container/block-entity protection and the material denylist

All values are validated and clamped on load; a bad config cannot produce an unbounded
reaction.

## Installation

1. Download or build `stonewaker-relics-<version>.jar`.
2. Drop it into your server's `plugins/` folder.
3. Restart the server.

Requires **Paper 26.1.2+** and **Java 25**. Spigot is not supported (the plugin relies on
Paper API: `Player#breakBlock`, `sendBlockDamage`, Adventure).

## Building from source

```bash
./gradlew build
```

Requires JDK 25. The jar lands in `build/libs/`. Geometry and planner behavior is covered
by JUnit tests (`./gradlew test`).

## Roadmap

- Crafting / progression recipes
- Material groups for Attuned matching (e.g. ore + deepslate ore)
- Hold-right-click to cancel, with charge-up shown on the boss bar
- `/stonewaker toggle` commands persisted to config
- Optional resource-pack item models

## License

Licensed under the [GNU General Public License v3.0](LICENSE).
