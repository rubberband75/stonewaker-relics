package com.rubberband75.stonewakerrelics.reaction;

import com.rubberband75.stonewakerrelics.config.DirectionSource;
import com.rubberband75.stonewakerrelics.config.PatternShape;
import com.rubberband75.stonewakerrelics.item.EnchantmentPattern;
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
 * Pure geometry: every pattern's region is built by one of two shared
 * primitives, {@link #buildColumns} or {@link #buildRows} — see each for the
 * formula. Which primitive a given relic (mining) or enchantment (building)
 * pattern uses, and with what sign/origin offset, is decided by
 * {@link #regionForMine}/{@link #regionForBuild}. No Bukkit types beyond
 * enums, so everything here is unit-testable without a server.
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
     * Every MINE pattern's fixed legal footprint for this cast, computed once
     * at cast time. Tunnel/Excavate are flat columns, origin row picked by
     * {@code companionOffset} (which end of the cross-section the mined block
     * sits at). Ascend is a columns staircase climbing at cast time; its
     * origin is always the bottom of column 0, except a hit from directly
     * below skips to the second-from-bottom cell — see
     * {@code RelicPattern#description()}'s screenshot in RELICS.md for why.
     * Descend is a *rows* staircase (rotated 90 degrees from Ascend — see
     * {@link #buildRows}); its origin is always the first cell of row 0,
     * except a hit from any horizontal (side) face skips to the second cell.
     */
    public static Set<BlockPosition> regionForMine(RelicPattern pattern, BlockPosition origin,
            BlockPosition direction, BlockFace hitFace, BlockPosition companionOffset, PatternShape shape) {
        return switch (pattern) {
            case TUNNEL, EXCAVATE -> {
                int originRow = companionOffset.equals(UP) ? 0 : shape.height() - 1;
                yield buildColumns(origin, direction, shape, 0, originRow);
            }
            case ASCEND -> {
                int originRow = hitFace == BlockFace.DOWN ? 1 : 0;
                yield buildColumns(origin, direction, shape, 1, originRow);
            }
            case DESCEND -> {
                int originCol = isHorizontal(hitFace) ? 1 : 0;
                yield buildRows(origin, direction, shape, -1, originCol);
            }
        };
    }

    /**
     * Every BUILD pattern's fixed legal footprint for this cast — the
     * "opposite" pairing of {@link #regionForMine}: Ascending is a *rows*
     * staircase (Ascend's mining shape rotated), Descending is a *columns*
     * staircase (Descend's mining shape rotated back). Bridging/Filling are
     * flat columns, origin row picked by {@code companionOffset} exactly like
     * their source relics' (Tunnel's/Excavate's) mining shape. Neither
     * staircase enchantment varies its origin by hit face — there's no hit
     * face for a placement, only a placed-against face, which only decides
     * travel direction here (see {@code ReactionManager#startBuild}) — so
     * Ascending always starts at the bottom of row 0's first cell, and
     * Descending always starts at the top of column 0.
     */
    public static Set<BlockPosition> regionForBuild(EnchantmentPattern pattern, BlockPosition origin,
            BlockPosition direction, BlockPosition companionOffset, PatternShape shape) {
        return switch (pattern) {
            case BRIDGING, FILLING -> {
                int originRow = companionOffset.equals(UP) ? 0 : shape.height() - 1;
                yield buildColumns(origin, direction, shape, 0, originRow);
            }
            case ASCENDING -> buildRows(origin, direction, shape, 1, 0);
            case DESCENDING -> buildColumns(origin, direction, shape, -1, shape.height() - 1);
        };
    }

    /** Whether {@code hitFace} is one of the four horizontal faces (as opposed to up/down). */
    private static boolean isHorizontal(BlockFace hitFace) {
        return hitFace != BlockFace.UP && hitFace != BlockFace.DOWN;
    }

    /**
     * {@code length} columns stepping forward along {@code direction}, each
     * column a {@code width x height} cross-section centered on the travel
     * line, shifting {@code sign} blocks vertically per column (0 = flat,
     * like Tunnel/Excavate/Bridging/Filling; +1/-1 = a staircase climbing or
     * sinking one block per step, like Ascend/Descending). {@code originRow}
     * is which row (0 = bottom) of column 0's cross-section the origin block
     * itself occupies.
     */
    public static Set<BlockPosition> buildColumns(BlockPosition origin, BlockPosition direction,
            PatternShape shape, int sign, int originRow) {
        BlockPosition perp = new BlockPosition(-direction.z(), 0, direction.x());
        int sideSpan = (shape.width() - 1) / 2;
        LinkedHashSet<BlockPosition> region = new LinkedHashSet<>();
        for (int k = 0; k < shape.length(); k++) {
            BlockPosition columnBase = origin.offset(direction.scale(k))
                    .offset(UP.scale(sign * k - originRow));
            for (int side = -sideSpan; side <= sideSpan; side++) {
                BlockPosition row = columnBase.offset(perp.scale(side));
                for (int h = 0; h < shape.height(); h++) {
                    region.add(row.offset(UP.scale(h)));
                }
            }
        }
        return region;
    }

    /**
     * {@link #buildColumns} rotated 90 degrees: {@code height} rows
     * stacking vertically instead of {@code length} columns stepping
     * forward, each row a {@code width x length} cross-section (running
     * along the travel direction instead of straight up) centered on the
     * travel line, shifting {@code sign} blocks vertically *and* one block
     * forward per row (0 = flat — unused in practice, since every current
     * rows-based pattern climbs or sinks; +1/-1 = climbing/sinking, like
     * Descend/Ascending). {@code originCol} is which cell (0 = first) of row
     * 0 the origin block itself occupies.
     */
    public static Set<BlockPosition> buildRows(BlockPosition origin, BlockPosition direction,
            PatternShape shape, int sign, int originCol) {
        BlockPosition perp = new BlockPosition(-direction.z(), 0, direction.x());
        int sideSpan = (shape.width() - 1) / 2;
        LinkedHashSet<BlockPosition> region = new LinkedHashSet<>();
        for (int i = 0; i < shape.height(); i++) {
            BlockPosition rowBase = origin.offset(direction.scale(i - originCol))
                    .offset(UP.scale(sign * i));
            for (int side = -sideSpan; side <= sideSpan; side++) {
                BlockPosition row = rowBase.offset(perp.scale(side));
                for (int j = 0; j < shape.length(); j++) {
                    region.add(row.offset(direction.scale(j)));
                }
            }
        }
        return region;
    }

    /**
     * Per-column (Ascend, Bridging, Descending, Tunnel, Excavate, Filling) or
     * per-row (Descend, Ascending) vertical shift: 0 for every flat pattern,
     * +1 for the two climbing patterns, -1 for the two sinking ones. Also
     * what {@link #adjacencyFor} needs to pick face vs. full adjacency —
     * a flood-fill correctness input, not just a geometry one.
     */
    public static int signForMine(RelicPattern pattern) {
        return switch (pattern) {
            case ASCEND -> 1;
            case DESCEND -> -1;
            case TUNNEL, EXCAVATE -> 0;
        };
    }

    /** Build-pattern counterpart to {@link #signForMine}. */
    public static int signForBuild(EnchantmentPattern pattern) {
        return switch (pattern) {
            case ASCENDING -> 1;
            case DESCENDING -> -1;
            case BRIDGING, FILLING -> 0;
        };
    }

    /**
     * Which adjacency a pattern's region floods through, given that
     * pattern's own {@code sign} (see {@link #signForMine}/
     * {@link #signForBuild}). A flat shape ({@code sign == 0}) is fully
     * connected by face adjacency alone. A staircase shape ({@code sign} =
     * ±1, built by either {@link #buildColumns} or {@link #buildRows}) shears
     * diagonally step to step, so consecutive steps are only edge-adjacent,
     * not face-adjacent — face-only adjacency would need extra bridge hops
     * to cross steps at all, so those need the full 26-neighbor set instead.
     */
    public static List<BlockPosition> adjacencyFor(int sign) {
        return sign == 0 ? FACE_OFFSETS : ALL_NEIGHBOR_OFFSETS;
    }

    /**
     * Resolves a player's {@link VerticalPreference} into a concrete
     * companion direction for Tunnel/Excavate (mining) and Bridging/Filling
     * (building). {@code ALWAYS_UP}/{@code ALWAYS_DOWN} are unconditional.
     * {@code AUTO} compares the origin block's Y to the Y of the block the
     * player's own feet occupy: acting at or above eye level opens downward,
     * toward the player's own body; acting at or below foot level opens
     * upward — so the result is always walkable from where the player is
     * standing, regardless of aim.
     */
    public static BlockPosition resolveCompanionOffset(VerticalPreference preference, int originY, int playerFeetY) {
        return switch (preference) {
            case ALWAYS_UP -> UP;
            case ALWAYS_DOWN -> DOWN;
            case AUTO -> originY > playerFeetY ? DOWN : UP;
        };
    }

    /**
     * Tunnel's mining direction is always horizontal: this snaps the player's
     * look vector to N/S/E/W by dominant axis, ignoring pitch entirely. Used
     * when the raytraced hit face was vertical (top or bottom of a block) —
     * e.g. the crosshair grazed the exposed top edge of a block that
     * protrudes from the wall — since that face carries no horizontal intent
     * of its own to mine by. Every pattern travels horizontally, so this
     * fallback applies to all of them.
     */
    public static BlockPosition horizontalDirectionFromLook(double lookX, double lookZ) {
        return Math.abs(lookX) >= Math.abs(lookZ)
                ? new BlockPosition(lookX >= 0 ? 1 : -1, 0, 0)
                : new BlockPosition(0, 0, lookZ >= 0 ? 1 : -1);
    }

    /**
     * Resolves a reaction's travel direction from {@code clickedFace} — the
     * raytraced hit face for mining, or the placed-against face for building
     * — per {@code source}. {@code BLOCK_FACE} takes the opposite of
     * {@code clickedFace} (mining into the wall / building outward past the
     * placed block), falling back to {@code lookX}/{@code lookZ} only when
     * that's vertical (no horizontal intent). {@code LOOK_DIRECTION} ignores
     * {@code clickedFace} entirely and always uses the look vector — the
     * vanilla-stairs behavior, where clicking the side of a neighboring
     * block still extends the direction the player is facing.
     */
    public static BlockPosition resolveDirection(DirectionSource source, BlockFace clickedFace,
            double lookX, double lookZ) {
        if (source == DirectionSource.LOOK_DIRECTION) {
            return horizontalDirectionFromLook(lookX, lookZ);
        }
        BlockFace outward = clickedFace.getOppositeFace();
        BlockPosition fromFace = new BlockPosition(outward.getModX(), outward.getModY(), outward.getModZ());
        return fromFace.y() != 0 ? horizontalDirectionFromLook(lookX, lookZ) : fromFace;
    }

    /**
     * Flood-fills through {@code region} via {@code offsets}-adjacency from
     * the current frontier. A cell that couldn't break yet (e.g. the origin
     * protrudes from the wall, so its neighbor was already open air) is
     * reached again once the shape reconnects around it — no pattern-specific
     * retry bookkeeping needed.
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
