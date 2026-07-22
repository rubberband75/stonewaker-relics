package com.rubberband75.stonewakerrelics.config;

/**
 * Where a reaction's travel direction comes from. {@code BLOCK_FACE} derives
 * it from the clicked block face (mining: into the wall you're mining;
 * bridging: outward from the block you placed against), falling back to the
 * player's look direction only when that face is vertical (top/bottom) and
 * so carries no horizontal intent. {@code LOOK_DIRECTION} always uses the
 * player's own facing (snapped to N/S/E/W), ignoring the clicked face
 * entirely — the vanilla-stairs behavior: clicking the side of a neighboring
 * block still extends the direction you're walking.
 */
public enum DirectionSource {
    BLOCK_FACE("block-face"),
    LOOK_DIRECTION("look-direction");

    private final String argument;

    DirectionSource(String argument) {
        this.argument = argument;
    }

    /** The token used both in {@code config.yml} and in
     * {@code /stonewaker config direction <mining|bridging> <argument>}. */
    public String argument() {
        return argument;
    }

    public static DirectionSource fromArgument(String value) {
        for (DirectionSource source : values()) {
            if (source.argument.equalsIgnoreCase(value)) {
                return source;
            }
        }
        return null;
    }
}
