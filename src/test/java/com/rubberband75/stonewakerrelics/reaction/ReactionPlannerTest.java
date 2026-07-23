package com.rubberband75.stonewakerrelics.reaction;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.rubberband75.stonewakerrelics.config.DirectionSource;
import com.rubberband75.stonewakerrelics.config.PatternShape;
import com.rubberband75.stonewakerrelics.item.EnchantmentPattern;
import com.rubberband75.stonewakerrelics.item.RelicPattern;
import com.rubberband75.stonewakerrelics.player.VerticalPreference;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import org.bukkit.block.BlockFace;
import org.junit.jupiter.api.Test;

class ReactionPlannerTest {

    private static final BlockPosition ORIGIN = new BlockPosition(0, 0, 0);
    private static final BlockPosition DIR_X = new BlockPosition(1, 0, 0);

    private static Set<BlockPosition> faceNeighborsOf(BlockPosition center) {
        Set<BlockPosition> out = new HashSet<>();
        for (BlockPosition offset : ReactionPlanner.FACE_OFFSETS) {
            out.add(center.offset(offset));
        }
        return out;
    }

    @Test
    void faceOffsetsAreSixDistinctUnitVectors() {
        assertEquals(6, ReactionPlanner.FACE_OFFSETS.size());
        assertEquals(6, Set.copyOf(ReactionPlanner.FACE_OFFSETS).size());
        for (BlockPosition offset : ReactionPlanner.FACE_OFFSETS) {
            assertEquals(1, Math.abs(offset.x()) + Math.abs(offset.y()) + Math.abs(offset.z()));
        }
    }

    @Test
    void allNeighborOffsetsAreTwentySixDistinctNeighbors() {
        assertEquals(26, ReactionPlanner.ALL_NEIGHBOR_OFFSETS.size());
        assertEquals(26, Set.copyOf(ReactionPlanner.ALL_NEIGHBOR_OFFSETS).size());
        assertFalse(ReactionPlanner.ALL_NEIGHBOR_OFFSETS.contains(new BlockPosition(0, 0, 0)));
        for (BlockPosition offset : ReactionPlanner.ALL_NEIGHBOR_OFFSETS) {
            assertTrue(Math.abs(offset.x()) <= 1 && Math.abs(offset.y()) <= 1 && Math.abs(offset.z()) <= 1);
        }
    }

    /** The default shape shipped for each relic must still total the historical block counts. */
    @Test
    void defaultShapesMatchTheHistoricalTotals() {
        assertEquals(8, ReactionPlanner.regionForMine(RelicPattern.TUNNEL, ORIGIN, DIR_X, BlockFace.NORTH,
                ReactionPlanner.UP, new PatternShape(1, 2, 4)).size());
        assertEquals(12, ReactionPlanner.regionForMine(RelicPattern.ASCEND, ORIGIN, DIR_X, BlockFace.NORTH,
                ReactionPlanner.UP, new PatternShape(1, 3, 4)).size());
        assertEquals(12, ReactionPlanner.regionForMine(RelicPattern.DESCEND, ORIGIN, DIR_X, BlockFace.NORTH,
                ReactionPlanner.UP, new PatternShape(1, 3, 4)).size());
        assertEquals(18, ReactionPlanner.regionForMine(RelicPattern.EXCAVATE, ORIGIN, DIR_X, BlockFace.NORTH,
                ReactionPlanner.UP, new PatternShape(3, 2, 3)).size());
    }

