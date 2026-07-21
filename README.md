# Stonewaker Relics

A server-side [Paper](https://papermc.io/) plugin that adds offhand relics which break extra
blocks in delayed, visible waves. Vanilla clients only — no mods, no resource pack required.

Hold a relic in your offhand, mine a block with a pickaxe, shovel, axe, or hoe, and the reaction
ripples outward: each wave shows a cracking preview, then breaks in rings that sweep across the
wave's shell like fire burning across a surface.

## Relics

Every relic is a single, fixed pattern — no tiers, no attunement. Any eligible mineable block
propagates the reaction, regardless of the type of block you mined.

| Pattern | Shape | Max blocks (incl. the one you mined) |
| --- | --- | --- |
| **Tunnel** | One block above the mined block, three more forward | 8 |
| **Ascend** | Two blocks above the mined block, then three more columns climbing forward and up | 12 |
| **Descend** | The two other cells of the mined block's column, then three more columns descending forward and down | 12 |
| **Excavate** | One block up, one left, one right, and two forward — a flat, two-tall room | 18 |

## Crafting

Each relic is a shaped recipe of Amethyst Shards (`A`) and Redstone Dust (`R`). Blank cells must
stay empty. All vanilla ingredients — every recipe is learned and craftable by a vanilla client
with no resource pack.

**Tunnel**

```
. A .
. R .
. R .
```

**Ascend**

```
. . A
. A R
A R R
```

**Descend**

```
A . .
R A .
R R A
```

**Excavate**

```
A A A
R R R
R R R
```

Relics are consumed on use — one relic per reaction, whether it finished naturally or was cut
short. `/stonewaker give` remains available for admins/testing (see below).

## Behavior notes

- Every secondary block is broken **as if you mined it**: Fortune, Silk Touch, Unbreaking,
  durability, drops, and XP all behave vanilla, and other plugins' protection checks run
  for every block.
- **Every relic mines horizontally**, never up or down at the point of impact. Each requires a
  raytraced hit face; if that face is the top or bottom of a block (e.g. the crosshair grazes the
  exposed top edge of a block that protrudes from the wall), the mining direction is taken from
  the player's look yaw instead of that face. At cast time each relic fixes its whole footprint —
  then spreads through that shape by adjacency, so nothing outside the shape can ever break.
  Tunnel and Excavate use face (6-neighbor) adjacency, since both are simple, fully-connected
  shapes; Ascend and Descend use full (26-neighbor) adjacency instead, because their columns
  shear diagonally: a column's cells are edge-adjacent, not face-adjacent, to the next column's
  cells, so face-only adjacency would need extra bridge hops to cross columns at all. A cell that
  can't break yet (e.g. it's already open air, or a block a few steps in that hasn't been reached)
  is simply picked up again once the shape reconnects around it — there's no separate retry
  logic, the geometry itself provides the recovery.
- **Ascend and Descend** always start a reaction; they're separate relics, not a toggle on one,
  because which way is useful is a deliberate choice the player makes before mining, the same way
  choosing Tunnel vs. Excavate already is — not something to infer from context. Every column
  after the first is one block forward and one block up (Ascend) or down (Descend) from the last.
- **Descend** decides which of its origin column's three rows the mined block becomes purely from
  which face was hit, never from where the player is standing. Hit from the side (a horizontal
  face) → it's the middle, with one block opened above and one below to complete the column. Hit
  on top → it's the bottom, opening two blocks upward. Hit from below → it's the top, opening two
  blocks downward.
- **Ascend** always treats the mined block as the floor of its column, regardless of which face
  was hit — ascending is "build a ramp up from where I'm mining," so the mined block is always the
  floor of that ramp, opening two blocks upward from there.
- **Excavate** breaks the block above the mined one first, then carves a flat, two-tall room one
  block to each side and two blocks forward of that column.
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
- **No attunement means no ore-safety net.** Every relic will happily chain through ores, rare
  blocks, or anything else adjacent to your tunnel — the only backstops are the `safety` denylist
  and container/block-entity protection in `config.yml`. See `.context/` for balance notes.
- Containers, spawners, and other block entities are protected by default; denylisted
  blocks (bedrock, portals, command blocks, ...) never break.

## Commands and permissions

```
/stonewaker give <player> <tunnel|ascend|descend|excavate> [amount]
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

## Configuration

See [`src/main/resources/config.yml`](src/main/resources/config.yml). Highlights:

- `activation` — sneak bypass, per-game-mode and per-world toggles
- `reaction` — wave/ring tick delays and total/per-tick block budgets (per reaction and global);
  since every relic's shape is now fixed, `max-blocks-per-reaction` is a safety ceiling, not a
  balance lever
- `preview` — crack-preview radius, per-viewer packet cap, sound
- `ui` — boss bar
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

- Hold-right-click to cancel, with charge-up shown on the boss bar
- `/stonewaker toggle` commands persisted to config
- Optional resource-pack item models

## License

Licensed under the [GNU General Public License v3.0](LICENSE).
