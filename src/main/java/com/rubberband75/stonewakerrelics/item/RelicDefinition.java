package com.rubberband75.stonewakerrelics.item;

import com.rubberband75.stonewakerrelics.config.PatternShape;

/**
 * @param shapeOverride A fixed mining shape stamped onto this specific relic
 *         by {@code /stonewaker give relic}, overriding {@code relics.*} in
 *         config.yml for as long as this item exists — {@code null} for a
 *         relic that just tracks whatever the config currently says.
 */
public record RelicDefinition(RelicPattern pattern, PatternShape shapeOverride) {

    public RelicDefinition(RelicPattern pattern) {
        this(pattern, null);
    }

    public String displayName() {
        return pattern.displayName() + " Relic";
    }

    public boolean hasShapeOverride() {
        return shapeOverride != null;
    }
}
