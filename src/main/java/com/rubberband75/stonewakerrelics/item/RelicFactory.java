package com.rubberband75.stonewakerrelics.item;

import com.rubberband75.stonewakerrelics.config.PluginSettings;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.function.Supplier;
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

    /** Bore has no distinct texture of its own; everything else does. */
    public static final Material DEFAULT_MATERIAL = Material.AMETHYST_SHARD;
    public static final int MAX_STACK_SIZE = 16;
    private static final int CURRENT_ITEM_VERSION = 1;

    private final NamespacedKey itemTypeKey;
    private final NamespacedKey patternKey;
    private final NamespacedKey attunementKey;
    private final NamespacedKey depthKey;
    private final NamespacedKey itemVersionKey;
    private final Supplier<PluginSettings> settings;

    public RelicFactory(JavaPlugin plugin, Supplier<PluginSettings> settings) {
        this.itemTypeKey = new NamespacedKey(plugin, "item_type");
        this.patternKey = new NamespacedKey(plugin, "pattern");
        this.attunementKey = new NamespacedKey(plugin, "attunement");
        this.depthKey = new NamespacedKey(plugin, "depth");
        this.itemVersionKey = new NamespacedKey(plugin, "item_version");
        this.settings = settings;
    }

    public ItemStack createRelic(RelicDefinition definition, int amount) {
        ItemStack item = new ItemStack(materialFor(definition.pattern()), Math.max(1, amount));
        item.editMeta(meta -> {
            meta.displayName(Component.text(definition.displayName(), NamedTextColor.LIGHT_PURPLE)
                    .decoration(TextDecoration.ITALIC, false));
            PluginSettings s = settings.get();
            int theoretical = definition.theoreticalSecondaryBlocks(definition.depth(), s.boreDepthMultiplier);
            meta.lore(List.of(
                    loreLine("Pattern: " + definition.pattern().displayName()),
                    loreLine("Attunement: " + definition.attunement().displayName()),
                    loreLine("Depth: " + RomanNumerals.toRoman(definition.depth())),
                    loreLine("Up to " + theoretical + " extra blocks"),
                    Component.empty(),
                    Component.text("Hold in offhand while mining", NamedTextColor.DARK_GRAY)
                            .decoration(TextDecoration.ITALIC, true)));
            meta.setMaxStackSize(MAX_STACK_SIZE);
            meta.setEnchantmentGlintOverride(true);
            PersistentDataContainer pdc = meta.getPersistentDataContainer();
            pdc.set(itemTypeKey, PersistentDataType.STRING, "RELIC");
            pdc.set(patternKey, PersistentDataType.STRING, definition.pattern().name());
            pdc.set(attunementKey, PersistentDataType.STRING, definition.attunement().name());
            pdc.set(depthKey, PersistentDataType.INTEGER, definition.depth());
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
            String attunementName = pdc.get(attunementKey, PersistentDataType.STRING);
            Integer depth = pdc.get(depthKey, PersistentDataType.INTEGER);
            if (patternName == null || attunementName == null || depth == null || depth < 1) {
                return Optional.empty();
            }
            RelicPattern pattern = RelicPattern.valueOf(patternName.toUpperCase(Locale.ROOT));
            RelicAttunement attunement = RelicAttunement.valueOf(attunementName.toUpperCase(Locale.ROOT));
            return Optional.of(new RelicDefinition(pattern, attunement, depth));
        } catch (IllegalArgumentException ex) {
            return Optional.empty();
        }
    }

    private static Material materialFor(RelicPattern pattern) {
        return switch (pattern) {
            case BORE -> DEFAULT_MATERIAL;
            case TUNNEL -> Material.MINER_POTTERY_SHERD;
            case STAIRS -> DEFAULT_MATERIAL;
            case STAIRS_UP -> DEFAULT_MATERIAL;
            case LEVEL -> DEFAULT_MATERIAL;
            case FAULT -> Material.NETHER_STAR;
            case SHATTER -> Material.QUARTZ;
        };
    }

    private static Component loreLine(String text) {
        return Component.text(text, NamedTextColor.GRAY).decoration(TextDecoration.ITALIC, false);
    }
}
