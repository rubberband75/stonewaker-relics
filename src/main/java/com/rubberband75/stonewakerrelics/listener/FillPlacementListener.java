package com.rubberband75.stonewakerrelics.listener;

import com.rubberband75.stonewakerrelics.config.PluginSettings;
import com.rubberband75.stonewakerrelics.item.FillBlockFactory;
import com.rubberband75.stonewakerrelics.item.RelicPattern;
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
 * Every pattern's other activation: place a Fill-enchanted block — made at an
 * anvil from a relic plus a whitelisted material stack, see
 * {@link com.rubberband75.stonewakerrelics.listener.RelicAnvilListener} and
 * {@link FillBlockFactory} — and the reaction keeps placing more of the same
 * block outward from there, flood-filling the pattern's shape with material
 * drawn from the rest of that same stack. No offhand relic is involved here
 * at all; the relic behind this stack was already spent at the anvil that
 * enchanted it. Mirrors {@link MiningListener}'s gate order and gesture
 * exactly, just off {@link BlockPlaceEvent} instead of a block break. Gated
 * server-wide by {@code fill.enabled} (default {@code true}) — there's no
 * permission for this, only the config toggle.
 */
public final class FillPlacementListener implements Listener {

    private final Supplier<PluginSettings> settings;
    private final FillBlockFactory fillBlockFactory;
    private final ReactionManager manager;

    public FillPlacementListener(Supplier<PluginSettings> settings, FillBlockFactory fillBlockFactory,
            ReactionManager manager) {
        this.settings = settings;
        this.fillBlockFactory = fillBlockFactory;
        this.manager = manager;
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onBlockPlace(BlockPlaceEvent event) {
        Player player = event.getPlayer();
        if (manager.isGeneratedPlacement(player.getUniqueId())) {
            return;
        }
        PluginSettings s = settings.get();
        if (!s.fillEnabled) {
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
        Optional<RelicPattern> pattern = fillBlockFactory.parse(event.getItemInHand());
        if (pattern.isEmpty()) {
            return;
        }
        if (!manager.canStartFill(player)) {
            return;
        }
        // BlockPlaceEvent has no getBlockFace(); derive it from which face of the
        // reference block the new block appeared on, same meaning as a raytraced
        // hit face (the face of the block that was "clicked" to place against).
        BlockFace against = event.getBlockAgainst().getFace(event.getBlock());
        if (against == null) {
            return;
        }
        manager.startFill(player, pattern.get(), event.getBlock(), against);
    }
}
