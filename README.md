# Stonewaker Relics

A server-side [Paper](https://papermc.io/) plugin that adds offhand relics which break extra
blocks in delayed, visible waves. Vanilla clients only — no mods, no resource pack required.

Hold a relic in your offhand, mine a block with a pickaxe, shovel, axe, or hoe, and the reaction
ripples outward: each wave shows a cracking preview, then breaks in rings that sweep across the
wave's shell like fire burning across a surface.

## Relics

Every relic is a single pattern — no tiers, no attunement. Any eligible mineable block propagates
the reaction, regardless of the type of block you mined. Each pattern's exact footprint is
**configurable** (see [Shape configuration](#shape-configuration) below); the table shows the
shipped defaults.

| Pattern | Shape | Default width × height × depth, y-offset | Item | Name color |
| --- | --- | --- | --- | --- |
| **Tunnel** | A companion row above/below the mined block (see Vertical mode), extending forward | 1 × 2 × 4, 0 | Miner Pottery Sherd | Green |
| **Ascend** | A staircase climbing forward and up | 1 × 3 × 4, +1 | Shelter Pottery Sherd | White |
| **Descend** | A staircase descending forward and down | 1 × 3 × 4, −1 | Prize Pottery Sherd | Blue |
| **Excavate** | A flat, two-tall room extending forward and to both sides | 3 × 2 × 3, 0 | Flow Pottery Sherd | Red |

Each relic's base item is a Pottery Sherd, repurposed purely for its distinct built-in icon — no
vanilla sherd mechanics apply to a relic (it's identified by a PDC tag, not by material, so a real
sherd you dig up never gets mistaken for one, and a relic could in principle be fed into a
Decorated Pot recipe like any reused vanilla material could feed into some unrelated recipe). The
name color matches its boss-bar color during a reaction.

**Every relic also has a second activation: Fill.** Combine a relic with a stack of a whitelisted
block in an anvil (`fill.enabled: true` by default) and each click spends one relic to enchant up
to that relic's own configured `depth` blocks from the stack — see
[Fill-enchanting](#fill-enchanting) below. Place one of the resulting enchanted blocks and the
reaction keeps placing more of the same block outward from there, drawn from the rest of that
stack: a staircase for Ascend/Descend (climbing for Ascend, sinking for Descend, per that relic's
own `y-offset`, `height` forced to 1 — a staircase is just the floor you walk on, not a carved
cavity), or a flood-filled tunnel/chamber for Tunnel/Excavate using that pattern's full
width/height/depth — the same shape mining would carve, built instead of dug. Useful for crossing a
gap, or building back what a mining chain ran out of rock to carve through. There's no permission
for this — `fill.enabled` is a single server-wide switch, not per-player. See
[Shape configuration](#shape-configuration) below for the general shape model, and Behavior notes
for how it decides when to stop.

## Shape configuration

Every pattern shares the same underlying shape: `depth` columns stepping forward from the mined
block, each a `width x height` cross-section centered on the mining line, shifting `y-offset`
blocks vertically per column (0 = flat, like Tunnel/Excavate by default; nonzero = a staircase,
like Ascend/Descend by default — nothing stops you from giving Tunnel a slope, or widening Ascend
into a staircase you can walk up side by side).

Configurable two ways, and both take effect immediately without a restart:

- **`config.yml`**, under `patterns:` (see the file for the full block with comments).
- **In-game**: `/stonewaker config pattern <tunnel|ascend|descend|excavate> [width|height|depth|y-offset] [value]`.
  Run with just a pattern name to see its current values and total block count; add a field and a
  value to change it. `width` is always forced to the nearest odd number (every column is centered
  on the mining line, so there's no center cell for an even width) and every dimension is clamped
  to a sane range — a bad value is adjusted rather than rejected outright, and the command tells you
  if it adjusted what you asked for.

There's no fixed "max blocks" per pattern anymore — the total is just `width x height x depth`,
recalculated live from whatever's currently configured. `reaction.max-blocks-per-reaction` remains
a safety ceiling independent of this; raise it if you grow a pattern enough to exceed it.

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
A R R
. A R
. . A
```

**Excavate**

```
A A A
R R R
R R R
```

Relics are consumed on use — one relic per reaction, whether it finished naturally or was cut
short. `/stonewaker give` remains available for admins/testing (see below).

Descend's grid is a *vertical* flip of Ascend's, not the horizontal mirror you'd expect from the
two staircase directions — vanilla Minecraft auto-matches a shaped recipe against its horizontal
mirror too (the reason Shears' diagonal works from either corner), so an exact horizontal mirror
of Ascend would craft as the same recipe and only one of the two would ever be obtainable. The
vertical flip keeps the same diagonal "staircase" look and the same 3 Amethyst + 3 Redstone cost
without colliding.

## Fill-enchanting

Put a relic in an anvil's first slot and a stack of a whitelisted block (`fill.allowed-blocks` —
default: Dirt, Cobblestone, Cobbled Deepslate) in the second, and the anvil previews a stack of
that same block, Fill-enchanted for the relic's pattern. Each time you take the result: one relic
is spent, and up to that relic's own configured `depth` (see [Shape configuration](#shape-configuration)
above) blocks come off the material stack to become the enchanted output — whichever is smaller if
the material stack has less than `depth` left. Put in two full stacks — 16 relics, 64 blocks — and
each click consumes one relic and one `depth`-sized bite of the material stack, so repeated clicks
convert the whole thing batch by batch. This is a fully custom recipe, not vanilla repair math, so
it's free (no XP levels charged) and doesn't interact with vanilla anvil uses (renaming, repairing,
enchanted-book merging) at all — those keep working normally, on the same anvil, when the two slots
don't hold a relic and an allowed material.

Placing a Fill-enchanted block anywhere legal starts the reaction described in
[Relics](#relics) above — no offhand relic needed, since this stack already spent its relic at the
anvil. The block's own material is untouched by enchanting (only its name/lore/a hidden tag
change), so it still places, textures, and behaves as the real block.

## Behavior notes

- Every secondary block is broken **as if you mined it**: Fortune, Silk Touch, Unbreaking,
  durability, drops, and XP all behave vanilla, and other plugins' protection checks run
  for every block. Each one also lets off a small amethyst-purple, shimmering particle burst
  the instant it resolves — broken (mining) or placed (filling) — matching the relics' own
  enchantment glint. Toggle with `preview.reaction-particles` (default `true`, also settable
  in-game via `/stonewaker config particles <true|false>`, no restart needed), independent of
  `preview.enabled` since it's a per-block flourish, not part of the crack-overlay system.
- **`tools.need-correct-tool`** (default `true`) makes secondary blocks respect vanilla tool-tier
  rules: a block only breaks if the tool currently in your main hand could actually harvest it
  normally (a wooden pickaxe can't break obsidian, chain-mining or not). Checked live per block
  against whatever's in hand *at that moment*, so switching tools mid-reaction changes what can
  break from that point on, same as it already does for drops and durability. Set to `false` to
  restore the old behavior, where a relic breaks anything its shape reaches regardless of tool.
- **Every relic mines horizontally**, never up or down at the point of impact. Each requires a
  raytraced hit face; by default (`direction.mining: block-face`) the mining direction is the
  opposite of that face — continuing into the wall you're mining — falling back to the player's
  look yaw only if the face itself is vertical (e.g. the crosshair grazes the exposed top edge of
  a block that protrudes from the wall), since a vertical face carries no horizontal intent. Set
  `direction.mining: look-direction` (or `/stonewaker config direction mining look-direction`
  in-game) to always mine the direction you're facing instead, regardless of which face you hit.
  At cast time each relic fixes its whole footprint —
  then spreads through that shape by adjacency, so nothing outside the shape can ever break. A flat
  shape (`y-offset: 0`, like Tunnel/Excavate by default) uses face (6-neighbor) adjacency, since
  it's simple and fully connected; a sloped shape (nonzero `y-offset`, like Ascend/Descend by
  default) uses full (26-neighbor) adjacency instead, because its columns shear diagonally: a
  column's cells are edge-adjacent, not face-adjacent, to the next column's, so face-only adjacency
  would need extra bridge hops to cross columns at all. A cell that can't break yet (e.g. it's
  already open air, or a block a few steps in that hasn't been reached) is simply picked up again
  once the shape reconnects around it — there's no separate retry logic, the geometry itself
  provides the recovery.
- **Ascend and Descend** always start a reaction; they're separate relics, not a toggle on one,
  because which way is useful is a deliberate choice the player makes before mining, the same way
  choosing Tunnel vs. Excavate already is — not something to infer from context. Each one's
  `y-offset` (+1 for Ascend, −1 for Descend by default) is how many blocks its column shifts
  vertically per forward step.
- **Descend** decides which row of its origin column (bottom, middle, or top — rounding down for
  an even configured height) the mined block becomes, purely from which face was hit, never from
  where the player is standing: hit from the side (any horizontal face) → the middle row; hit on
  top → the bottom row; hit from below → the top row.
- **Ascend** always treats the mined block as the floor of its column, regardless of which face
  was hit — ascending is "build a ramp up from where I'm mining," so there's nothing to infer.
- **Filling** activates the same way mining does, just off a placement instead of a break: place a
  Fill-enchanted block (see [Fill-enchanting](#fill-enchanting) above) and it continues placing
  outward, `ring-delay-ticks` apart, at the same pace mining breaks blocks — a staircase for
  Ascend/Descend, a flood-filled tunnel/chamber for Tunnel/Excavate. Filling's travel direction
  defaults to `direction.fill: look-direction` — the direction you're facing, regardless of which
  face you placed against — the opposite default from mining, and deliberately so: it's what lets
  filling behave like vanilla stairs, where clicking the side of a neighboring block still extends
  the direction you're walking rather than whichever way that block's face happens to point. Set
  `direction.fill: block-face` (or `/stonewaker config direction fill block-face` in-game) to
  derive it from the placed-against face instead, matching mining's default. Each placement fires a
  real placement event, so other plugins' protection checks see and can cancel it, same as every
  mined block already does. It stops when the held stack runs out, you switch to something else, or
  the next step is already solid ground — that last one is a clean, natural finish (the fill
  reconnected with existing terrain), not an error. Each placed block shows up cracked and heals
  back to clean over `wave-delay-ticks`, the mirror image of the crack-then-break preview mining
  uses. `fill.enabled` itself is also controllable in-game via `/stonewaker config fill enabled
  <true|false>`, no restart needed. In creative mode, filling never consumes the placed material,
  the same exemption relics themselves already get. No relic is reserved or consumed by a fill
  reaction itself — that already happened at the anvil that enchanted the stack.
- **Excavate** breaks its companion block first (see Vertical mode below), then carves a flat room
  extending forward and to both sides, per its configured width/height/depth.
- **Vertical mode** controls which way Tunnel and Excavate's companion layer opens — the block
  above/below the one you mined. `/stonewaker config vertical <auto|always-up|always-down>` sets your own
  preference; it's per-player and persists across sessions. `auto` (the default) compares the
  mined block's height to your own: mining at or above eye level opens the companion layer
  downward, toward you; mining at or below foot level opens it upward — so the result is always
  walkable from where you're standing, regardless of aim. `always-up`/`always-down` skip that
  comparison and always pick one side. This setting has no effect on Ascend or Descend, whose
  staircase direction is a property of the relic itself, not the player.
- **Sneaking** gates the relic — which way depends on `activation.must-sneak` in `config.yml`.
  By default (`false`) sneaking *bypasses* the relic, so sneak-mining always breaks just one
  block; set it `true` to flip this so sneaking is *required* to trigger the relic instead, and
  standing normally just breaks one block.
- **Multiple reactions can run at once** — e.g. start a Tunnel on each side of a two-wide
  staircase, or fill from two different placements out of the same Fill-enchanted stack at once.
  They tick and break independently, interlacing tick by tick rather than running one at a time to
  completion. Each concurrent *mining* reaction needs its own relic: starting one reserves a relic
  from the offhand stack, and that reservation lasts only until its first secondary block breaks —
  from then on the relic's already consumed and the smaller stack itself is the only bookkeeping
  left. A concurrent *fill* reaction reserves nothing — its relic was already spent at the anvil, so
  the only limit is the enchanted stack in hand. `reaction.max-concurrent-reactions` caps how many a
  single player can have going at once, mining and filling combined (default 4); set it to `1` to
  restore the original one-at-a-time behavior. In creative mode a mining reaction's reservation is
  skipped entirely, since a creative relic is never actually consumed — otherwise it would stay
  "reserved" against your current stack size for a job's whole lifetime, capping concurrency at
  however many relics you happen to be holding instead of at `max-concurrent-reactions`. Survival
  still needs one physical relic per concurrent mining reaction.
- **Every active reaction shares your one main hand.** Your tool breaking, switching to something
  outside the enabled tool categories (`tools.enabled-categories`), or — for a fill reaction —
  running out of the enchanted stack or switching away from it, stops every reaction you currently
  have running at once, not just one — each wherever it individually got to. `/stonewaker cancel`
  does the same. Swapping your offhand item (e.g. pressing **F**) no longer affects a running
  reaction either way.
- **Relics are one-time use, but not spent up front.** A relic is consumed the moment its
  reaction's *first secondary block* successfully breaks, not when you mine the original block and
  not when the reaction ends. If the block you mine turns out to have no eligible neighbors at all
  (chain immediately dead-ends), the relic is never touched — a one-time buffer against wasting one
  on a spot that can't actually chain. Consumption checks the offhand first, falling back to the
  rest of the inventory (main hand included) if the relic's been moved by the time it's needed;
  only if it's gone entirely (dropped, given away) before then does nothing get consumed.
- **Creative players never lose a relic**, same as vanilla creative mode never costs you the tool
  or blocks involved in breaking something — the reaction still runs and still respects every other
  rule (tool category, tool tier, budgets), only the consumption step (and, for concurrent
  reactions, the offhand-stack reservation described above) is skipped.
- A boss bar shows reaction progress; nearby players see the same crack previews.
- **No attunement means no ore-safety net.** Every relic will happily chain through ores, rare
  blocks, or anything else adjacent to your tunnel — the only backstops are the `safety` denylist
  and container/block-entity protection in `config.yml`. See `.context/RELICS.md` for balance notes.
- Containers, spawners, and other block entities are protected by default; denylisted
  blocks (bedrock, portals, command blocks, ...) never break.
- **`safety.protect-liquid-neighbors`** (default `true`) skips a block, in any pattern, if a liquid
  *source* block (not flowing/falling liquid) sits next to it or directly above it — the two spots
  a source could flow into once that block opens up. Stops a chain reaction from accidentally
  draining a lava lake or water source into the tunnel. Set to `false` to restore the old
  behavior, where a relic breaks straight through regardless of what's next to it.

## Commands and permissions

```
/stonewaker give <player|@selector> <tunnel|ascend|descend|excavate> [amount]
/stonewaker cancel
/stonewaker reload
/stonewaker config vertical <auto|always-up|always-down>
/stonewaker config pattern <pattern> [width|height|depth|y-offset] [value]
/stonewaker config debug <on|off>
/stonewaker config fill enabled <true|false>
/stonewaker config particles <true|false>
/stonewaker config direction <mining|fill> <block-face|look-direction>
```

`give`'s target accepts a literal player name/UUID or a vanilla target selector — `@p` (nearest),
`@a` (everyone online), `@r` (random online player), `@s` (command executor), or any other
selector the server accepts (e.g. `@a[distance=..10]`), narrowed to players since giving a relic
needs a player inventory. A selector matching several players gives each of them their own stack.

| Permission | Default | Grants |
| --- | --- | --- |
| `stonewaker.use` | everyone | Relic reactions, `/stonewaker cancel`, `/stonewaker config vertical` |
| `stonewaker.command.give` | op | `/stonewaker give` |
| `stonewaker.command.config.pattern` | op | `/stonewaker config pattern` |
| `stonewaker.command.reload` | op | `/stonewaker reload` |
| `stonewaker.command.config.debug` | op | `/stonewaker config debug` |
| `stonewaker.command.config.fill` | op | `/stonewaker config fill` |
| `stonewaker.command.config.particles` | op | `/stonewaker config particles` |
| `stonewaker.command.config.direction` | op | `/stonewaker config direction` |

## Configuration

See [`src/main/resources/config.yml`](src/main/resources/config.yml). Highlights:

- `patterns` — each relic's width/height/depth/y-offset; see
  [Shape configuration](#shape-configuration) above
- `direction` — where mining and filling each get their travel direction from (`block-face` or
  `look-direction`); defaults differ per mode, see Behavior notes above
- `activation` — sneak gate (`must-sneak`), per-game-mode and per-world toggles
- `reaction` — wave/ring tick delays (`wave-delay-ticks`/`ring-delay-ticks`, the main knobs for how
  fast or slow a reaction feels — see the comments in `config.yml`), total/per-tick block budgets
  (per reaction and global), and `max-concurrent-reactions` (how many reactions one player can run
  at once); `max-blocks-per-reaction` is a safety ceiling independent of pattern size, not a balance
  lever
- `preview` — crack-preview radius, per-viewer packet cap, sound, and the per-block particle burst
  (`reaction-particles`)
- `ui` — boss bar
- `tools` — which tool categories activate (and keep alive) a relic reaction, and whether
  secondary blocks require the correct tool tier to break (`need-correct-tool`)
- `fill` — whether Fill-enchanting and placing Fill-enchanted blocks is available at all (`enabled`,
  default `true` — also toggleable in-game via `/stonewaker config fill enabled <true|false>`) and
  which blocks may be Fill-enchanted at an anvil (`allowed-blocks`)
- `safety` — container/block-entity protection, liquid-source-neighbor protection, and the
  material denylist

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