    /**
     * Locks in the Ascend/Descend direction: Ascend's staircase must climb
     * above the mined block and never dip below it; Descend's must sink
     * below the mined block and never climb far above it. A relic named
     * "Ascend" that carves downward (or vice versa) is a correctness bug
     * even though Ascend still uses {@link ReactionPlanner#buildColumns} and
     * Descend {@link ReactionPlanner#buildRows} — different primitives
     * entirely, not just a sign flip on a shared one.
     */
    @Test
    void ascendClimbsAboveOriginAndDescendSinksBelowIt() {
        Set<BlockPosition> ascend = ReactionPlanner.regionForMine(RelicPattern.ASCEND, ORIGIN, DIR_X,
                BlockFace.NORTH, ReactionPlanner.UP, new PatternShape(1, 3, 4));
        Set<BlockPosition> descend = ReactionPlanner.regionForMine(RelicPattern.DESCEND, ORIGIN, DIR_X,
                BlockFace.NORTH, ReactionPlanner.UP, new PatternShape(1, 3, 4));

        int ascendMaxY = ascend.stream().mapToInt(BlockPosition::y).max().orElseThrow();
        int ascendMinY = ascend.stream().mapToInt(BlockPosition::y).min().orElseThrow();
        assertTrue(ascendMaxY > ORIGIN.y(), "Ascend must reach above the mined block");
        assertEquals(ORIGIN.y(), ascendMinY, "Ascend must never dip below the mined block");

        int descendMaxY = descend.stream().mapToInt(BlockPosition::y).max().orElseThrow();
        int descendMinY = descend.stream().mapToInt(BlockPosition::y).min().orElseThrow();
        assertTrue(descendMinY < ORIGIN.y(), "Descend must reach below the mined block");
        assertTrue(descendMaxY <= ORIGIN.y() + 1, "Descend must never climb far above the mined block");
    }

    @Test
    void ascendOriginIsTheBottomOfTheFirstColumnByDefault() {
        Set<BlockPosition> region = ReactionPlanner.regionForMine(RelicPattern.ASCEND, ORIGIN, DIR_X,
                BlockFace.NORTH, ReactionPlanner.UP, new PatternShape(1, 2, 1));
        assertEquals(Set.of(ORIGIN, new BlockPosition(0, 1, 0)), region);
    }

    @Test
    void ascendSkipsTheBottomCellWhenHitFromBelow() {
        Set<BlockPosition> region = ReactionPlanner.regionForMine(RelicPattern.ASCEND, ORIGIN, DIR_X,
                BlockFace.DOWN, ReactionPlanner.UP, new PatternShape(1, 2, 1));
        assertEquals(Set.of(new BlockPosition(0, -1, 0), ORIGIN), region);
    }

    @Test
    void descendOriginIsTheFirstCellOfTheFirstRowByDefault() {
        Set<BlockPosition> region = ReactionPlanner.regionForMine(RelicPattern.DESCEND, ORIGIN, DIR_X,
                BlockFace.UP, ReactionPlanner.UP, new PatternShape(1, 1, 2));
        assertEquals(Set.of(ORIGIN, new BlockPosition(1, 0, 0)), region);
    }

    @Test
    void descendSkipsTheFirstCellWhenHitFromTheSide() {
        Set<BlockPosition> region = ReactionPlanner.regionForMine(RelicPattern.DESCEND, ORIGIN, DIR_X,
                BlockFace.NORTH, ReactionPlanner.UP, new PatternShape(1, 1, 2));
        assertEquals(Set.of(new BlockPosition(-1, 0, 0), ORIGIN), region);
    }

    @Test
    void wideningTheCrossSectionSweepsBothSidesOfTheMiningLine() {
        // width=3, height=1, length=1: just the mined column's own row, widened sideways.
        Set<BlockPosition> region = ReactionPlanner.buildColumns(ORIGIN, DIR_X,
                new PatternShape(3, 1, 1), 0, 0);
        assertEquals(Set.of(
                new BlockPosition(0, 0, -1), new BlockPosition(0, 0, 0), new BlockPosition(0, 0, 1)),
                region);
    }

