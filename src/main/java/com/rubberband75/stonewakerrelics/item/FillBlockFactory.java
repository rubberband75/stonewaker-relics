package com.rubberband75.stonewakerrelics.item;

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
 * an anvil, see {@code RelicAnvilListener}) with a relic pattern. The block's
 * own {@link Material} is untouched by enchanting — only its {@code ItemMeta}
 * (name/lore/PDC) changes — so it still places, textures, and behaves as the
 * real block; placing one is what {@code FillPlacementListener} watches for
 * to start a {@code ReactionManager} fill job, which then keeps consuming
 * identical neighbors from the same stack. Reuses the {@code item_type}/
 * {@code pattern} PDC keys' *names* from {@link RelicFactory} (same strings,
 * separate key instances) — deliberately: it means {@link #isPlainItem} also
 * rejects an actual relic fed into the anvil's material slot, since a relic's
 * own {@code item_type} value ({@code RELIC}) is neither {@code null} nor
 * {@code FILL_BLOCK}.
 */
public final class FillBlockFactory {

    private static final String ITEM_TYPE = "FILL_BLOCK";

    private final NamespacedKey itemTypeKey;
    private final NamespacedKey patternKey;

    public FillBlockFactory(JavaPlugin plugin) {
        this.itemTypeKey = new NamespacedKey(plugin, "item_type");
        this.patternKey = new NamespacedKey(plugin, "pattern");
    }

    public ItemStack createFillBlock(Material material, RelicPattern pattern, int amount) {
        ItemStack item = new ItemStack(material, Math.max(1, amount));
        item.editMeta(meta -> {
            meta.displayName(Component.text(pattern.displayName() + " Fill", pattern.accentColor())
                    .decoration(TextDecoration.ITALIC, false));
            meta.lore(List.of(
                    Component.text("Place to begin filling", NamedTextColor.GRAY)
                            .decoration(TextDecoration.ITALIC, false),
                    Component.text("Enchanted by a " + pattern.displayName() + " Relic", NamedTextColor.DARK_GRAY)
                            .decoration(TextDecoration.ITALIC, true)));
            meta.setEnchantmentGlintOverride(true);
            PersistentDataContainer pdc = meta.getPersistentDataContainer();
            pdc.set(itemTypeKey, PersistentDataType.STRING, ITEM_TYPE);
            pdc.set(patternKey, PersistentDataType.STRING, pattern.name());
        });
        return item;
    }

    public Optional<RelicPattern> parse(ItemStack item) {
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
            return Optional.of(RelicPattern.valueOf(patternName.toUpperCase(Locale.ROOT)));
        } catch (IllegalArgumentException ex) {
            return Optional.empty();
        }
    }

    /** Whether {@code item} is a Fill-enchanted {@code material} for {@code pattern} exactly — what a running fill job needs from each next block in the stack. */
    public boolean matches(ItemStack item, RelicPattern pattern, Material material) {
        if (item == null || item.getType() != material) {
            return false;
        }
        return parse(item).map(p -> p == pattern).orElse(false);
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
