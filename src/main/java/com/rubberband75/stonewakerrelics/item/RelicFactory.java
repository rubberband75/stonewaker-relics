package com.rubberband75.stonewakerrelics.item;

import com.rubberband75.stonewakerrelics.config.PatternShape;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextDecoration;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.inventory.ItemStack;
import org.bukkit.persistence.PersistentDataContainer;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.java.JavaPlugin;

public final class RelicFactory {

    public static final int MAX_STACK_SIZE = 16;
    private static final int CURRENT_ITEM_VERSION = 2;

    private final NamespacedKey itemTypeKey;
    private final NamespacedKey patternKey;
    private final NamespacedKey itemVersionKey;
    private final NamespacedKey shapeWidthKey;
    private final NamespacedKey shapeHeightKey;
    private final NamespacedKey shapeLengthKey;

    public RelicFactory(JavaPlugin plugin) {
        this.itemTypeKey = new NamespacedKey(plugin, "item_type");
        this.patternKey = new NamespacedKey(plugin, "pattern");
        this.itemVersionKey = new NamespacedKey(plugin, "item_version");
        this.shapeWidthKey = new NamespacedKey(plugin, "shape_width");
        this.shapeHeightKey = new NamespacedKey(plugin, "shape_height");
        this.shapeLengthKey = new NamespacedKey(plugin, "shape_length");
    }

    public ItemStack createRelic(RelicDefinition definition, int amount) {
        ItemStack item = new ItemStack(materialFor(definition.pattern()), Math.max(1, amount));
        item.editMeta(meta -> {
            meta.displayName(Component.text(definition.displayName(), definition.pattern().accentColor())
                    .decoration(TextDecoration.ITALIC, false));
            List<Component> lore = new ArrayList<>();
            lore.add(loreLine(definition.pattern().description()));
            if (definition.hasShapeOverride()) {
                lore.add(loreLine(dimensionsText(definition.shapeOverride())));
            }
            lore.add(Component.empty());
            lore.add(Component.text("Hold in offhand while mining", NamedTextColor.DARK_GRAY)
                    .decoration(TextDecoration.ITALIC, true));
            meta.lore(lore);
            meta.setMaxStackSize(MAX_STACK_SIZE);
            meta.setEnchantmentGlintOverride(true);
            PersistentDataContainer pdc = meta.getPersistentDataContainer();
            pdc.set(itemTypeKey, PersistentDataType.STRING, "RELIC");
            pdc.set(patternKey, PersistentDataType.STRING, definition.pattern().name());
            pdc.set(itemVersionKey, PersistentDataType.INTEGER, CURRENT_ITEM_VERSION);
            if (definition.hasShapeOverride()) {
                PatternShape shape = definition.shapeOverride();
                pdc.set(shapeWidthKey, PersistentDataType.INTEGER, shape.width());
                pdc.set(shapeHeightKey, PersistentDataType.INTEGER, shape.height());
                pdc.set(shapeLengthKey, PersistentDataType.INTEGER, shape.length());
            }
        });
        return item;
    }

    public Optional<RelicDefinition> parse(ItemStack item) {
        if (item == null || item.getType().isAir() || !item.hasItemMeta()) {
            return Optional.empty();
        }
        PersistentDataContainer pdc = item.getItemMeta().getPersistentDataContainer();
        try {
            String type = pdc.get(itemTypeKey, PersistentDataType.STRING);
            if (!"RELIC".equals(type)) {
                return Optional.empty();
            }
            String patternName = pdc.get(patternKey, PersistentDataType.STRING);
            if (patternName == null) {
                return Optional.empty();
            }
            RelicPattern pattern = RelicPattern.valueOf(patternName.toUpperCase(Locale.ROOT));
            return Optional.of(new RelicDefinition(pattern, readShapeOverride(pdc)));
        } catch (IllegalArgumentException ex) {
            return Optional.empty();
        }
    }

    /** {@code null} unless all three dimensions were stamped onto {@code pdc} by {@link #createRelic}. */
    private PatternShape readShapeOverride(PersistentDataContainer pdc) {
        Integer width = pdc.get(shapeWidthKey, PersistentDataType.INTEGER);
        Integer height = pdc.get(shapeHeightKey, PersistentDataType.INTEGER);
        Integer length = pdc.get(shapeLengthKey, PersistentDataType.INTEGER);
        if (width == null || height == null || length == null) {
            return null;
        }
        return new PatternShape(width, height, length);
    }

    private static String dimensionsText(PatternShape shape) {
        return "Dimensions: " + shape.width() + " wide, " + shape.height() + " tall, " + shape.length() + " long";
    }

    private static Material materialFor(RelicPattern pattern) {
        return switch (pattern) {
            case TUNNEL -> Material.MINER_POTTERY_SHERD;
            case ASCEND -> Material.SHELTER_POTTERY_SHERD;
            case DESCEND -> Material.PRIZE_POTTERY_SHERD;
            case EXCAVATE -> Material.FLOW_POTTERY_SHERD;
        };
    }

    private static Component loreLine(String text) {
        return Component.text(text, NamedTextColor.GRAY).decoration(TextDecoration.ITALIC, false);
    }
}
