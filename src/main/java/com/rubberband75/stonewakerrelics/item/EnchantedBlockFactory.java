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

/**
 * Fill-enchanted blocks: an ordinary, whitelisted block material tagged (via
 * an anvil, see {@code RelicAnvilListener}) with an {@link EnchantmentPattern}.
 * The block's own {@link Material} is untouched by enchanting — only its
 * {@code ItemMeta} (name/lore/PDC) changes — so it still places, textures,
 * and behaves as the real block; placing one is what
 * {@code BuildPlacementListener} watches for to start a
 * {@code ReactionManager} build job, which then keeps consuming identical
 * neighbors from the same stack. Reuses the {@code item_type}/{@code pattern}
 * PDC keys' *names* from {@link RelicFactory} (same strings, separate key
 * instances) — deliberately: it means {@link #isPlainItem} also rejects an
 * actual relic fed into the anvil's material slot, since a relic's own
 * {@code item_type} value ({@code RELIC}) is neither {@code null} nor
 * {@code FILL_BLOCK}.
 */
public final class EnchantedBlockFactory {

    private static final String ITEM_TYPE = "FILL_BLOCK";

    private final NamespacedKey itemTypeKey;
    private final NamespacedKey patternKey;
    private final NamespacedKey shapeWidthKey;
    private final NamespacedKey shapeHeightKey;
    private final NamespacedKey shapeLengthKey;

    public EnchantedBlockFactory(JavaPlugin plugin) {
        this.itemTypeKey = new NamespacedKey(plugin, "item_type");
        this.patternKey = new NamespacedKey(plugin, "pattern");
        this.shapeWidthKey = new NamespacedKey(plugin, "shape_width");
        this.shapeHeightKey = new NamespacedKey(plugin, "shape_height");
        this.shapeLengthKey = new NamespacedKey(plugin, "shape_length");
    }

    /** Convenience for callers with no per-item shape override, e.g. {@code RelicAnvilListener}'s enchanting recipe. */
    public ItemStack createEnchantedBlock(Material material, EnchantmentPattern pattern, int amount) {
        return createEnchantedBlock(material, pattern, null, amount);
    }

    /** {@code shapeOverride}, when non-null, is stamped onto this stack and fixes its build shape regardless of later {@code enchantments.*} config changes — see {@code /stonewaker give enchanted}. */
    public ItemStack createEnchantedBlock(Material material, EnchantmentPattern pattern, PatternShape shapeOverride,
            int amount) {
        ItemStack item = new ItemStack(material, Math.max(1, amount));
        item.editMeta(meta -> {
            // "{Enchantment} {Material}" (e.g. "Ascending Cobblestone") — the
            // material name is translatable, not a hardcoded string, so it
            // still renders correctly for clients in other languages.
            meta.displayName(Component.text(pattern.displayName() + " ", pattern.accentColor())
                    .append(Component.translatable(material))
                    .decoration(TextDecoration.ITALIC, false));
            List<Component> lore = new ArrayList<>();
            // Just the enchantment name, non-italic — mirrors vanilla's
            // own enchantment tooltip line style, not a lore sentence.
            lore.add(Component.text(pattern.displayName(), NamedTextColor.GRAY)
                    .decoration(TextDecoration.ITALIC, false));
            if (shapeOverride != null) {
                lore.add(Component.text(dimensionsText(shapeOverride), NamedTextColor.GRAY)
                        .decoration(TextDecoration.ITALIC, false));
            }
            lore.add(Component.text("Place to begin building", NamedTextColor.GRAY)
                    .decoration(TextDecoration.ITALIC, false));
            meta.lore(lore);
            meta.setEnchantmentGlintOverride(true);
            PersistentDataContainer pdc = meta.getPersistentDataContainer();
            pdc.set(itemTypeKey, PersistentDataType.STRING, ITEM_TYPE);
            pdc.set(patternKey, PersistentDataType.STRING, pattern.name());
            if (shapeOverride != null) {
                pdc.set(shapeWidthKey, PersistentDataType.INTEGER, shapeOverride.width());
                pdc.set(shapeHeightKey, PersistentDataType.INTEGER, shapeOverride.height());
                pdc.set(shapeLengthKey, PersistentDataType.INTEGER, shapeOverride.length());
            }
        });
        return item;
    }

    public Optional<EnchantedBlockDefinition> parse(ItemStack item) {
        if (item == null || item.getType().isAir() || !item.hasItemMeta()) {
            return Optional.empty();
        }
        PersistentDataContainer pdc = item.getItemMeta().getPersistentDataContainer();
        try {
            String type = pdc.get(itemTypeKey, PersistentDataType.STRING);
            if (!ITEM_TYPE.equals(type)) {
                return Optional.empty();
            }
            String patternName = pdc.get(patternKey, PersistentDataType.STRING);
            if (patternName == null) {
                return Optional.empty();
            }
            EnchantmentPattern pattern = EnchantmentPattern.valueOf(patternName.toUpperCase(Locale.ROOT));
            return Optional.of(new EnchantedBlockDefinition(pattern, readShapeOverride(pdc)));
        } catch (IllegalArgumentException ex) {
            return Optional.empty();
        }
    }

    /** {@code null} unless all three dimensions were stamped onto {@code pdc} by {@link #createEnchantedBlock}. */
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

    /** Whether {@code item} is a Fill-enchanted {@code material} for {@code pattern} exactly — what a running build job needs from each next block in the stack. */
    public boolean matches(ItemStack item, EnchantmentPattern pattern, Material material) {
        if (item == null || item.getType() != material) {
            return false;
        }
        return parse(item).map(definition -> definition.pattern() == pattern).orElse(false);
    }

    /** Whether {@code item} carries no Stonewaker item-identity tag at all — required of the anvil's material slot before it's eligible to become enchanted. */
    public boolean isPlainItem(ItemStack item) {
        if (item == null || !item.hasItemMeta()) {
            return true;
        }
        PersistentDataContainer pdc = item.getItemMeta().getPersistentDataContainer();
        return pdc.get(itemTypeKey, PersistentDataType.STRING) == null;
    }
}
