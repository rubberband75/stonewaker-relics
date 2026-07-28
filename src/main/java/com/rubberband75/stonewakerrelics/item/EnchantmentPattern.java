package com.rubberband75.stonewakerrelics.item;

import net.kyori.adventure.text.format.NamedTextColor;

/**
 * The four Fill-enchantments a relic can be spent at an anvil to apply — see
 * {@code RelicPattern#enchantment()} for which relic gives which, and
 * {@code RelicAnvilListener}/{@code EnchantedBlockFactory} for how. Distinct
 * from {@link RelicPattern}: a relic pattern's *mining* geometry and its
 * *build* geometry are no longer the same shape (see
 * {@code ReactionPlanner#regionForMine}/{@code #regionForBuild}), so this is
 * its own identity, with its own {@code enchantments.*} shape config, rather
 * than reusing {@link RelicPattern} with a forced height.
 */
public enum EnchantmentPattern {
    BRIDGING("Bridging"),
    FILLING("Filling"),
    ASCENDING("Ascending"),
    DESCENDING("Descending");

    private final String displayName;

    EnchantmentPattern(String displayName) {
        this.displayName = displayName;
    }

    public String displayName() {
        return displayName;
    }

    /**
     * Matches the accent color of the relic pattern this enchantment comes
     * from (see {@link RelicPattern#enchantment()}) — kept as its own switch,
     * not derived by reverse lookup, same convention {@code RelicPattern}
     * and {@code ReactionBossBar} already use for their own parallel color
     * mappings: if a color ever changes, every switch needs updating by hand.
     */
    public NamedTextColor accentColor() {
        return switch (this) {
            case BRIDGING -> NamedTextColor.RED;
            case ASCENDING -> NamedTextColor.GREEN;
            case DESCENDING -> NamedTextColor.LIGHT_PURPLE;
            case FILLING -> NamedTextColor.BLUE;
        };
    }
}
