package com.rubberband75.stonewakerrelics.listener;

import com.rubberband75.stonewakerrelics.config.PluginSettings;
import com.rubberband75.stonewakerrelics.item.RelicDefinition;
import com.rubberband75.stonewakerrelics.item.RelicFactory;
import com.rubberband75.stonewakerrelics.item.RelicPattern;
import com.rubberband75.stonewakerrelics.reaction.BlockEligibilityService;
import com.rubberband75.stonewakerrelics.reaction.ReactionManager;
import java.util.Optional;
import java.util.function.Supplier;
import org.bukkit.block.BlockFace;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.BlockPlaceEvent;

/**
 * Ascend and Descend's other activation: instead of mining with a tool, place
 * one of the whitelisted bridging materials while holding an Ascend or Descend
 * relic in the offhand, and the reaction continues placing a staircase of that
 * material outward (and, per the relic's own {@code y-offset}, up or down)
 * from there. Mirrors {@link MiningListener}'s gate order and gesture exactly,
 * just off {@link BlockPlaceEvent} instead of a block break. Gated server-wide
 * by {@code bridging.enabled} (default {@code false}) — there's no permission
 * for this feature, only the config toggle.
 */
public final class BridgePlacementListener implements Listener {

    private final Supplier<PluginSettings> settings;
    private final RelicFactory relicFactory;
    private final BlockEligibilityService eligibility;
    private final ReactionManager manager;

    public BridgePlacementListener(Supplier<PluginSettings> settings, RelicFactory relicFactory,
            BlockEligibilityService eligibility, ReactionManager manager) {
        this.settings = settings;
        this.relicFactory = relicFactory;
        this.eligibility = eligibility;
        this.manager = manager;
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onBlockPlace(BlockPlaceEvent event) {
        Player player = event.getPlayer();
        if (manager.isGeneratedPlacement(player.getUniqueId())) {
            return;
        }
        PluginSettings s = settings.get();
        if (!s.bridgingEnabled) {
            return;
        }
        if (player.isSneaking() != s.mustSneak) {
            return;
        }
        if (!s.isGameModeEnabled(player.getGameMode())) {
            return;
        }
        if (!s.isWorldEnabled(player.getWorld().getName())) {
            return;
        }
        if (!player.hasPermission("stonewaker.use")) {
            return;
        }
        Optional<RelicDefinition> relic = relicFactory.parse(player.getInventory().getItemInOffHand());
        if (relic.isEmpty()) {
            return;
        }
        RelicPattern pattern = relic.get().pattern();
        if (pattern != RelicPattern.ASCEND && pattern != RelicPattern.DESCEND) {
            return;
        }
        if (!eligibility.isMaterialAllowed(event.getItemInHand())) {
            return;
        }
        if (!manager.canStart(player, relic.get())) {
            return;
        }
        // BlockPlaceEvent has no getBlockFace(); derive it from which face of the
        // reference block the new block appeared on, same meaning as a raytraced
        // hit face (the face of the block that was "clicked" to place against).
        BlockFace against = event.getBlockAgainst().getFace(event.getBlock());
        if (against == null) {
            return;
        }
        manager.startBridge(player, relic.get(), event.getBlock(), against);
    }
}