    @Test
    void buildColumnsSlopesEveryColumnRegardlessOfShapeWhenSignIsNonzero() {
        // A "Tunnel-shaped" region (width=1, height=1) can still slope given a nonzero sign.
        Set<BlockPosition> region = ReactionPlanner.buildColumns(ORIGIN, DIR_X,
                new PatternShape(1, 1, 3), 2, 0);
        assertEquals(Set.of(
                new BlockPosition(0, 0, 0), new BlockPosition(1, 2, 0), new BlockPosition(2, 4, 0)),
                region);
    }

    /** {@link ReactionPlanner#buildRows} is {@link ReactionPlanner#buildColumns} rotated 90 degrees. */
    @Test
    void buildRowsStacksRowsVerticallyWithACumulativeForwardShift() {
        Set<BlockPosition> region = ReactionPlanner.buildRows(ORIGIN, DIR_X, new PatternShape(1, 4, 2), 1, 0);
        assertEquals(Set.of(
                new BlockPosition(0, 0, 0), new BlockPosition(1, 0, 0),
                new BlockPosition(1, 1, 0), new BlockPosition(2, 1, 0),
                new BlockPosition(2, 2, 0), new BlockPosition(3, 2, 0),
                new BlockPosition(3, 3, 0), new BlockPosition(4, 3, 0)),
                region);
    }

    @Test
    void buildRowsOriginColShiftsTheFirstRowBackward() {
        Set<BlockPosition> region = ReactionPlanner.buildRows(ORIGIN, DIR_X, new PatternShape(1, 1, 3), 0, 1);
        assertEquals(Set.of(
                new BlockPosition(-1, 0, 0), new BlockPosition(0, 0, 0), new BlockPosition(1, 0, 0)),
                region);
    }

    /** Locks the shipped Ascending default (height=4, length=2) against the spec's own worked diagram. */
    @Test
    void ascendingBuildMatchesTheSpecDiagram() {
        Set<BlockPosition> region = ReactionPlanner.regionForBuild(EnchantmentPattern.ASCENDING, ORIGIN, DIR_X,
                ReactionPlanner.UP, new PatternShape(1, 4, 2));
        assertEquals(Set.of(
                new BlockPosition(0, 0, 0), new BlockPosition(1, 0, 0),
                new BlockPosition(1, 1, 0), new BlockPosition(2, 1, 0),
                new BlockPosition(2, 2, 0), new BlockPosition(3, 2, 0),
                new BlockPosition(3, 3, 0), new BlockPosition(4, 3, 0)),
                region);
    }

    /** Locks the shipped Descending default (height=2, length=4) against the spec's own worked diagram. */
    @Test
    void descendingBuildMatchesTheSpecDiagram() {
        Set<BlockPosition> region = ReactionPlanner.regionForBuild(EnchantmentPattern.DESCENDING, ORIGIN, DIR_X,
                ReactionPlanner.UP, new PatternShape(1, 2, 4));
        assertEquals(Set.of(
                new BlockPosition(0, -1, 0), new BlockPosition(0, 0, 0),
                new BlockPosition(1, -2, 0), new BlockPosition(1, -1, 0),
                new BlockPosition(2, -3, 0), new BlockPosition(2, -2, 0),
                new BlockPosition(3, -4, 0), new BlockPosition(3, -3, 0)),
                region);
    }

    @Test
    void signForMineMatchesEachRelicsClimbDirection() {
        assertEquals(0, ReactionPlanner.signForMine(RelicPattern.TUNNEL));
        assertEquals(0, ReactionPlanner.signForMine(RelicPattern.EXCAVATE));
        assertEquals(1, ReactionPlanner.signForMine(RelicPattern.ASCEND));
        assertEquals(-1, ReactionPlanner.signForMine(RelicPattern.DESCEND));
    }

    @Test
    void signForBuildMatchesEachEnchantmentsClimbDirection() {
        assertEquals(0, ReactionPlanner.signForBuild(EnchantmentPattern.BRIDGING));
        assertEquals(0, ReactionPlanner.signForBuild(EnchantmentPattern.FILLING));
        assertEquals(1, ReactionPlanner.signForBuild(EnchantmentPattern.ASCENDING));
        assertEquals(-1, ReactionPlanner.signForBuild(EnchantmentPattern.DESCENDING));
    }

