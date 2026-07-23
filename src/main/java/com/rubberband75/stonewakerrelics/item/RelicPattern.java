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
            case TUNNEL -> NamedTextColor.RED;
            case ASCEND -> NamedTextColor.GREEN;
            case DESCEND -> NamedTextColor.LIGHT_PURPLE;
            case EXCAVATE -> NamedTextColor.BLUE;
        };
    }

    /** A short, new-player-friendly line describing what the relic does, shown in its lore. */
    public String description() {
        return switch (this) {
            case TUNNEL -> "Digs a narrow tunnel through stone.";
            case ASCEND -> "Carves a staircase climbing upward.";
            case DESCEND -> "Carves a staircase sinking downward.";
            case EXCAVATE -> "Clears a wide open chamber.";
        };
    }

    /**
     * Which {@link EnchantmentPattern} this relic applies at an anvil — see
     * {@code RelicAnvilListener}. Tunnel's narrow path becomes a walkway
     * (Bridging); Excavate's wide room becomes a filled chamber (Filling);
     * Ascend/Descend become the climbing/sinking staircase enchantments of
     * the same name, capitalized differently only because the relic and the
     * enchantment are independently-shaped things now, not because the
     * relationship is any less direct.
     */
    public EnchantmentPattern enchantment() {
        return switch (this) {
            case TUNNEL -> EnchantmentPattern.BRIDGING;
            case ASCEND -> EnchantmentPattern.ASCENDING;
            case DESCEND -> EnchantmentPattern.DESCENDING;
            case EXCAVATE -> EnchantmentPattern.FILLING;
        };
    }
}
