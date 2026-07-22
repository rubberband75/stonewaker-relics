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
     * ReactionManager relies on record equality in two places: counting how
     * many of a player's in-progress jobs already have a relic reserved
     * ({@code canStart}), and matching a relic stack to consume against a
     * job's captured definition ({@code consumeIfMatches}). This locks that
     * comparison in.
     */
    @Test
    void definitionsWithTheSamePatternAreEqual() {
        assertEquals(new RelicDefinition(RelicPattern.TUNNEL), new RelicDefinition(RelicPattern.TUNNEL));
        assertNotEquals(new RelicDefinition(RelicPattern.TUNNEL), new RelicDefinition(RelicPattern.ASCEND));
    }
}
