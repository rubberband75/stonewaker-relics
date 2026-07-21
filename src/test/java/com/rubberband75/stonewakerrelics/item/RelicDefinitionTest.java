package com.rubberband75.stonewakerrelics.item;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;

import org.junit.jupiter.api.Test;

class RelicDefinitionTest {

    @Test
    void displayNameCombinesPatternNameAndSuffix() {
        assertEquals("Tunnel Relic", new RelicDefinition(RelicPattern.TUNNEL).displayName());
        assertEquals("Ascend Relic", new RelicDefinition(RelicPattern.ASCEND).displayName());
        assertEquals("Descend Relic", new RelicDefinition(RelicPattern.DESCEND).displayName());
        assertEquals("Excavate Relic", new RelicDefinition(RelicPattern.EXCAVATE).displayName());
    }

    /**
     * ReactionManager re-validates the offhand relic against the job's
     * captured definition every tick via record equality; this locks that
     * comparison in.
     */
    @Test
    void definitionsWithTheSamePatternAreEqual() {
        assertEquals(new RelicDefinition(RelicPattern.TUNNEL), new RelicDefinition(RelicPattern.TUNNEL));
        assertNotEquals(new RelicDefinition(RelicPattern.TUNNEL), new RelicDefinition(RelicPattern.ASCEND));
    }
}
