package com.rubberband75.stonewakerrelics.reaction;

import com.rubberband75.stonewakerrelics.item.RelicPattern;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.TreeMap;
import java.util.random.RandomGenerator;
import org.bukkit.block.BlockFace;

/**
 * Pure geometry: wave derivation and intra-wave ring ordering. No Bukkit types
 * beyond enums, so everything here is unit-testable without a server.
 */
public final class ReactionPlanner {

    public static final List<BlockPosition> FAULT_OFFSETS = List.of(
            new BlockPosition(1, 0, 0), new BlockPosition(-1, 0, 0),
            new BlockPosition(0, 1, 0), new BlockPosition(0, -1, 0),
            new BlockPosition(0, 0, 1), new BlockPosition(0, 0, -1));

    public static final List<BlockPosition> SHATTER_OFFSETS = generateShatterOffsets();

    public static final BlockPosition UP = new BlockPosition(0, 1, 0);
    public static final BlockPosition DOWN = new BlockPosition(0, -1, 0);

    private ReactionPlanner() {
    }

    private static List<BlockPosition> generateShatterOffsets() {
        List<BlockPosition> offsets = new ArrayList<>(26);
        for (int dx = -1; dx <= 1; dx++) {
            for (int dy = -1; dy <= 1; dy++) {
                for (int dz = -1; dz <= 1; dz++) {
                    if (dx != 0 || dy != 0 || dz != 0) {
                        offsets.add(new BlockPosition(dx, dy, dz));
                    }
                }
            }
        }
        return List.copyOf(offsets);
    }

    /**
     * Derives the next wave's candidate positions from the previous wave's
     * successful breaks. Does not mutate {@code visited}; the caller records
     * accepted candidates.
     */
    public static Set<BlockPosition> nextWave(RelicPattern pattern, BlockPosition direction,
            Collection<BlockPosition> frontier, Set<BlockPosition> visited) {
        LinkedHashSet<BlockPosition> out = new LinkedHashSet<>();
        if (pattern == RelicPattern.BORE) {
            for (BlockPosition pos : frontier) {
                BlockPosition candidate = pos.offset(direction);
                if (!visited.contains(candidate)) {
                    out.add(candidate);
                }
            }
            return out;
        }
        List<BlockPosition> offsets = pattern == RelicPattern.FAULT ? FAULT_OFFSETS : SHATTER_OFFSETS;
        for (BlockPosition pos : frontier) {
            for (BlockPosition offset : offsets) {
                BlockPosition candidate = pos.offset(offset);
                if (!visited.contains(candidate)) {
                    out.add(candidate);
                }
            }
        }
        return out;
    }

    /**
     * Tunnel's vertical companion direction: whichever of up/down grows the
     * opening toward the player's own body slice (their feet block and the
     * block above it). {@code playerFeetY} is the Y of the block the player's
     * feet occupy, i.e. one above the block they're standing on.
     */
    public static BlockPosition tunnelCompanionOffset(int minedY, int playerFeetY) {
        return minedY > playerFeetY ? DOWN : UP;
    }

    /**
     * Tunnel's mining direction is always horizontal: this snaps the player's
     * look vector to N/S/E/W by dominant axis, ignoring pitch entirely. Used
     * when the raytraced hit face was vertical (top or bottom of a block) —
     * e.g. the crosshair grazed the exposed top edge of a block that
     * protrudes from the wall — since that face carries no horizontal intent
     * of its own to mine by.
     */
    public static BlockPosition horizontalDirectionFromLook(double lookX, double lookZ) {
        return Math.abs(lookX) >= Math.abs(lookZ)
                ? new BlockPosition(lookX >= 0 ? 1 : -1, 0, 0)
                : new BlockPosition(0, 0, lookZ >= 0 ? 1 : -1);
    }

    /**
     * Level's legal footprint: a two-tall, {@code (2*side+1)}-wide,
     * {@code (forward+1)}-long room — {@code forward} columns ahead of
     * {@code origin} in {@code direction}, plus {@code side} columns to each
     * side along the perpendicular horizontal axis. A plain axis-aligned box,
     * so unlike Tunnel/Stairs it's fully connected by face adjacency alone —
     * every cell is reachable from every other cell within the box.
     */
    public static Set<BlockPosition> levelRegion(BlockPosition origin, BlockPosition direction,
            int forward, int side) {
        BlockPosition perp = new BlockPosition(-direction.z(), 0, direction.x());
        LinkedHashSet<BlockPosition> region = new LinkedHashSet<>();
        for (int f = 0; f <= forward; f++) {
            for (int p = -side; p <= side; p++) {
                BlockPosition column = origin.offset(direction.scale(f)).offset(perp.scale(p));
                region.add(column);
                region.add(column.offset(UP));
            }
        }
        return region;
    }

    /**
     * Tunnel's legal footprint: a two-cell-wide, {@code depth}-long ladder —
     * one cell of the mining line at each step, plus its companion cell one
     * unit over. Computed once at cast time; every wave's candidates are
     * filtered to this set, so nothing outside the walkable shape can ever
     * be proposed.
     */
    public static Set<BlockPosition> tunnelRegion(BlockPosition origin, BlockPosition direction,
            BlockPosition companionOffset, int depth) {
        LinkedHashSet<BlockPosition> region = new LinkedHashSet<>();
        for (int k = 0; k <= depth; k++) {
            BlockPosition core = origin.offset(direction.scale(k));
            region.add(core);
            region.add(core.offset(companionOffset));
        }
        return region;
    }

