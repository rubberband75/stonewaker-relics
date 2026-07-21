package com.rubberband75.stonewakerrelics.reaction;

import com.rubberband75.stonewakerrelics.item.RelicPattern;
import com.rubberband75.stonewakerrelics.player.VerticalPreference;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.TreeMap;
import org.bukkit.block.BlockFace;

/**
 * Pure geometry: fixed per-pattern region shapes and intra-wave ring
 * ordering. No Bukkit types beyond enums, so everything here is
 * unit-testable without a server.
 */
public final class ReactionPlanner {

    /** Six face-adjacent neighbor offsets. */
    public static final List<BlockPosition> FACE_OFFSETS = List.of(
            new BlockPosition(1, 0, 0), new BlockPosition(-1, 0, 0),
            new BlockPosition(0, 1, 0), new BlockPosition(0, -1, 0),
            new BlockPosition(0, 0, 1), new BlockPosition(0, 0, -1));

    /** All 26 neighbor offsets, including edges and corners. */
    public static final List<BlockPosition> ALL_NEIGHBOR_OFFSETS = generateAllNeighborOffsets();

    public static final BlockPosition UP = new BlockPosition(0, 1, 0);
    public static final BlockPosition DOWN = new BlockPosition(0, -1, 0);

    private static final BlockPosition CANONICAL_ORIGIN = new BlockPosition(0, 0, 0);
    private static final BlockPosition CANONICAL_DIRECTION = new BlockPosition(1, 0, 0);

    /** Tunnel: blocks forward beyond the mined column, not counting the mined column itself. */
    private static final int TUNNEL_FORWARD_STEPS = 3;

    /** Ascend/Descend: columns beyond the mined column, not counting the mined column itself. */
    private static final int STAIRCASE_FORWARD_STEPS = 3;

    /** Excavate: columns forward beyond the mined column. */
    private static final int EXCAVATE_FORWARD = 2;

    /** Excavate: columns to each side of the mined column. */
    private static final int EXCAVATE_SIDE = 1;

    private ReactionPlanner() {
    }

