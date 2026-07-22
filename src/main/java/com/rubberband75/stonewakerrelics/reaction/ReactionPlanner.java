package com.rubberband75.stonewakerrelics.reaction;

import com.rubberband75.stonewakerrelics.config.DirectionSource;
import com.rubberband75.stonewakerrelics.config.PatternShape;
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
 * Pure geometry: every pattern's region is {@code depth} columns stepping
 * forward along the mining direction, each column a {@code width x height}
 * cross-section centered on the mining line, shifting {@code yOffset} blocks
 * vertically per column — see {@link PatternShape} and {@link #buildRegion}.
 * No Bukkit types beyond enums, so everything here is unit-testable without
 * a server.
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
     * Every relic's fixed legal footprint for this cast, computed once at
     * cast time. Every wave's candidates are filtered to this set, so
     * nothing outside the shape can ever be proposed. {@code hitFace} is
     * only consulted for {@link RelicPattern#DESCEND}, to decide which row
     * of its origin column the mined block occupies. {@code companionOffset}
     * (see {@link #resolveCompanionOffset}) is only consulted for
     * {@link RelicPattern#TUNNEL} and {@link RelicPattern#EXCAVATE}, to
     * decide which end of the cross-section the mined block sits at.
     */
    public static Set<BlockPosition> regionFor(RelicPattern pattern, BlockPosition origin,
            BlockPosition direction, BlockFace hitFace, BlockPosition companionOffset, PatternShape shape) {
        int originRow = switch (pattern) {
            case TUNNEL, EXCAVATE -> companionOffset.equals(UP) ? 0 : shape.height() - 1;
            case ASCEND -> 0;
            case DESCEND -> roleForHitFace(hitFace, shape.height());
        };
        return buildRegion(origin, direction, shape, originRow);
    }

    /**
     * The shared shape builder every pattern uses: {@code shape.depth()}
     * columns stepping forward from {@code origin} along {@code direction},
     * each a {@code shape.width() x shape.height()} cross-section centered
     * on the mining line, shifting {@code shape.yOffset()} blocks vertically
     * per column (0 = flat, like Tunnel/Excavate; nonzero = a staircase,
     * like Ascend/Descend). {@code originRow} is which row (0 = bottom) of
     * column 0's cross-section the mined block itself occupies — the only
     * thing that varies by *how* a pattern picks its origin, not by shape.
     */
    public static Set<BlockPosition> buildRegion(BlockPosition origin, BlockPosition direction,
            PatternShape shape, int originRow) {
        BlockPosition perp = new BlockPosition(-direction.z(), 0, direction.x());
        int sideSpan = (shape.width() - 1) / 2;
        LinkedHashSet<BlockPosition> region = new LinkedHashSet<>();
        for (int k = 0; k < shape.depth(); k++) {
            BlockPosition columnBase = origin.offset(direction.scale(k))
                    .offset(UP.scale(shape.yOffset() * k - originRow));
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
     * Which of a column's rows (0 = bottom) the mined block occupies,
     * decided purely by which face was hit, so it's the same regardless of
     * where the player is standing or how far along their own staircase
     * they are: hit on top → bottom row; hit from below → top row; hit from
     * the side (any horizontal face) → the middle row, rounding down for an
     * even {@code height}. Every hit face maps to a valid row, so Descend
     * always starts a reaction — there's no "unaligned, refuse" case.
     */
    public static int roleForHitFace(BlockFace hitFace, int height) {
        if (hitFace == BlockFace.UP) {
            return 0;
        }
        if (hitFace == BlockFace.DOWN) {
            return height - 1;
        }
        return (height - 1) / 2;
    }

    /**
     * Which adjacency a pattern's region floods through; see
     * {@link #regionBoundedWave}. A flat shape ({@code yOffset == 0}, like
     * Tunnel/Excavate) is fully connected by face adjacency alone. A
     * staircase shape shears diagonally column to column, so a column's
     * cells are only edge-adjacent, not face-adjacent, to the next column's
     * — face-only adjacency would need extra bridge hops to cross columns
     * at all, so those need the full 26-neighbor set instead.
     */
    public static List<BlockPosition> adjacencyFor(PatternShape shape) {
        return shape.yOffset() == 0 ? FACE_OFFSETS : ALL_NEIGHBOR_OFFSETS;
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
     * Resolves a reaction's travel direction from {@code clickedFace} — the
     * raytraced hit face for mining, or the placed-against face for bridging
     * — per {@code source}. {@code BLOCK_FACE} takes the opposite of
     * {@code clickedFace} (mining into the wall / bridging outward past the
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
