package com.rubberband75.stonewakerrelics.item;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import org.junit.jupiter.api.Test;

class RelicDefinitionTest {

    @Test
    void displayNamesMatchBriefExamples() {
        assertEquals("Attuned Bore Relic III",
                new RelicDefinition(RelicPattern.BORE, RelicAttunement.ATTUNED, 3).displayName());
        assertEquals("Unbounded Fault Relic II",
                new RelicDefinition(RelicPattern.FAULT, RelicAttunement.UNBOUNDED, 2).displayName());
        assertEquals("Attuned Shatter Relic I",
                new RelicDefinition(RelicPattern.SHATTER, RelicAttunement.ATTUNED, 1).displayName());
    }

    @Test
    void theoreticalCountsMatchExpectedTables() {
        assertEquals(6, RelicDefinition.faultCumulative(1));
        assertEquals(24, RelicDefinition.faultCumulative(2));
        assertEquals(62, RelicDefinition.faultCumulative(3));
        assertEquals(26, RelicDefinition.shatterCumulative(1));
        assertEquals(124, RelicDefinition.shatterCumulative(2));
        assertEquals(342, RelicDefinition.shatterCumulative(3));

        RelicDefinition bore = new RelicDefinition(RelicPattern.BORE, RelicAttunement.ATTUNED, 3);
        assertEquals(12, bore.theoreticalSecondaryBlocks(3, 4));
        RelicDefinition shatter = new RelicDefinition(RelicPattern.SHATTER, RelicAttunement.UNBOUNDED, 5);
        assertEquals(342, shatter.theoreticalSecondaryBlocks(3, 4));
    }

    @Test
    void levelDimensionsMatchTheSpecifiedTable() {
        assertEquals(1, RelicDefinition.levelForward(1));
        assertEquals(1, RelicDefinition.levelSide(1));
        assertEquals(2, RelicDefinition.levelForward(2));
        assertEquals(1, RelicDefinition.levelSide(2));
        assertEquals(3, RelicDefinition.levelForward(3));
        assertEquals(2, RelicDefinition.levelSide(3));

        RelicDefinition level = new RelicDefinition(RelicPattern.LEVEL, RelicAttunement.ATTUNED, 1);
        assertEquals(11, level.theoreticalSecondaryBlocks(1, 4));
        assertEquals(17, level.theoreticalSecondaryBlocks(2, 4));
        assertEquals(39, level.theoreticalSecondaryBlocks(3, 4));
    }

    @Test
    void invalidDepthIsRejected() {
        assertThrows(IllegalArgumentException.class,
                () -> new RelicDefinition(RelicPattern.BORE, RelicAttunement.ATTUNED, 0));
    }

    @Test
    void romanNumerals() {
        assertEquals("I", RomanNumerals.toRoman(1));
        assertEquals("III", RomanNumerals.toRoman(3));
        assertEquals("IV", RomanNumerals.toRoman(4));
        assertEquals("IX", RomanNumerals.toRoman(9));
        assertEquals("XIV", RomanNumerals.toRoman(14));
        assertEquals("0", RomanNumerals.toRoman(0));
    }
}