    private static List<BlockPosition> generateAllNeighborOffsets() {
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
     * Every relic's fixed legal footprint, computed once at cast time. Every
     * wave's candidates are filtered to this set, so nothing outside the
     * shape can ever be proposed. {@code hitFace} is only consulted for
     * {@link RelicPattern#DESCEND}, to decide which row of its origin column
     * the mined block occupies. {@code companionOffset} (see
     * {@link #resolveCompanionOffset}) is only consulted for
     * {@link RelicPattern#TUNNEL} and {@link RelicPattern#EXCAVATE}, to
     * decide which way their second vertical layer opens. Pass any
     * horizontal face and either offset when computing a pattern's shape
     * without a real mining event (see {@link #maxBlocks}) — neither affects
     * the resulting block count, only which cells are chosen.
     */
    public static Set<BlockPosition> regionFor(RelicPattern pattern, BlockPosition origin,
            BlockPosition direction, BlockFace hitFace, BlockPosition companionOffset) {
        return switch (pattern) {
            case TUNNEL -> tunnelRegion(origin, direction, companionOffset, TUNNEL_FORWARD_STEPS);
            case ASCEND -> stairsRegion(origin, direction, UP, STAIRCASE_FORWARD_STEPS);
            case DESCEND -> {
                int role = stairsRoleForHitFace(hitFace);
                yield stairsRegion(origin.offset(0, -role, 0), direction, DOWN, STAIRCASE_FORWARD_STEPS);
            }
            case EXCAVATE -> levelRegion(origin, direction, EXCAVATE_FORWARD, EXCAVATE_SIDE, companionOffset);
        };
    }

    /**
     * Resolves a player's {@link VerticalPreference} into a concrete
     * companion direction for Tunnel/Excavate. {@code ALWAYS_UP}/
     * {@code ALWAYS_DOWN} are unconditional. {@code AUTO} compares the mined
     * block's Y to the Y of the block the player's own feet occupy: mining
     * at or above eye level opens downward, toward the player's own body;
     * mining at or below foot level opens upward — so the result is always
     * walkable from where the player is standing, regardless of aim.
     */
    public static BlockPosition resolveCompanionOffset(VerticalPreference preference, int minedY, int playerFeetY) {
        return switch (preference) {
            case ALWAYS_UP -> UP;
            case ALWAYS_DOWN -> DOWN;
            case AUTO -> minedY > playerFeetY ? DOWN : UP;
        };
    }

    /** Which adjacency a pattern's region floods through; see {@link #regionBoundedWave}. */
    public static List<BlockPosition> adjacencyFor(RelicPattern pattern) {
        return switch (pattern) {
            case TUNNEL, EXCAVATE -> FACE_OFFSETS;
            case ASCEND, DESCEND -> ALL_NEIGHBOR_OFFSETS;
        };
    }

    /**
     * The total block count of a pattern's region — including the mined
     * block itself — independent of where or which way it's cast. Used for
     * relic lore, where there is no real origin/direction/hit face yet.
     */
    public static int maxBlocks(RelicPattern pattern) {
        return regionFor(pattern, CANONICAL_ORIGIN, CANONICAL_DIRECTION, BlockFace.NORTH, UP).size();
    }

    /**
     * Tunnel's mining direction is always horizontal: this snaps the player's
     * look vector to N/S/E/W by dominant axis, ignoring pitch entirely. Used
     * when the raytraced hit face was vertical (top or bottom of a block) —
     * e.g. the crosshair grazed the exposed top edge of a block that
     * protrudes from the wall — since that face carries no horizontal intent
     * of its own to mine by. Every remaining pattern mines horizontally, so
     * this fallback applies to all of them.
     */
    public static BlockPosition horizontalDirectionFromLook(double lookX, double lookZ) {
        return Math.abs(lookX) >= Math.abs(lookZ)
                ? new BlockPosition(lookX >= 0 ? 1 : -1, 0, 0)
                : new BlockPosition(0, 0, lookZ >= 0 ? 1 : -1);
    }

    /**
     * Excavate's legal footprint: a two-tall, {@code (2*side+1)}-wide,
     * {@code (forward+1)}-long room — {@code forward} columns ahead of
     * {@code origin} in {@code direction}, plus {@code side} columns to each
     * side along the perpendicular horizontal axis, with the second layer of
     * each column in {@code companionOffset} (see
     * {@link #resolveCompanionOffset}). A plain axis-aligned box, so unlike
     * Tunnel/Ascend/Descend it's fully connected by face adjacency alone —
     * every cell is reachable from every other cell within the box.
     */
    public static Set<BlockPosition> levelRegion(BlockPosition origin, BlockPosition direction,
            int forward, int side, BlockPosition companionOffset) {
        BlockPosition perp = new BlockPosition(-direction.z(), 0, direction.x());
        LinkedHashSet<BlockPosition> region = new LinkedHashSet<>();
        for (int f = 0; f <= forward; f++) {
            for (int p = -side; p <= side; p++) {
                BlockPosition column = origin.offset(direction.scale(f)).offset(perp.scale(p));
                region.add(column);
                region.add(column.offset(companionOffset));
            }
        }
        return region;
    }

    /**
     * Tunnel's legal footprint: a two-cell-wide, {@code steps}-long ladder —
     * one cell of the mining line at each step, plus its companion cell one
     * unit over. Computed once at cast time; every wave's candidates are
     * filtered to this set, so nothing outside the walkable shape can ever
     * be proposed.
     */
    public static Set<BlockPosition> tunnelRegion(BlockPosition origin, BlockPosition direction,
            BlockPosition companionOffset, int steps) {
        LinkedHashSet<BlockPosition> region = new LinkedHashSet<>();
        for (int k = 0; k <= steps; k++) {
            BlockPosition core = origin.offset(direction.scale(k));
            region.add(core);
            region.add(core.offset(companionOffset));
        }
        return region;
    }

    /**
     * Which of the three rows of Descend's origin column the mined block
     * occupies — 0 = bottom, 1 = middle, 2 = top — decided purely by which
     * face was hit, so it's the same regardless of where the player is
     * standing or how far down their own staircase they are:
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
     * <p>Every hit face maps to a valid row, so Descend always starts a
     * reaction — there's no "unaligned, refuse" case. Ascend has no
     * equivalent: it always treats the mined block as column 0's floor,
     * regardless of hit face — ascending is "build a ramp up from where I'm
     * mining," so there's nothing to infer.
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
     * A staircase pattern's legal footprint: {@code steps + 1} three-cell-tall
     * columns (bottom/middle/top), each one step further in {@code direction}
     * and one block further along {@code verticalStep} than the last —
     * {@link #DOWN} for Descend, {@link #UP} for Ascend. {@code columnBase}
     * is the bottom cell of column 0. A column's own three cells always stack
     * upward from its base regardless of {@code verticalStep}: only the shift
     * between columns changes sign.
     */
    public static Set<BlockPosition> stairsRegion(BlockPosition columnBase, BlockPosition direction,
            BlockPosition verticalStep, int steps) {
        LinkedHashSet<BlockPosition> region = new LinkedHashSet<>();
        BlockPosition step = direction.offset(verticalStep);
        for (int k = 0; k <= steps; k++) {
            BlockPosition base = columnBase.offset(step.scale(k));
            region.add(base);
            region.add(base.offset(UP));
            region.add(base.offset(UP).offset(UP));
        }
        return region;
    }

    /**
     * Flood-fills through {@code region} via {@code offsets}-adjacency from
     * the current frontier. Tunnel and Excavate use {@link #FACE_OFFSETS}
     * (simple, fully-connected shapes); Ascend and Descend use
     * {@link #ALL_NEIGHBOR_OFFSETS}, which adds the edge-diagonal step that
     * connects one column straight to the next — see {@link #stairsRegion}.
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
