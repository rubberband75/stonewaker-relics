package com.rubberband75.stonewakerrelics.command;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.rubberband75.stonewakerrelics.config.PatternShape;
import org.junit.jupiter.api.Test;

class ItemPropertyArgumentTest {

    @Test
    void tokenWithNoBracketHasNoOverride() {
        ItemPropertyArgument parsed = ItemPropertyArgument.parse("minecraft:cobblestone");
        assertEquals("minecraft:cobblestone", parsed.id());
        assertFalse(parsed.hasShapeOverride());
        assertNull(parsed.width());
        assertNull(parsed.height());
        assertNull(parsed.length());
    }

    @Test
    void parsesAllThreeFieldsWithColonSeparator() {
        ItemPropertyArgument parsed = ItemPropertyArgument.parse(
                "tunnel[stonewaker:dimensions={width:3,height:12,length:6}]");
        assertEquals("tunnel", parsed.id());
        assertTrue(parsed.hasShapeOverride());
        assertEquals(3, parsed.width());
        assertEquals(12, parsed.height());
        assertEquals(6, parsed.length());
    }

    @Test
    void toleratesSpacesInsideTheCompound() {
        ItemPropertyArgument parsed = ItemPropertyArgument.parse(
                "ascending[stonewaker:dimensions={height: 12, width: 3}]");
        assertEquals("ascending", parsed.id());
        assertEquals(3, parsed.width());
        assertEquals(12, parsed.height());
        assertNull(parsed.length());
    }

    @Test
    void partialOverrideLeavesOtherFieldsUnset() {
        ItemPropertyArgument parsed = ItemPropertyArgument.parse("ascending[stonewaker:dimensions={width:5}]");
        assertEquals(5, parsed.width());
        assertNull(parsed.height());
        assertNull(parsed.length());
    }

    @Test
    void resolveFillsUnsetFieldsFromBaseShape() {
        ItemPropertyArgument parsed = ItemPropertyArgument.parse("tunnel[stonewaker:dimensions={width:5,height:8}]");
        PatternShape base = new PatternShape(1, 2, 4);
        PatternShape resolved = parsed.resolve(base);
        assertEquals(5, resolved.width());
        assertEquals(8, resolved.height());
        assertEquals(4, resolved.length());
    }

    @Test
    void resolveWithNoOverrideReturnsBaseValues() {
        ItemPropertyArgument parsed = ItemPropertyArgument.parse("tunnel");
        PatternShape base = new PatternShape(1, 2, 4);
        PatternShape resolved = parsed.resolve(base);
        assertEquals(base.width(), resolved.width());
        assertEquals(base.height(), resolved.height());
        assertEquals(base.length(), resolved.length());
    }

    @Test
    void unclosedBracketThrows() {
        assertThrows(IllegalArgumentException.class,
                () -> ItemPropertyArgument.parse("tunnel[stonewaker:dimensions={width:3}"));
    }

    @Test
    void unknownComponentKeyThrows() {
        assertThrows(IllegalArgumentException.class,
                () -> ItemPropertyArgument.parse("tunnel[stonewaker:color=red]"));
    }

    @Test
    void nonCompoundValueThrows() {
        assertThrows(IllegalArgumentException.class,
                () -> ItemPropertyArgument.parse("tunnel[stonewaker:dimensions=3]"));
    }

    @Test
    void unknownDimensionFieldThrows() {
        assertThrows(IllegalArgumentException.class,
                () -> ItemPropertyArgument.parse("tunnel[stonewaker:dimensions={depth:3}]"));
    }

    @Test
    void nonIntegerValueThrows() {
        assertThrows(IllegalArgumentException.class,
                () -> ItemPropertyArgument.parse("tunnel[stonewaker:dimensions={width:abc}]"));
    }

    @Test
    void duplicateFieldThrows() {
        assertThrows(IllegalArgumentException.class,
                () -> ItemPropertyArgument.parse("tunnel[stonewaker:dimensions={width:3,width:5}]"));
    }
}
