package com.rubberband75.stonewakerrelics.item;

import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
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
 *
 * <p>Vanilla Minecraft matches a shaped recipe against a crafting grid AND
 * that grid's horizontal (left-right) mirror — this is why, for example,
 * Shears' two diagonal iron ingots craft from either diagonal. Bukkit's
 * {@link ShapedRecipe} has no way to opt out of that per recipe. Two
 * different relics whose shapes are exact horizontal mirrors of each other
 * therefore collide: the engine treats them as the same recipe, and only
 * one (whichever was registered later) is ever produced. See
 * {@code RelicRecipeRegistryTest} for the check that guards against
 * reintroducing this.
 */
public final class RelicRecipeRegistry {

    /** A R = Amethyst Shard, Redstone Dust; blank = empty grid slot. */
    static final Map<RelicPattern, String[]> SHAPES = buildShapes();

    private static Map<RelicPattern, String[]> buildShapes() {
        Map<RelicPattern, String[]> shapes = new LinkedHashMap<>();
        shapes.put(RelicPattern.TUNNEL, new String[] {" A ", " R ", " R "});
        shapes.put(RelicPattern.ASCEND, new String[] {"  A", " AR", "ARR"});
        // A vertical flip of Ascend, not a horizontal one: same diagonal
        // "staircase" reading and the same 3 Amethyst + 3 Redstone cost, but
        // vertical flips are never auto-matched, so the two stay distinct.
        shapes.put(RelicPattern.DESCEND, new String[] {"ARR", " AR", "  A"});
        shapes.put(RelicPattern.EXCAVATE, new String[] {"AAA", "RRR", "RRR"});
        return Map.copyOf(shapes);
    }

    private final JavaPlugin plugin;
    private final RelicFactory relicFactory;

    public RelicRecipeRegistry(JavaPlugin plugin, RelicFactory relicFactory) {
        this.plugin = plugin;
        this.relicFactory = relicFactory;
    }

    public void registerAll() {
        for (Map.Entry<RelicPattern, String[]> entry : SHAPES.entrySet()) {
            register(entry.getKey(), entry.getValue());
        }
    }

    private void register(RelicPattern pattern, String[] shape) {
        NamespacedKey key = new NamespacedKey(plugin, pattern.name().toLowerCase(Locale.ROOT) + "_relic");
        ItemStack result = relicFactory.createRelic(new RelicDefinition(pattern), 1);
        ShapedRecipe recipe = new ShapedRecipe(key, result);
        recipe.shape(shape);
        recipe.setIngredient('A', Material.AMETHYST_SHARD);
        recipe.setIngredient('R', Material.REDSTONE);
        // Idempotent across /stonewaker reload and repeated onEnable calls
        // (e.g. a plugin manager reload): remove any stale prior registration
        // under this key before adding the current shape.
        plugin.getServer().removeRecipe(key);
        plugin.getServer().addRecipe(recipe);
    }
}
