package com.rubberband75.stonewakerrelics.item;

import com.rubberband75.stonewakerrelics.config.PatternShape;

/**
 * A parsed Fill-enchanted block: which {@link EnchantmentPattern} it carries,
 * and — if {@code /stonewaker give enchanted} baked one in, see
 * {@link EnchantedBlockFactory#createEnchantedBlock(org.bukkit.Material, EnchantmentPattern, PatternShape, int)}
 * — the fixed build shape stamped onto this specific stack, overriding
 * {@code enchantments.*} in config.yml for as long as this item exists.
 */
public record EnchantedBlockDefinition(EnchantmentPattern pattern, PatternShape shapeOverride) {

    public EnchantedBlockDefinition(EnchantmentPattern pattern) {
        this(pattern, null);
    }

    public boolean hasShapeOverride() {
        return shapeOverride != null;
    }
}