    @Test
    void autoCompanionOffsetOpensDownwardAtOrAboveEyeLevel() {
        // Player's feet occupy Y=10 (standing on the block at Y=9).
        assertEquals(ReactionPlanner.DOWN,
                ReactionPlanner.resolveCompanionOffset(VerticalPreference.AUTO, 11, 10));
        assertEquals(ReactionPlanner.DOWN,
                ReactionPlanner.resolveCompanionOffset(VerticalPreference.AUTO, 12, 10));
    }

    @Test
    void autoCompanionOffsetOpensUpwardAtOrBelowFootLevel() {
        assertEquals(ReactionPlanner.UP,
                ReactionPlanner.resolveCompanionOffset(VerticalPreference.AUTO, 10, 10));
        assertEquals(ReactionPlanner.UP,
                ReactionPlanner.resolveCompanionOffset(VerticalPreference.AUTO, 8, 10));
    }

    @Test
    void alwaysUpAndAlwaysDownIgnoreStanceEntirely() {
        // Mined well above the player's feet, which AUTO would resolve as DOWN.
        assertEquals(ReactionPlanner.UP,
                ReactionPlanner.resolveCompanionOffset(VerticalPreference.ALWAYS_UP, 20, 10));
        // Mined well below the player's feet, which AUTO would resolve as UP.
        assertEquals(ReactionPlanner.DOWN,
                ReactionPlanner.resolveCompanionOffset(VerticalPreference.ALWAYS_DOWN, 0, 10));
    }

    @Test
    void horizontalDirectionFromLookFavorsTheDominantHorizontalAxis() {
        assertEquals(new BlockPosition(1, 0, 0), ReactionPlanner.horizontalDirectionFromLook(0.9, 0.1));
        assertEquals(new BlockPosition(-1, 0, 0), ReactionPlanner.horizontalDirectionFromLook(-0.9, 0.1));
        assertEquals(new BlockPosition(0, 0, 1), ReactionPlanner.horizontalDirectionFromLook(0.1, 0.9));
        assertEquals(new BlockPosition(0, 0, -1), ReactionPlanner.horizontalDirectionFromLook(0.1, -0.9));
    }

    @Test
    void horizontalDirectionFromLookIgnoresPitchEntirely() {
        // A near-straight-down look still resolves to a horizontal direction;
        // the vertical component of the look vector is never consulted.
        assertEquals(new BlockPosition(0, 0, 1), ReactionPlanner.horizontalDirectionFromLook(0.01, 0.02));
    }

    @Test
    void excavateShapeIsATwoTallBoxForwardAndToBothSides() {
        // width=3 (1 each side), height=2, length=2 (1 step beyond the mined column).
        Set<BlockPosition> region = ReactionPlanner.buildColumns(ORIGIN, DIR_X,
                new PatternShape(3, 2, 2), 0, 0);
        assertEquals(Set.of(
                new BlockPosition(0, 0, -1), new BlockPosition(0, 1, -1),
                new BlockPosition(0, 0, 0), new BlockPosition(0, 1, 0),
                new BlockPosition(0, 0, 1), new BlockPosition(0, 1, 1),
                new BlockPosition(1, 0, -1), new BlockPosition(1, 1, -1),
                new BlockPosition(1, 0, 0), new BlockPosition(1, 1, 0),
                new BlockPosition(1, 0, 1), new BlockPosition(1, 1, 1)),
                region);
    }

