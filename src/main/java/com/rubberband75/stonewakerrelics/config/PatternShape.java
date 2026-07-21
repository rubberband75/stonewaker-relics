package com.rubberband75.stonewakerrelics.config;

/**
 * A relic pattern's configurable footprint: {@code depth} columns stepping
 * forward along the mining direction, each column a {@code width x height}
 * cross-section centered on the mining line, shifting {@code yOffset} blocks
 * vertically per column (0 = flat, like Tunnel/Excavate; nonzero = a
 * staircase, like Ascend/Descend). See {@code ReactionPlanner.buildRegion}.
 *
 * <p>Values are silently clamped to sane bounds rather than rejected — a bad
 * config value should never crash the plugin. {@code width} is additionally
 * forced odd, since every column is centered on the mining line and an even
 * width has no center cell to center on.
 */
public record PatternShape(int width, int height, int depth, int yOffset) {

    public static final int MIN_WIDTH = 1;
    public static final int MAX_WIDTH = 21;
    public static final int MIN_HEIGHT = 1;
    public static final int MAX_HEIGHT = 32;
    public static final int MIN_DEPTH = 1;
    public static final int MAX_DEPTH = 64;
    public static final int MIN_Y_OFFSET = -8;
    public static final int MAX_Y_OFFSET = 8;

    public PatternShape {
        width = oddify(clamp(width, MIN_WIDTH, MAX_WIDTH));
        height = clamp(height, MIN_HEIGHT, MAX_HEIGHT);
        depth = clamp(depth, MIN_DEPTH, MAX_DEPTH);
        yOffset = clamp(yOffset, MIN_Y_OFFSET, MAX_Y_OFFSET);
    }

    /** How many blocks this shape totals, including the mined block itself. */
    public int totalBlocks() {
        return width * height * depth;
    }

    private static int oddify(int value) {
        return value % 2 == 0 ? value + 1 : value;
    }

    private static int clamp(int value, int min, int max) {
        return Math.max(min, Math.min(max, value));
    }
}
