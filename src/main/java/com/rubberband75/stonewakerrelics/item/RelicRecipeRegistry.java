package com.rubberband75.stonewakerrelics.item;

import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.ShapedRecipe;
import org.bukkit.plugin.java.JavaPlugin;

/**
 * Registers each relic's shaped crafting recipe with the server. Every
 * recipe uses only plain vanilla ingredients (Amethyst Shard, Redstone
 * Dust), so vanilla clients see and learn them normally — no resource pack
 * or client mod required.
 */
public final class RelicRecipeRegistry {

    private final JavaPlugin plugin;
    private final RelicFactory relicFactory;

    public RelicRecipeRegistry(JavaPlugin plugin, RelicFactory relicFactory) {
        this.plugin = plugin;
        this.relicFactory = relicFactory;
    }

    public void registerAll() {
        // A R = Amethyst Shard, Redstone Dust; blank = empty grid slot.
        register("tunnel_relic", RelicPattern.TUNNEL,
                " A ",
                " R ",
                " R ");
        register("ascend_relic", RelicPattern.ASCEND,
                "  A",
                " AR",
                "ARR");
        register("descend_relic", RelicPattern.DESCEND,
                "A  ",
                "RA ",
                "RRA");
        register("excavate_relic", RelicPattern.EXCAVATE,
                "AAA",
                "RRR",
                "RRR");
    }

    private void register(String keyName, RelicPattern pattern, String row1, String row2, String row3) {
        NamespacedKey key = new NamespacedKey(plugin, keyName);
        ItemStack result = relicFactory.createRelic(new RelicDefinition(pattern), 1);
        ShapedRecipe recipe = new ShapedRecipe(key, result);
        recipe.shape(row1, row2, row3);
        recipe.setIngredient('A', Material.AMETHYST_SHARD);
        recipe.setIngredient('R', Material.REDSTONE);
        // Idempotent across /stonewaker reload and repeated onEnable calls
        // (e.g. a plugin manager reload): remove any stale prior registration
        // under this key before adding the current shape.
        plugin.getServer().removeRecipe(key);
        plugin.getServer().addRecipe(recipe);
    }
}
