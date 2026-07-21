package com.rubberband75.stonewakerrelics.item;

import com.rubberband75.stonewakerrelics.reaction.ReactionPlanner;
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

    /** Base material for patterns without a more fitting vanilla item. */
    public static final Material DEFAULT_MATERIAL = Material.AMETHYST_SHARD;
    public static final int MAX_STACK_SIZE = 16;
    private static final int CURRENT_ITEM_VERSION = 2;

    private final NamespacedKey itemTypeKey;
    private final NamespacedKey patternKey;
    private final NamespacedKey itemVersionKey;

    public RelicFactory(JavaPlugin plugin) {
        this.itemTypeKey = new NamespacedKey(plugin, "item_type");
        this.patternKey = new NamespacedKey(plugin, "pattern");
        this.itemVersionKey = new NamespacedKey(plugin, "item_version");
    }

    public ItemStack createRelic(RelicDefinition definition, int amount) {
        ItemStack item = new ItemStack(materialFor(definition.pattern()), Math.max(1, amount));
        item.editMeta(meta -> {
            meta.displayName(Component.text(definition.displayName(), NamedTextColor.LIGHT_PURPLE)
                    .decoration(TextDecoration.ITALIC, false));
            int maxBlocks = ReactionPlanner.maxBlocks(definition.pattern());
            meta.lore(List.of(
                    loreLine("Pattern: " + definition.pattern().displayName()),
                    loreLine("Breaks up to " + maxBlocks + " blocks total"),
                    Component.empty(),
                    Component.text("Hold in offhand while mining", NamedTextColor.DARK_GRAY)
                            .decoration(TextDecoration.ITALIC, true)));
            meta.setMaxStackSize(MAX_STACK_SIZE);
            meta.setEnchantmentGlintOverride(true);
            PersistentDataContainer pdc = meta.getPersistentDataContainer();
            pdc.set(itemTypeKey, PersistentDataType.STRING, "RELIC");
            pdc.set(patternKey, PersistentDataType.STRING, definition.pattern().name());
            pdc.set(itemVersionKey, PersistentDataType.INTEGER, CURRENT_ITEM_VERSION);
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
            return Optional.of(new RelicDefinition(pattern));
        } catch (IllegalArgumentException ex) {
            return Optional.empty();
        }
    }

    private static Material materialFor(RelicPattern pattern) {
        return switch (pattern) {
            case TUNNEL -> Material.MINER_POTTERY_SHERD;
            case ASCEND, DESCEND, EXCAVATE -> DEFAULT_MATERIAL;
        };
    }

    private static Component loreLine(String text) {
        return Component.text(text, NamedTextColor.GRAY).decoration(TextDecoration.ITALIC, false);
    }
}
