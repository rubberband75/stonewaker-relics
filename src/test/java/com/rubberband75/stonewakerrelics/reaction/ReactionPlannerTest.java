package com.rubberband75.stonewakerrelics.reaction;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.rubberband75.stonewakerrelics.item.RelicPattern;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;

class ReactionPlannerTest {

    private static final BlockPosition ORIGIN = new BlockPosition(0, 0, 0);
    private static final BlockPosition DIR_X = new BlockPosition(1, 0, 0);

    @Test
    void faultOffsetsAreSixDistinctUnitVectors() {
        assertEquals(6, ReactionPlanner.FAULT_OFFSETS.size());
        assertEquals(6, Set.copyOf(ReactionPlanner.FAULT_OFFSETS).size());
        for (BlockPosition offset : ReactionPlanner.FAULT_OFFSETS) {
            assertEquals(1, Math.abs(offset.x()) + Math.abs(offset.y()) + Math.abs(offset.z()));
        }
    }

    @Test
    void shatterOffsetsAreTwentySixDistinctNeighbors() {
        assertEquals(26, ReactionPlanner.SHATTER_OFFSETS.size());
        assertEquals(26, Set.copyOf(ReactionPlanner.SHATTER_OFFSETS).size());
        assertFalse(ReactionPlanner.SHATTER_OFFSETS.contains(new BlockPosition(0, 0, 0)));
        for (BlockPosition offset : ReactionPlanner.SHATTER_OFFSETS) {
            assertTrue(Math.abs(offset.x()) <= 1 && Math.abs(offset.y()) <= 1 && Math.abs(offset.z()) <= 1);
        }
    }

    /** Simulates an unobstructed world: every candidate breaks successfully. */
    private static List<Set<BlockPosition>> simulate(RelicPattern pattern, int waves) {
        Set<BlockPosition> visited = new HashSet<>(Set.of(ORIGIN));
        List<BlockPosition> frontier = List.of(ORIGIN);
        List<Set<BlockPosition>> result = new ArrayList<>();
        for (int i = 0; i < waves; i++) {
            Set<BlockPosition> wave = ReactionPlanner.nextWave(pattern, DIR_X, frontier, visited);
            visited.addAll(wave);
            frontier = List.copyOf(wave);
            result.add(wave);
        }
        return result;
    }

    @Test
    void faultWaveSizesMatchExpectedTable() {
        List<Set<BlockPosition>> waves = simulate(RelicPattern.FAULT, 3);
        assertEquals(6, waves.get(0).size());
        assertEquals(18, waves.get(1).size());
        assertEquals(38, waves.get(2).size());
        assertEquals(62, waves.stream().mapToInt(Set::size).sum());
    }

    @Test
    void shatterWaveSizesMatchExpectedTable() {
        List<Set<BlockPosition>> waves = simulate(RelicPattern.SHATTER, 3);
        assertEquals(26, waves.get(0).size());
        assertEquals(98, waves.get(1).size());
        assertEquals(218, waves.get(2).size());
        assertEquals(342, waves.stream().mapToInt(Set::size).sum());
    }

    @Test
    void noPositionAppearsTwiceAndOriginIsNeverSecondary() {
        for (RelicPattern pattern : List.of(RelicPattern.FAULT, RelicPattern.SHATTER)) {
            List<Set<BlockPosition>> waves = simulate(pattern, 3);
            Set<BlockPosition> seen = new HashSet<>();
            for (Set<BlockPosition> wave : waves) {
                assertFalse(wave.contains(ORIGIN), "origin returned as secondary block");
                for (BlockPosition pos : wave) {
                    assertTrue(seen.add(pos), "duplicate position " + pos);
                }
            }
        }
    }

    @Test
    void boreProducesOrderedLine() {
        Set<BlockPosition> visited = new HashSet<>(Set.of(ORIGIN));
        List<BlockPosition> frontier = List.of(ORIGIN);
        List<BlockPosition> line = new ArrayList<>();
        for (int i = 0; i < 12; i++) {
            Set<BlockPosition> wave = ReactionPlanner.nextWave(RelicPattern.BORE, DIR_X, frontier, visited);
            assertEquals(1, wave.size());
            BlockPosition next = wave.iterator().next();
            visited.add(next);
            frontier = List.of(next);
            line.add(next);
        }
        for (int i = 0; i < 12; i++) {
            assertEquals(new BlockPosition(i + 1, 0, 0), line.get(i));
        }
    }

