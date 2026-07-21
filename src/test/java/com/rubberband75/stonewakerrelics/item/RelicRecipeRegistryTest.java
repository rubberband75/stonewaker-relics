package com.rubberband75.stonewakerrelics.item;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

import java.util.Arrays;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

class RelicRecipeRegistryTest {

    /**
     * Vanilla Minecraft matches a shaped recipe against its horizontal
     * mirror too (this is why Shears' diagonal works from either corner).
     * If two different relics' shapes are exact horizontal mirrors of each
     * other, the game engine treats them as one recipe and only whichever
     * was registered last is ever craftable — exactly what happened with
     * the original Ascend/Descend shapes. This asserts no such collision
     * exists between any pair of relics.
     */
    @Test
    void noTwoRecipesCollideUnderVanillasAutomaticHorizontalMirroring() {
        List<Map.Entry<RelicPattern, String[]>> entries = List.copyOf(RelicRecipeRegistry.SHAPES.entrySet());
        for (int i = 0; i < entries.size(); i++) {
            for (int j = i + 1; j < entries.size(); j++) {
                RelicPattern a = entries.get(i).getKey();
                RelicPattern b = entries.get(j).getKey();
                String[] shapeA = entries.get(i).getValue();
                String[] shapeB = entries.get(j).getValue();
                assertFalse(Arrays.equals(shapeA, shapeB),
                        a + " and " + b + " have identical recipe shapes");
                assertFalse(Arrays.equals(horizontalMirror(shapeA), shapeB),
                        a + " and " + b + " are horizontal mirrors of each other "
                                + "and will collide into one craftable recipe in-game");
            }
        }
    }

    @Test
    void ingredientCountsMatchTheSpecifiedRecipeCosts() {
        assertIngredientCounts(RelicPattern.TUNNEL, 1, 2);
        assertIngredientCounts(RelicPattern.ASCEND, 3, 3);
        assertIngredientCounts(RelicPattern.DESCEND, 3, 3);
        assertIngredientCounts(RelicPattern.EXCAVATE, 3, 6);
    }

    private static void assertIngredientCounts(RelicPattern pattern, int expectedAmethyst, int expectedRedstone) {
        String[] shape = RelicRecipeRegistry.SHAPES.get(pattern);
        int amethyst = 0;
        int redstone = 0;
        for (String row : shape) {
            for (char c : row.toCharArray()) {
                if (c == 'A') {
                    amethyst++;
                } else if (c == 'R') {
                    redstone++;
                }
            }
        }
        assertEquals(expectedAmethyst, amethyst, pattern + " amethyst shard count");
        assertEquals(expectedRedstone, redstone, pattern + " redstone dust count");
    }

    private static String[] horizontalMirror(String[] shape) {
        String[] mirrored = new String[shape.length];
        for (int i = 0; i < shape.length; i++) {
            mirrored[i] = new StringBuilder(shape[i]).reverse().toString();
        }
        return mirrored;
    }
}