    /**
     * Which of the three rows of a Stairs column the mined block occupies —
     * 0 = bottom, 1 = middle, 2 = top — decided purely by which face was hit,
     * so it's the same regardless of where the player is standing or how far
     * down their own staircase they are:
     *
     * <ul>
     *   <li>hit from the side (a horizontal face) → the mined block is the
     *       middle; one block above and one below it complete column 0.</li>
     *   <li>hit on top (the block's top face) → the mined block is the
     *       bottom; two more blocks open upward.</li>
     *   <li>hit from below (the block's bottom face) → the mined block is
     *       the top; two more blocks open downward.</li>
     * </ul>
     *
     * <p>Every hit face maps to a valid row, so Stairs always starts a
     * reaction — there's no "unaligned, refuse" case.
     */
    public static int stairsRoleForHitFace(BlockFace hitFace) {
        if (hitFace == BlockFace.UP) {
            return 0;
        }
        if (hitFace == BlockFace.DOWN) {
            return 2;
        }
        return 1;
    }

    /**
     * Stairs' legal footprint: {@code depth + 1} three-cell-tall columns
     * (bottom/middle/top), each one step further in {@code direction} and one
     * block further along {@code verticalStep} than the last — {@link #DOWN}
     * for a descending staircase, {@link #UP} for an ascending one.
     * {@code columnBase} is the bottom cell of column 0, i.e. {@code origin}
     * shifted down by its own {@link #stairsRoleForHitFace}. A column's own
     * three cells always stack upward from its base regardless of
     * {@code verticalStep}: only the shift between columns changes sign.
     */
    public static Set<BlockPosition> stairsRegion(BlockPosition columnBase, BlockPosition direction,
            BlockPosition verticalStep, int depth) {
        LinkedHashSet<BlockPosition> region = new LinkedHashSet<>();
        BlockPosition step = direction.offset(verticalStep);
        for (int k = 0; k <= depth; k++) {
            BlockPosition base = columnBase.offset(step.scale(k));
            region.add(base);
            region.add(base.offset(UP));
            region.add(base.offset(UP).offset(UP));
        }
        return region;
    }

    /**
     * Flood-fills through {@code region} via {@code offsets}-adjacency from
     * the current frontier — the same propagation rule as Fault/Shatter, just
     * bounded to a precomputed shape instead of open-ended. Shared by Tunnel
     * (using {@link #FAULT_OFFSETS}, face adjacency only) and Stairs (using
     * {@link #SHATTER_OFFSETS}, which adds the edge-diagonal step that
     * connects one column straight to the next — see {@link #stairsRegion}).
     * A cell that couldn't break yet (e.g. the origin protrudes from the
     * wall, so its neighbor was already open air) is reached again once the
     * shape reconnects around it — no pattern-specific retry bookkeeping
     * needed.
     */
    public static Set<BlockPosition> regionBoundedWave(Collection<BlockPosition> frontier, Set<BlockPosition> visited,
            Set<BlockPosition> region, List<BlockPosition> offsets) {
        LinkedHashSet<BlockPosition> out = new LinkedHashSet<>();
        for (BlockPosition pos : frontier) {
            for (BlockPosition offset : offsets) {
                BlockPosition candidate = pos.offset(offset);
                if (region.contains(candidate) && !visited.contains(candidate)) {
                    out.add(candidate);
                }
            }
        }
        return out;
    }

    /**
     * Rolls each candidate against {@code chance}, keeping input order. The
     * caller has already recorded every candidate as visited, so a block that
     * fails its roll is permanently skipped — it never breaks and never gets a
     * second roll from another parent.
     */
    public static List<BlockPosition> applyBreakChance(Collection<BlockPosition> candidates,
            double chance, RandomGenerator random) {
        if (chance >= 1.0) {
            return new ArrayList<>(candidates);
        }
        List<BlockPosition> kept = new ArrayList<>(candidates.size());
        for (BlockPosition pos : candidates) {
            if (random.nextDouble() < chance) {
                kept.add(pos);
            }
        }
        return kept;
    }

    /**
     * The shell point of wave {@code waveNumber} (1-based) lying in the mining
     * direction. The ring sweep starts here and burns back across the shell.
     */
    public static BlockPosition poleFor(BlockPosition origin, BlockPosition direction, int waveNumber) {
        return origin.offset(direction.scale(waveNumber));
    }

    /**
     * Orders a wave into deterministic rings by quantized distance from the
     * pole. If quantization produces more than {@code maxRings} buckets, the
     * tail buckets merge into the final ring.
     */
    public static List<List<BlockPosition>> orderIntoRings(Collection<BlockPosition> wave,
            BlockPosition pole, int maxRings) {
        TreeMap<Integer, List<BlockPosition>> buckets = new TreeMap<>();
        for (BlockPosition pos : wave) {
            int ringIndex = (int) Math.round(Math.sqrt((double) pos.distanceSquared(pole)));
            buckets.computeIfAbsent(ringIndex, k -> new ArrayList<>()).add(pos);
        }
        Comparator<BlockPosition> order = Comparator
                .comparingLong((BlockPosition p) -> p.distanceSquared(pole))
                .thenComparingInt(BlockPosition::x)
                .thenComparingInt(BlockPosition::y)
                .thenComparingInt(BlockPosition::z);
        List<List<BlockPosition>> rings = new ArrayList<>();
        for (List<BlockPosition> bucket : buckets.values()) {
            bucket.sort(order);
            if (rings.size() < maxRings) {
                rings.add(bucket);
            } else {
                rings.get(rings.size() - 1).addAll(bucket);
            }
        }
        return rings;
    }
}
