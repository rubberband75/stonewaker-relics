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