    @Test
    void excavateShapeOpensDownwardWhenOriginRowIsTheTop() {
        Set<BlockPosition> region = ReactionPlanner.buildColumns(ORIGIN, DIR_X,
                new PatternShape(3, 2, 2), 0, 1);
        assertEquals(Set.of(
                new BlockPosition(0, 0, -1), new BlockPosition(0, -1, -1),
                new BlockPosition(0, 0, 0), new BlockPosition(0, -1, 0),
                new BlockPosition(0, 0, 1), new BlockPosition(0, -1, 1),
                new BlockPosition(1, 0, -1), new BlockPosition(1, -1, -1),
                new BlockPosition(1, 0, 0), new BlockPosition(1, -1, 0),
                new BlockPosition(1, 0, 1), new BlockPosition(1, -1, 1)),
                region);
    }

    @Test
    void excavateWaveStaysWithinTheBoxAndReachesForwardAndBothSides() {
        Set<BlockPosition> region = ReactionPlanner.buildColumns(ORIGIN, DIR_X,
                new PatternShape(3, 2, 2), 0, 0);
        Set<BlockPosition> wave = ReactionPlanner.regionBoundedWave(List.of(ORIGIN),
                new HashSet<>(Set.of(ORIGIN)), region, ReactionPlanner.FACE_OFFSETS);
        assertEquals(Set.of(new BlockPosition(1, 0, 0), new BlockPosition(0, 1, 0),
                new BlockPosition(0, 0, 1), new BlockPosition(0, 0, -1)), wave);
    }

    @Test
    void tunnelShapeIsTheCoreLinePlusItsCompanionRow() {
        Set<BlockPosition> region = ReactionPlanner.buildColumns(ORIGIN, DIR_X,
                new PatternShape(1, 2, 4), 0, 0);
        assertEquals(Set.of(
                new BlockPosition(0, 0, 0), new BlockPosition(0, 1, 0),
                new BlockPosition(1, 0, 0), new BlockPosition(1, 1, 0),
                new BlockPosition(2, 0, 0), new BlockPosition(2, 1, 0),
                new BlockPosition(3, 0, 0), new BlockPosition(3, 1, 0)), region);
    }

    @Test
    void tunnelWaveAdvancesBothRowsInLockstepWhenNothingBlocksThem() {
        Set<BlockPosition> region = ReactionPlanner.buildColumns(ORIGIN, DIR_X,
                new PatternShape(1, 2, 5), 0, 0);
        Set<BlockPosition> visited = new HashSet<>(Set.of(ORIGIN));
        List<BlockPosition> frontier = List.of(ORIGIN);

        Set<BlockPosition> wave1 = ReactionPlanner.regionBoundedWave(frontier, visited, region,
                ReactionPlanner.FACE_OFFSETS);
        assertEquals(Set.of(new BlockPosition(1, 0, 0), new BlockPosition(0, 1, 0)), wave1);
        visited.addAll(wave1);
        frontier = List.copyOf(wave1);

        Set<BlockPosition> wave2 = ReactionPlanner.regionBoundedWave(frontier, visited, region,
                ReactionPlanner.FACE_OFFSETS);
        assertEquals(Set.of(new BlockPosition(2, 0, 0), new BlockPosition(1, 1, 0)), wave2);
    }

    @Test
    void tunnelWaveNeverProposesCandidatesOutsideTheRegion() {
        Set<BlockPosition> region = ReactionPlanner.buildColumns(ORIGIN, DIR_X,
                new PatternShape(1, 2, 5), 0, 0);
        Set<BlockPosition> wave = ReactionPlanner.regionBoundedWave(List.of(ORIGIN), new HashSet<>(Set.of(ORIGIN)),
                region, ReactionPlanner.FACE_OFFSETS);
        // Only the forward core cell and the companion cell beside origin are legal;
        // backward, sideways (Z), and the opposite (down) vertical are all outside the region.
        assertEquals(Set.of(new BlockPosition(1, 0, 0), new BlockPosition(0, 1, 0)), wave);
    }

