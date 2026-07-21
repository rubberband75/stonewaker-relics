package com.rubberband75.stonewakerrelics.item;

import net.kyori.adventure.text.format.NamedTextColor;

public enum RelicPattern {
    TUNNEL("Tunnel"),
    ASCEND("Ascend"),
    DESCEND("Descend"),
    EXCAVATE("Excavate");

    private final String displayName;

    RelicPattern(String displayName) {
        this.displayName = displayName;
    }

    public String displayName() {
        return displayName;
    }

    /**
     * The pattern's identity color, used for the relic's item name. Kept in
     * sync by hand with {@code ReactionBossBar}'s boss bar colors (a
     * different Adventure color type, {@code BossBar.Color}, with no
     * built-in conversion from this one) — same four colors, same pattern.
     */
    public NamedTextColor accentColor() {
        return switch (this) {
            case TUNNEL -> NamedTextColor.GREEN;
            case ASCEND -> NamedTextColor.WHITE;
            case DESCEND -> NamedTextColor.BLUE;
            case EXCAVATE -> NamedTextColor.RED;
        };
    }
}
