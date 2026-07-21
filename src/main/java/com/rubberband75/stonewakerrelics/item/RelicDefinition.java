package com.rubberband75.stonewakerrelics.item;

public record RelicDefinition(RelicPattern pattern, RelicAttunement attunement, int depth) {

    public RelicDefinition {
        if (depth < 1) {
            throw new IllegalArgumentException("depth must be >= 1, got " + depth);
        }
    }

    public String displayName() {
        return attunement.displayName() + " " + pattern.displayName() + " Relic " + RomanNumerals.toRoman(depth);
    }

    /**
     * Maximum number of secondary blocks this definition can break in an
     * unobstructed world, before the total-reaction cap is applied.
     */
    public int theoreticalSecondaryBlocks(int effectiveDepth, int boreDepthMultiplier) {
        return switch (pattern) {
            case BORE -> effectiveDepth * boreDepthMultiplier;
            case TUNNEL -> effectiveDepth * boreDepthMultiplier * 2 + 1;
            case STAIRS, STAIRS_UP -> effectiveDepth * boreDepthMultiplier * 3 + 2;
            case FAULT -> faultCumulative(effectiveDepth);
            case SHATTER -> shatterCumulative(effectiveDepth);
        };
    }

    /** Cumulative blocks within Manhattan distance d, excluding the origin: sum of 4n^2+2. */
    public static int faultCumulative(int depth) {
        int total = 0;
        for (int n = 1; n <= depth; n++) {
            total += 4 * n * n + 2;
        }
        return total;
    }

    /** Cumulative blocks within Chebyshev distance d, excluding the origin: (2d+1)^3 - 1. */
    public static int shatterCumulative(int depth) {
        int side = 2 * depth + 1;
        return side * side * side - 1;
    }
}
