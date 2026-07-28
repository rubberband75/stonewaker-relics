package com.rubberband75.stonewakerrelics.config;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

class PatternShapeTest {

    @Test
    void totalBlocksMultipliesAllThreeDimensions() {
        assertEquals(8, new PatternShape(1, 2, 4).totalBlocks());
        assertEquals(12, new PatternShape(1, 3, 4).totalBlocks());
        assertEquals(18, new PatternShape(3, 2, 3).totalBlocks());
    }

    @Test
    void evenWidthIsRoundedUpToTheNextOdd() {
        assertEquals(5, new PatternShape(4, 1, 1).width());
        assertEquals(3, new PatternShape(2, 1, 1).width());
        assertEquals(1, new PatternShape(0, 1, 1).width());
    }

    @Test
    void oddWidthIsLeftUnchanged() {
        assertEquals(1, new PatternShape(1, 1, 1).width());
        assertEquals(7, new PatternShape(7, 1, 1).width());
    }

    @Test
    void dimensionsAreClampedToTheirBounds() {
        assertEquals(PatternShape.MIN_WIDTH, new PatternShape(-5, 1, 1).width());
        assertEquals(PatternShape.MAX_WIDTH, new PatternShape(999, 1, 1).width());
        assertEquals(PatternShape.MIN_HEIGHT, new PatternShape(1, -5, 1).height());
        assertEquals(PatternShape.MAX_HEIGHT, new PatternShape(1, 999, 1).height());
        assertEquals(PatternShape.MIN_LENGTH, new PatternShape(1, 1, -5).length());
        assertEquals(PatternShape.MAX_LENGTH, new PatternShape(1, 1, 999).length());
    }
}