    @Test
    void faultWaveOneRingsArePoleFirstThenLateralsThenNearSide() {
        Set<BlockPosition> wave = ReactionPlanner.nextWave(RelicPattern.FAULT, DIR_X,
                List.of(ORIGIN), new HashSet<>(Set.of(ORIGIN)));
        BlockPosition pole = ReactionPlanner.poleFor(ORIGIN, DIR_X, 1);
        assertEquals(new BlockPosition(1, 0, 0), pole);

        List<List<BlockPosition>> rings = ReactionPlanner.orderIntoRings(wave, pole, 8);
        assertEquals(3, rings.size());
        assertEquals(List.of(pole), rings.get(0));
        assertEquals(Set.of(
                new BlockPosition(0, 1, 0), new BlockPosition(0, -1, 0),
                new BlockPosition(0, 0, 1), new BlockPosition(0, 0, -1)),
                Set.copyOf(rings.get(1)));
        assertEquals(List.of(new BlockPosition(-1, 0, 0)), rings.get(2));
    }

    @Test
    void ringsPartitionTheWaveExactly() {
        Set<BlockPosition> visited = new HashSet<>(Set.of(ORIGIN));
        Set<BlockPosition> wave1 = ReactionPlanner.nextWave(RelicPattern.SHATTER, DIR_X,
                List.of(ORIGIN), visited);
        visited.addAll(wave1);
        Set<BlockPosition> wave2 = ReactionPlanner.nextWave(RelicPattern.SHATTER, DIR_X,
                List.copyOf(wave1), visited);

        BlockPosition pole = ReactionPlanner.poleFor(ORIGIN, DIR_X, 2);
        List<List<BlockPosition>> rings = ReactionPlanner.orderIntoRings(wave2, pole, 8);
        List<BlockPosition> flattened = rings.stream().flatMap(List::stream).toList();
        assertEquals(wave2.size(), flattened.size());
        assertEquals(wave2, Set.copyOf(flattened));
        assertTrue(rings.size() <= 8);
        assertEquals(pole, rings.get(0).get(0));
    }

    @Test
    void ringOrderingIsDeterministic() {
        Set<BlockPosition> wave = ReactionPlanner.nextWave(RelicPattern.SHATTER, DIR_X,
                List.of(ORIGIN), new HashSet<>(Set.of(ORIGIN)));
        BlockPosition pole = ReactionPlanner.poleFor(ORIGIN, DIR_X, 1);
        assertEquals(ReactionPlanner.orderIntoRings(wave, pole, 8),
                ReactionPlanner.orderIntoRings(wave, pole, 8));
    }

    @Test
    void breakChanceOneKeepsEveryCandidate() {
        Set<BlockPosition> wave = ReactionPlanner.nextWave(RelicPattern.SHATTER, DIR_X,
                List.of(ORIGIN), new HashSet<>(Set.of(ORIGIN)));
        assertEquals(List.copyOf(wave),
                ReactionPlanner.applyBreakChance(wave, 1.0, new java.util.Random(1)));
    }

    @Test
    void breakChanceZeroRemovesEveryCandidate() {
        Set<BlockPosition> wave = ReactionPlanner.nextWave(RelicPattern.SHATTER, DIR_X,
                List.of(ORIGIN), new HashSet<>(Set.of(ORIGIN)));
        assertTrue(ReactionPlanner.applyBreakChance(wave, 0.0, new java.util.Random(1)).isEmpty());
    }

    @Test
    void breakChanceIsSeedDeterministicAndOrderPreserving() {
        Set<BlockPosition> wave = ReactionPlanner.nextWave(RelicPattern.SHATTER, DIR_X,
                List.of(ORIGIN), new HashSet<>(Set.of(ORIGIN)));
        List<BlockPosition> a = ReactionPlanner.applyBreakChance(wave, 0.66, new java.util.Random(42));
        List<BlockPosition> b = ReactionPlanner.applyBreakChance(wave, 0.66, new java.util.Random(42));
        assertEquals(a, b);
        List<BlockPosition> input = List.copyOf(wave);
        int lastIndex = -1;
        for (BlockPosition pos : a) {
            int index = input.indexOf(pos);
            assertTrue(index > lastIndex, "kept candidates must preserve input order");
            lastIndex = index;
        }
    }

    @Test
    void breakChanceApproximatesConfiguredRate() {
        List<BlockPosition> candidates = new ArrayList<>();
        for (int i = 0; i < 20000; i++) {
            candidates.add(new BlockPosition(i, 0, 0));
        }
        int kept = ReactionPlanner.applyBreakChance(candidates, 0.66, new java.util.Random(7)).size();
        double rate = kept / 20000.0;
        assertTrue(Math.abs(rate - 0.66) < 0.02, "kept rate " + rate + " should be near 0.66");
    }

    @Test
    void maxRingsMergesTailBucketsWithoutLosingBlocks() {
        Set<BlockPosition> wave = ReactionPlanner.nextWave(RelicPattern.FAULT, DIR_X,
                List.of(ORIGIN), new HashSet<>(Set.of(ORIGIN)));
        BlockPosition pole = ReactionPlanner.poleFor(ORIGIN, DIR_X, 1);
        List<List<BlockPosition>> rings = ReactionPlanner.orderIntoRings(wave, pole, 2);
        assertEquals(2, rings.size());
        assertEquals(List.of(pole), rings.get(0));
        assertEquals(5, rings.get(1).size());
    }
}