    /**
     * Simulates the origin protruding from the wall: its companion neighbor is
     * already open air, so wave 1's companion candidate never breaks and never
     * joins the frontier. The region is a ladder, so wave 2 still reaches that
     * companion cell's neighbor one rung over — from the first core block,
     * which is already in the frontier — with no retry bookkeeping involved.
     */
    @Test
    void tunnelRecoversCompanionRowAfterAnEarlyMiss() {
        Set<BlockPosition> region = ReactionPlanner.buildColumns(ORIGIN, DIR_X,
                new PatternShape(1, 2, 5), 0, 0);
        Set<BlockPosition> visited = new HashSet<>(Set.of(ORIGIN));

        Set<BlockPosition> wave1 = ReactionPlanner.regionBoundedWave(List.of(ORIGIN), visited, region,
                ReactionPlanner.FACE_OFFSETS);
        assertEquals(Set.of(new BlockPosition(1, 0, 0), new BlockPosition(0, 1, 0)), wave1);
        visited.addAll(wave1);
        // Only the core block actually broke; (0,1,0) was already air and never
        // joins the frontier that seeds the next wave.
        List<BlockPosition> frontierAfterWave1 = List.of(new BlockPosition(1, 0, 0));

        Set<BlockPosition> wave2 = ReactionPlanner.regionBoundedWave(frontierAfterWave1, visited, region,
                ReactionPlanner.FACE_OFFSETS);
        assertEquals(Set.of(new BlockPosition(2, 0, 0), new BlockPosition(1, 1, 0)), wave2);
    }

    @Test
    void tunnelWaveStopsAtTheEdgeOfTheRegionWithoutOvershooting() {
        Set<BlockPosition> region = ReactionPlanner.buildColumns(ORIGIN, DIR_X,
                new PatternShape(1, 2, 2), 0, 0);
        Set<BlockPosition> visited = new HashSet<>(Set.of(ORIGIN, new BlockPosition(1, 0, 0),
                new BlockPosition(0, 1, 0), new BlockPosition(1, 1, 0)));
        List<BlockPosition> frontier = List.of(new BlockPosition(1, 0, 0), new BlockPosition(1, 1, 0));

        Set<BlockPosition> wave = ReactionPlanner.regionBoundedWave(frontier, visited, region,
                ReactionPlanner.FACE_OFFSETS);
        assertTrue(wave.isEmpty(), "region is exhausted at length 1; nothing further should be proposed");
    }

    @Test
    void staircaseShapeIsColumnsSteppingForwardAndDownFromTheFloor() {
        Set<BlockPosition> region = ReactionPlanner.buildColumns(ORIGIN, DIR_X,
                new PatternShape(1, 3, 3), -1, 0);
        assertEquals(Set.of(
                new BlockPosition(0, 0, 0), new BlockPosition(0, 1, 0), new BlockPosition(0, 2, 0),
                new BlockPosition(1, -1, 0), new BlockPosition(1, 0, 0), new BlockPosition(1, 1, 0),
                new BlockPosition(2, -2, 0), new BlockPosition(2, -1, 0), new BlockPosition(2, 0, 0)),
                region);
    }

    @Test
    void staircaseShapeIsColumnsSteppingForwardAndUpWhenAscending() {
        Set<BlockPosition> region = ReactionPlanner.buildColumns(ORIGIN, DIR_X,
                new PatternShape(1, 3, 3), 1, 0);
        assertEquals(Set.of(
                new BlockPosition(0, 0, 0), new BlockPosition(0, 1, 0), new BlockPosition(0, 2, 0),
                new BlockPosition(1, 1, 0), new BlockPosition(1, 2, 0), new BlockPosition(1, 3, 0),
                new BlockPosition(2, 2, 0), new BlockPosition(2, 3, 0), new BlockPosition(2, 4, 0)),
                region);
    }

