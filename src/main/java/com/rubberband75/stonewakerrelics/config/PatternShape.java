package com.rubberband75.stonewakerrelics.config;

/**
 * A pattern's configurable footprint: {@code width} (perpendicular to travel,
 * centered on the travel line) by {@code height} (vertical) by {@code length}
 * (along the travel direction). What these three numbers actually build —
 * columns stepping forward with the cross-section running along
 * {@code height}, or rows stacking upward/downward with the cross-section
 * running along {@code length} — is a property of which specific relic or
 * enchantment pattern is using this shape, not of the shape itself; see
 * {@code ReactionPlanner.buildColumns}/{@code buildRows}. Every staircase
 * pattern (Ascend, Descend, Ascending, Descending) has a fixed rise/run of
 * exactly 1 block per step — there's no configurable slope anymore.
 *
 * <p>Values are silently clamped to sane bounds rather than rejected — a bad
 * config value should never crash the plugin. {@code width} is additionally
 * forced odd, since every cross-section is centered on the travel line and an
 * even width has no center cell to center on.
 */
public record PatternShape(int width, int height, int length) {

    public static final int MIN_WIDTH = 1;
    public static final int MAX_WIDTH = 21;
    public static final int MIN_HEIGHT = 1;
    public static final int MAX_HEIGHT = 32;
    public static final int MIN_LENGTH = 1;
    public static final int MAX_LENGTH = 64;

    public PatternShape {
        width = oddify(clamp(width, MIN_WIDTH, MAX_WIDTH));
        height = clamp(height, MIN_HEIGHT, MAX_HEIGHT);
        length = clamp(length, MIN_LENGTH, MAX_LENGTH);
    }

    /** How many blocks this shape totals, including the origin block itself. */
    public int totalBlocks() {
        return width * height * length;
    }

    private static int oddify(int value) {
        return value % 2 == 0 ? value + 1 : value;
    }

    private static int clamp(int value, int min, int max) {
        return Math.max(min, Math.min(max, value));
    }
}
