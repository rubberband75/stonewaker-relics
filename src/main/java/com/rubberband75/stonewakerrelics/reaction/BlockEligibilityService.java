package com.rubberband75.stonewakerrelics.reaction;

import com.rubberband75.stonewakerrelics.config.PluginSettings;
import com.rubberband75.stonewakerrelics.item.RelicAttunement;
import java.util.function.Supplier;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.block.BlockState;
import org.bukkit.block.Container;
import org.bukkit.block.TileState;
import org.bukkit.inventory.ItemStack;

public final class BlockEligibilityService {

    private final Supplier<PluginSettings> settings;

    public BlockEligibilityService(Supplier<PluginSettings> settings) {
        this.settings = settings;
    }

    public boolean isToolAllowed(ItemStack tool) {
        if (tool == null || tool.getType().isAir()) {
            return false;
        }
        for (ToolCategory category : settings.get().enabledToolCategories) {
            if (category.matches(tool.getType())) {
                return true;
            }
        }
        return false;
    }

    /**
     * The chunk-loaded check runs before any block access; getBlockAt on an
     * unloaded chunk would synchronously load it.
     */
    public boolean isEligible(World world, BlockPosition pos, Material originMaterial,
            RelicAttunement attunement) {
        if (!world.isChunkLoaded(pos.x() >> 4, pos.z() >> 4)) {
            return false;
        }
        if (pos.y() < world.getMinHeight() || pos.y() >= world.getMaxHeight()) {
            return false;
        }
        Block block = world.getBlockAt(pos.x(), pos.y(), pos.z());
        Material type = block.getType();
        if (type.isAir() || block.isLiquid()) {
            return false;
        }
        if (type.getHardness() < 0) {
            return false;
        }
        PluginSettings s = settings.get();
        if (s.unboundedMaterialDenylist.contains(type)) {
            return false;
        }
        if (attunement == RelicAttunement.ATTUNED && !sameGroup(type, originMaterial)) {
            return false;
        }
        if (s.protectContainers || s.protectBlockEntities) {
            BlockState state = block.getState();
            if (s.protectContainers && state instanceof Container) {
                return false;
            }
            if (s.protectBlockEntities && state instanceof TileState) {
                return false;
            }
        }
        return true;
    }

    /**
     * Attuned matching hook. MVP: every material is its own group. A
     * material-groups config (e.g. IRON_ORE + DEEPSLATE_IRON_ORE) plugs in
     * here later.
     */
    public boolean sameGroup(Material a, Material b) {
        return a == b;
    }
}