    /**
     * With the 26-neighbor offsets, a column's floor cell is edge-adjacent to
     * every cell in the next column (see regionBoundedWave's javadoc), so
     * breaking from the floor opens the whole next column in one wave. This
     * also gives the shape redundant paths: if the mid-column cell fails to
     * break, the top-of-column cell still reaches the next column's top
     * directly, and can recover the previous column's top from there —
     * something face-only adjacency couldn't do.
     */
    @Test
    void descendingStaircaseOpensTheWholeNextColumnFromTheFloorInOneWave() {
        Set<BlockPosition> region = ReactionPlanner.buildColumns(ORIGIN, DIR_X,
                new PatternShape(1, 3, 3), -1, 0);
        Set<BlockPosition> visited = new HashSet<>(Set.of(ORIGIN));

        Set<BlockPosition> wave1 = ReactionPlanner.regionBoundedWave(List.of(ORIGIN), visited, region,
                ReactionPlanner.ALL_NEIGHBOR_OFFSETS);
        assertEquals(Set.of(new BlockPosition(0, 1, 0), new BlockPosition(1, -1, 0),
                new BlockPosition(1, 0, 0), new BlockPosition(1, 1, 0)), wave1);
    }

    @Test
    void descendingStaircaseRecoversAnIsolatedTopCellThroughTheNextColumnsTopInstead() {
        Set<BlockPosition> region = ReactionPlanner.buildColumns(ORIGIN, DIR_X,
                new PatternShape(1, 3, 3), -1, 0);
        Set<BlockPosition> visited = new HashSet<>(Set.of(ORIGIN));

        Set<BlockPosition> wave1 = ReactionPlanner.regionBoundedWave(List.of(ORIGIN), visited, region,
                ReactionPlanner.ALL_NEIGHBOR_OFFSETS);
        visited.addAll(wave1);
        // Simulate (0,1,0) [column 0's middle] failing to break; the rest of
        // wave 1 (all of column 1) still joins the frontier.
        List<BlockPosition> frontierAfterWave1 = List.of(
                new BlockPosition(1, -1, 0), new BlockPosition(1, 0, 0), new BlockPosition(1, 1, 0));

        Set<BlockPosition> wave2 = ReactionPlanner.regionBoundedWave(frontierAfterWave1, visited, region,
                ReactionPlanner.ALL_NEIGHBOR_OFFSETS);
        // Column 2 opens (via column 1's floor), and column 0's top — (0,2,0),
        // never reachable from the failed middle cell — recovers via column 1's
        // top instead.
        assertEquals(Set.of(new BlockPosition(2, -2, 0), new BlockPosition(2, -1, 0),
                new BlockPosition(2, 0, 0), new BlockPosition(0, 2, 0)), wave2);
    }

    /**
     * Ascending mirrors descending exactly, but the "wide" role flips: since
     * columns now shear forward-and-up instead of forward-and-down, it's the
     * top of a column that's edge-adjacent to every cell of the next column,
     * not the bottom (see buildColumns's javadoc — same rule, opposite sign).
     */
    @Test
    void ascendingStaircaseOpensTheWholeNextColumnFromTheTopInOneWave() {
        Set<BlockPosition> region = ReactionPlanner.buildColumns(ORIGIN, DIR_X,
                new PatternShape(1, 3, 3), 1, 0);
        BlockPosition top0 = new BlockPosition(0, 2, 0);
        Set<BlockPosition> visited = new HashSet<>(Set.of(top0));

        Set<BlockPosition> wave1 = ReactionPlanner.regionBoundedWave(List.of(top0), visited, region,
                ReactionPlanner.ALL_NEIGHBOR_OFFSETS);
        assertEquals(Set.of(new BlockPosition(0, 1, 0), new BlockPosition(1, 1, 0),
                new BlockPosition(1, 2, 0), new BlockPosition(1, 3, 0)), wave1);
    }

