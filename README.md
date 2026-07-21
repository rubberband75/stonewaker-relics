# Stonewaker Relics

A server-side [Paper](https://papermc.io/) plugin that adds offhand relics which break extra
blocks in delayed, visible waves. Vanilla clients only — no mods, no resource pack required.

Hold a relic in your offhand, mine a block with a pickaxe, shovel, axe, or hoe, and the reaction
ripples outward: each wave shows a cracking preview, then breaks in rings that sweep across the
wave's shell like fire burning across a surface.

## Relics

Every relic combines a **pattern**, an **attunement**, and a **depth** (e.g.
*Attuned Shatter Relic III*).

| Pattern | Spread | Blocks at depth 3 (max) |
| --- | --- | --- |
| **Bore** | A straight line through the face you mined | 12 (depth × configurable multiplier) |
| **Tunnel** | Like Bore, but 2 blocks tall so you can walk through it | 24 (2 × Bore's total) |
| **Stairs** | Like Tunnel, but 3 blocks tall and each step shifts one block down | 38 (3 × Bore's total + 2) |
| **Stairs Up** | Same as Stairs, but each step shifts one block up | 38 (3 × Bore's total + 2) |
| **Level** | A 2-tall room forward and to both sides of the mined block | 39 (Level III: 3 forward, 2 each side) |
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
- **Tunnel, both Stairs, and Level** always mine horizontally, never up or down. All four
  require a raytraced hit face like Bore; if that face is the top or bottom of a block (e.g.
  the crosshair grazes the exposed top edge of a block that protrudes from the wall), the
  mining direction is taken from the player's look yaw instead of that face. At cast time each
  fixes its whole footprint — Tunnel a two-cell-wide ladder, Stairs a three-cell-tall column
  shifting one block down (or, for Stairs Up, one block up) each step, Level a two-tall box
  extending forward and to both sides — then spreads through that shape by adjacency. Tunnel
  and Level use Fault's 6-neighbor (face) adjacency, since both are simple, fully-connected
  shapes; Stairs uses Shatter's 26-neighbor adjacency instead, because its columns shear
  diagonally: a column's cells are edge-adjacent, not face-adjacent, to the next column's
  cells, so face-only adjacency would need extra bridge hops to cross columns at all. A cell
  that can't break yet (e.g. it's already open air, or a block a few steps in that hasn't been
  reached) is simply picked up again once the shape reconnects around it — there's no separate
  retry logic, the geometry itself provides the recovery.
- **Tunnel** picks its second row (up or down) by comparing the mined block's Y to the block
  your feet occupy: mining at eye level or above opens downward, mining at foot level or
  below opens upward — so the result is always walkable from where you're standing,
  regardless of aim.
- **Stairs and Stairs Up** always start a reaction; they're separate relics, not a toggle on
  one, because which way is useful is a deliberate choice the player makes before mining, the
  same way choosing Bore vs. Tunnel already is — not something to infer from context. Every
  column after the first is one block forward and one block down (Stairs) or up (Stairs Up)
  from the last.
- **Stairs** decides which of the three rows the mined block becomes purely from which face
  was hit, never from where the player is standing. Hit from the side (a horizontal face) →
  it's the middle, with one block opened above and one below to complete column 0. Hit on top
  → it's the bottom, opening two blocks upward. Hit from below → it's the top, opening two
  blocks downward.
- **Stairs Up** always starts at the bottom of column 0, regardless of which face was hit —
  ascending is "build a ramp up from where I'm mining," so the mined block is always the floor
  of that ramp, opening two blocks upward from there.
- **Level** breaks the block above the mined one first, then carves a flat, 2-tall room
  extending forward and symmetrically to both sides of that column. Forward/side reach scales
  with depth: I is 1 forward / 1 each side, II is 2 forward / 1 each side, III is 3 forward /
  2 each side.
- **Shatter is probabilistic**: each candidate block breaks with a configurable chance
  (default 90%) that decays each wave (default ×0.75), so blasts leave jagged, organic
  cavities instead of hollowing out a perfect cube. Skipped blocks are never retried.
- **Sneak while mining** to bypass the relic and break just one block.
- Switching your main-hand item mid-reaction does *not* stop the reaction — but your tool
  breaking does. Moving the relic out of your offhand (press **F**) cancels instantly.
- **Relics are one-time use**: one relic is consumed the moment the reaction ends, whether it
  finished naturally or was cut short (cancelled, tool broke, player disconnected, etc.). It
  checks the offhand first, but pressing **F** to swap hands mid-reaction doesn't spare it —
  that also ends the reaction, and the search falls back to the rest of the inventory (main
  hand included) to consume it there instead. Only if the relic is gone entirely (dropped,
  given away) before the reaction ends does nothing get consumed.
- A boss bar shows reaction progress; nearby players see the same crack previews.
- Containers, spawners, and other block entities are protected by default; denylisted
  blocks (bedrock, portals, command blocks, ...) never break.

## Commands and permissions

```
/stonewaker give <player> <bore|tunnel|stairs|stairs_up|level|fault|shatter> <attuned|unbounded> <depth> [amount]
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
