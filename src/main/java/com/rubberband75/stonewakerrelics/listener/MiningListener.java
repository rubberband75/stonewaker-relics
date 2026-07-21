package com.rubberband75.stonewakerrelics.listener;

import com.rubberband75.stonewakerrelics.config.PluginSettings;
import com.rubberband75.stonewakerrelics.item.RelicDefinition;
import com.rubberband75.stonewakerrelics.item.RelicFactory;
import com.rubberband75.stonewakerrelics.reaction.BlockEligibilityService;
import com.rubberband75.stonewakerrelics.reaction.ReactionManager;
import java.util.Optional;
import java.util.function.Supplier;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeInstance;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.util.RayTraceResult;

public final class MiningListener implements Listener {

    private final Supplier<PluginSettings> settings;
    private final RelicFactory relicFactory;
    private final BlockEligibilityService eligibility;
    private final ReactionManager manager;

    public MiningListener(Supplier<PluginSettings> settings, RelicFactory relicFactory,
            BlockEligibilityService eligibility, ReactionManager manager) {
        this.settings = settings;
        this.relicFactory = relicFactory;
        this.eligibility = eligibility;
        this.manager = manager;
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onBlockBreak(BlockBreakEvent event) {
        Player player = event.getPlayer();
        if (manager.isGeneratedBreak(player.getUniqueId())) {
            return;
        }
        PluginSettings s = settings.get();
        // mustSneak flips which stance activates a reaction: true requires sneaking,
        // false (the default) requires not sneaking — sneaking bypasses/cancels it.
        if (player.isSneaking() != s.mustSneak) {
            return;
        }
        if (!s.isGameModeEnabled(player.getGameMode())) {
            return;
        }
        if (!s.isWorldEnabled(player.getWorld().getName())) {
            return;
        }
        if (manager.hasActiveJob(player.getUniqueId())) {
            return;
        }
        if (!player.hasPermission("stonewaker.use")) {
            return;
        }
        Optional<RelicDefinition> relic = relicFactory.parse(player.getInventory().getItemInOffHand());
        if (relic.isEmpty()) {
            return;
        }
        if (!eligibility.isToolAllowed(player.getInventory().getItemInMainHand())) {
            return;
        }
        Block block = event.getBlock();
        BlockFace hitFace = rayTraceHitFace(player, block);
        if (hitFace == null) {
            // Every remaining pattern mines horizontally from a real hit face —
            // Descend also needs it to pick which row of its origin column the
            // mined block occupies. No face, no reaction.
            return;
        }
        manager.start(player, relic.get(), block, hitFace);
    }

    private static BlockFace rayTraceHitFace(Player player, Block block) {
        AttributeInstance attribute = player.getAttribute(Attribute.BLOCK_INTERACTION_RANGE);
        double reach = (attribute != null ? attribute.getValue() : 4.5) + 1.0;
        RayTraceResult result = player.rayTraceBlocks(reach);
        if (result == null || result.getHitBlock() == null || !block.equals(result.getHitBlock())) {
            return null;
        }
        return result.getHitBlockFace();
    }
}