    @Test
    void ringsOrderPoleFirstThenLateralsThenFarSide() {
        Set<BlockPosition> wave = faceNeighborsOf(ORIGIN);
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
        Set<BlockPosition> region = ReactionPlanner.buildColumns(ORIGIN, DIR_X,
                new PatternShape(3, 2, 3), 0, 0);
        Set<BlockPosition> visited = new HashSet<>(Set.of(ORIGIN));
        Set<BlockPosition> wave1 = ReactionPlanner.regionBoundedWave(List.of(ORIGIN), visited, region,
                ReactionPlanner.FACE_OFFSETS);
        visited.addAll(wave1);
        Set<BlockPosition> wave2 = ReactionPlanner.regionBoundedWave(List.copyOf(wave1), visited, region,
                ReactionPlanner.FACE_OFFSETS);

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
        Set<BlockPosition> wave = faceNeighborsOf(ORIGIN);
        BlockPosition pole = ReactionPlanner.poleFor(ORIGIN, DIR_X, 1);
        assertEquals(ReactionPlanner.orderIntoRings(wave, pole, 8),
                ReactionPlanner.orderIntoRings(wave, pole, 8));
    }

    @Test
    void maxRingsMergesTailBucketsWithoutLosingBlocks() {
        Set<BlockPosition> wave = faceNeighborsOf(ORIGIN);
        BlockPosition pole = ReactionPlanner.poleFor(ORIGIN, DIR_X, 1);
        List<List<BlockPosition>> rings = ReactionPlanner.orderIntoRings(wave, pole, 2);
        assertEquals(2, rings.size());
        assertEquals(List.of(pole), rings.get(0));
        assertEquals(5, rings.get(1).size());
    }

    @Test
    void resolveDirectionByBlockFaceTakesTheOppositeOfTheClickedFace() {
        assertEquals(new BlockPosition(1, 0, 0),
                ReactionPlanner.resolveDirection(DirectionSource.BLOCK_FACE, BlockFace.WEST, 0, 0));
        assertEquals(new BlockPosition(0, 0, -1),
                ReactionPlanner.resolveDirection(DirectionSource.BLOCK_FACE, BlockFace.SOUTH, 0, 0));
    }

    @Test
    void resolveDirectionByBlockFaceFallsBackToLookWhenFaceIsVertical() {
        // A vertical clicked face carries no horizontal intent, so it falls back
        // to look yaw even though BLOCK_FACE was requested.
        assertEquals(new BlockPosition(0, 0, 1),
                ReactionPlanner.resolveDirection(DirectionSource.BLOCK_FACE, BlockFace.UP, 0.1, 0.9));
        assertEquals(new BlockPosition(0, 0, 1),
                ReactionPlanner.resolveDirection(DirectionSource.BLOCK_FACE, BlockFace.DOWN, 0.1, 0.9));
    }

    @Test
    void resolveDirectionByLookIgnoresTheClickedFaceEntirely() {
        // The vanilla-stairs case: even a clicked face that would otherwise give
        // a completely different direction is ignored in favor of look yaw.
        assertEquals(new BlockPosition(1, 0, 0),
                ReactionPlanner.resolveDirection(DirectionSource.LOOK_DIRECTION, BlockFace.NORTH, 0.9, 0.1));
        assertEquals(new BlockPosition(1, 0, 0),
                ReactionPlanner.resolveDirection(DirectionSource.LOOK_DIRECTION, BlockFace.SOUTH, 0.9, 0.1));
    }

    @Test
    void adjacencyForIsFaceOnlyWhenFlatAndFullNeighborhoodWhenSloped() {
        assertEquals(ReactionPlanner.FACE_OFFSETS, ReactionPlanner.adjacencyFor(0));
        assertEquals(ReactionPlanner.ALL_NEIGHBOR_OFFSETS, ReactionPlanner.adjacencyFor(1));
        assertEquals(ReactionPlanner.ALL_NEIGHBOR_OFFSETS, ReactionPlanner.adjacencyFor(-1));
    }
}
