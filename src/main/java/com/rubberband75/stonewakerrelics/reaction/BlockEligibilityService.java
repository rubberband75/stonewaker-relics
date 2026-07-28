package com.rubberband75.stonewakerrelics.reaction;

import com.rubberband75.stonewakerrelics.config.PluginSettings;
import java.util.function.Supplier;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.block.BlockState;
import org.bukkit.block.Container;
import org.bukkit.block.TileState;
import org.bukkit.block.data.BlockData;
import org.bukkit.block.data.Levelled;
import org.bukkit.inventory.ItemStack;

public final class BlockEligibilityService {

    /**
     * Where a liquid source could flow in from once {@code block} opens up:
     * any horizontal neighbor, or straight above (liquids don't flow upward,
     * so the block below is deliberately not checked). See {@link #isEligible}.
     */
    private static final BlockFace[] LIQUID_CHECK_FACES = {
            BlockFace.UP, BlockFace.NORTH, BlockFace.SOUTH, BlockFace.EAST, BlockFace.WEST
    };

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
     * unloaded chunk would synchronously load it. Every relic is unbounded:
     * any eligible mineable block qualifies, regardless of the originally
     * mined block's type. {@code tool} is whatever is in the player's main
     * hand at the moment this is checked — the same "use whatever's
     * currently held" rule secondary breaks have always followed.
     */
    public boolean isEligible(World world, BlockPosition pos, ItemStack tool) {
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
        if (s.needCorrectTool) {
            BlockData blockData = block.getBlockData();
            if (blockData.requiresCorrectToolForDrops() && !blockData.isPreferredTool(tool)) {
                return false;
            }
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
        if (s.protectLiquidNeighbors && isNextToOrUnderneathLiquidSource(block)) {
            return false;
        }
        return true;
    }

    /**
     * Whether a liquid source (not merely flowing/falling liquid) sits next to
     * {@code block} or directly above it — either position a source could flow
     * into once {@code block} is removed. A flowing/falling liquid isn't itself
     * a persistent supply, so only the source matters here.
     */
    private static boolean isNextToOrUnderneathLiquidSource(Block block) {
        for (BlockFace face : LIQUID_CHECK_FACES) {
            Block neighbor = block.getRelative(face);
            if (neighbor.isLiquid() && isLiquidSource(neighbor)) {
                return true;
            }
        }
        return false;
    }

    private static boolean isLiquidSource(Block liquidBlock) {
        return liquidBlock.getBlockData() instanceof Levelled levelled && levelled.getLevel() == 0;
    }

    /** Whether {@code item} is on the anvil allowlist of materials that may be Fill-enchanted. */
    public boolean isFillMaterialAllowed(ItemStack item) {
        if (item == null || item.getType().isAir()) {
            return false;
        }
        return settings.get().buildAllowedBlocks.contains(item.getType());
    }

    /**
     * Whether a build reaction may place into {@code pos} right now. Mirrors
     * {@link #isEligible}'s bounds/chunk-loaded checks, but for placing into
     * empty space rather than breaking something solid: the target must be
     * air (not water, grass, or any other vanilla-replaceable block — v1
     * keeps this strict). Doesn't check material identity — a build job
     * already knows its own pattern/material pairing from the block that's
     * placing it; see {@code EnchantedBlockFactory#matches}. A position
     * that's already solid isn't a failure so much as a natural stop: the
     * build reconnected with existing ground.
     */
    public boolean isPlaceableLocation(World world, BlockPosition pos) {
        if (!world.isChunkLoaded(pos.x() >> 4, pos.z() >> 4)) {
            return false;
        }
        if (pos.y() < world.getMinHeight() || pos.y() >= world.getMaxHeight()) {
            return false;
        }
        Block block = world.getBlockAt(pos.x(), pos.y(), pos.z());
        return block.getType().isAir();
    }
}
