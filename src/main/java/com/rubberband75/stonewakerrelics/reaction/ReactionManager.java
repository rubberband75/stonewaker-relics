package com.rubberband75.stonewakerrelics.reaction;

import com.rubberband75.stonewakerrelics.config.PluginSettings;
import com.rubberband75.stonewakerrelics.item.RelicDefinition;
import com.rubberband75.stonewakerrelics.item.RelicFactory;
import com.rubberband75.stonewakerrelics.item.RelicPattern;
import com.rubberband75.stonewakerrelics.ui.ReactionBossBar;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Random;
import java.util.Set;
import java.util.UUID;
import java.util.function.Consumer;
import java.util.function.Supplier;
import java.util.random.RandomGenerator;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.PlayerInventory;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.util.Vector;

public final class ReactionManager {

    private final JavaPlugin plugin;
    private final Supplier<PluginSettings> settings;
    private final BlockEligibilityService eligibility;
    private final RelicFactory relicFactory;
    private final ReactionPreview preview;
    private final ReactionBossBar bossBars;

    private final Map<UUID, ReactionJob> activeJobs = new HashMap<>();
    private final Set<UUID> generatedBreakPlayers = new HashSet<>();
    private final RandomGenerator random = new Random();

    private int budgetTick = -1;
    private int globalBrokenThisTick;

    public ReactionManager(JavaPlugin plugin, Supplier<PluginSettings> settings,
            BlockEligibilityService eligibility, RelicFactory relicFactory) {
        this.plugin = plugin;
        this.settings = settings;
        this.eligibility = eligibility;
        this.relicFactory = relicFactory;
        this.preview = new ReactionPreview(settings);
        this.bossBars = new ReactionBossBar(settings);
    }

    public boolean isGeneratedBreak(UUID playerId) {
        return generatedBreakPlayers.contains(playerId);
    }

    public boolean hasActiveJob(UUID playerId) {
        return activeJobs.containsKey(playerId);
    }

    public void start(Player player, RelicDefinition definition, Block originBlock,
            BlockFace hitFace, BlockPosition fallbackDirection) {
        PluginSettings s = settings.get();
        RelicPattern pattern = definition.pattern();
        BlockPosition direction;
        if (hitFace != null) {
            BlockFace mining = hitFace.getOppositeFace();
            direction = new BlockPosition(mining.getModX(), mining.getModY(), mining.getModZ());
        } else {
            direction = fallbackDirection;
        }
        boolean horizontalOnly = pattern == RelicPattern.TUNNEL || pattern == RelicPattern.STAIRS
                || pattern == RelicPattern.STAIRS_UP || pattern == RelicPattern.LEVEL;
        if (horizontalOnly && direction.y() != 0) {
            // The hit face was the top or bottom of the block (e.g. the crosshair
            // grazed the exposed top edge of a block sticking out of the wall) —
            // that face carries no horizontal intent, and these patterns never
            // mine vertically, so fall back to the player's look yaw instead.
            Vector look = player.getLocation().getDirection();
            direction = ReactionPlanner.horizontalDirectionFromLook(look.getX(), look.getZ());
        }
        int effectiveDepth = Math.min(definition.depth(), s.maxDepth);
        int lineDepth = effectiveDepth * s.boreDepthMultiplier;

        BlockPosition origin = BlockPosition.of(originBlock);
        Set<BlockPosition> region = null;
        int totalWaves;
        // Region-bounded patterns (Tunnel/Stairs/Level) cap waves at the region's
        // own cell count. That's not just generous, it's necessary: the region is
        // real terrain, not guaranteed solid, so eligibility gaps can force the
        // flood-fill through a winding path far longer than the region's
        // straight-line span (e.g. a sparse, corridor-shaped Level area). A
        // spanning walk of N cells never needs more than N-1 hops, so N waves is
        // always enough — and never wasted, since the reaction still ends the
        // moment nothing new is reachable (see startNextWave's "frontier
        // exhausted" cleanup), not when the cap is hit.
        if (pattern == RelicPattern.TUNNEL) {
            BlockPosition companionOffset = ReactionPlanner.tunnelCompanionOffset(
                    originBlock.getY(), player.getLocation().getBlockY());
            region = ReactionPlanner.tunnelRegion(origin, direction, companionOffset, lineDepth);
            totalWaves = region.size();
        } else if (pattern == RelicPattern.STAIRS || pattern == RelicPattern.STAIRS_UP) {
            // Stairs: role depends only on which face was hit, not player
            // position — a side hit makes the mined block column 0's middle,
            // top/bottom hits make it the bottom/top. Always resolves, so
            // Stairs always starts a reaction.
            // Stairs Up: always starts at the bottom of column 0 regardless of
            // hit face — ascending is "build a ramp up from where I'm mining,"
            // so the mined block is always the floor of that ramp.
            int role = pattern == RelicPattern.STAIRS_UP ? 0 : ReactionPlanner.stairsRoleForHitFace(hitFace);
            BlockPosition columnBase = origin.offset(0, -role, 0);
            BlockPosition verticalStep = pattern == RelicPattern.STAIRS_UP
                    ? ReactionPlanner.UP
                    : ReactionPlanner.DOWN;
            region = ReactionPlanner.stairsRegion(columnBase, direction, verticalStep, lineDepth);
            totalWaves = region.size();
        } else if (pattern == RelicPattern.LEVEL) {
            int forward = RelicDefinition.levelForward(effectiveDepth);
            int side = RelicDefinition.levelSide(effectiveDepth);
            region = ReactionPlanner.levelRegion(origin, direction, forward, side);
            totalWaves = region.size();
        } else if (pattern == RelicPattern.BORE) {
            totalWaves = lineDepth;
        } else {
            totalWaves = effectiveDepth;
        }
        int planned = pattern == RelicPattern.SHATTER
                ? expectedShatterBlocks(effectiveDepth, s)
                : Math.min(
                        definition.theoreticalSecondaryBlocks(effectiveDepth, s.boreDepthMultiplier),
                        s.maxBlocksPerReaction);

        ReactionJob job = new ReactionJob(player.getUniqueId(), player.getWorld().getUID(),
                origin, originBlock.getType(), direction, region, definition,
                effectiveDepth, totalWaves, planned);
        activeJobs.put(player.getUniqueId(), job);

        if (effectiveDepth < definition.depth() && s.actionbarMessages) {
            player.sendActionBar(Component.text(
                    "Relic depth limited to " + effectiveDepth + " on this server",
                    NamedTextColor.GRAY));
        }

        job.task = Bukkit.getScheduler().runTaskTimer(plugin,
                () -> tick(job), s.initialPreviewDelayTicks, 1L);
        debug(job, "started (" + definition.displayName() + ", waves=" + totalWaves
                + ", planned=" + planned + ")");
    }

    private void tick(ReactionJob job) {
        try {
            tickInner(job);
        } catch (Exception ex) {
            plugin.getLogger().severe("Reaction tick failed, cancelling: " + ex);
            cleanup(job, "internal error");
        }
    }

    private void tickInner(ReactionJob job) {
        if (job.finished) {
            return;
        }
        Player player = Bukkit.getPlayer(job.playerId);
        if (player == null || !player.getWorld().getUID().equals(job.worldId)) {
            cleanup(job, "player left or changed world");
            return;
        }
        Optional<RelicDefinition> offhand = relicFactory.parse(player.getInventory().getItemInOffHand());
        if (offhand.isEmpty() || !offhand.get().equals(job.definition)) {
            cleanup(job, "relic left the offhand");
            return;
        }
        World world = player.getWorld();
        switch (job.phase) {
            case VERIFY_ORIGIN -> verifyOrigin(job, player, world);
            case PREVIEW -> tickPreview(job, world);
            case BREAK -> tickBreak(job, player, world);
        }
    }

    private void verifyOrigin(ReactionJob job, Player player, World world) {
        Block origin = job.origin.toBlock(world);
        if (origin.getType() == job.originMaterial) {
            cleanup(job, "origin block was not removed (synthetic or reverted break)");
            return;
        }
        bossBars.show(job, player);
        startNextWave(job, world);
    }

    private void startNextWave(ReactionJob job, World world) {
        PluginSettings s = settings.get();
        if (job.wavesCompleted >= job.totalWaves) {
            cleanup(job, "depth reached");
            return;
        }
        if (job.blocksBroken >= s.maxBlocksPerReaction) {
            cleanup(job, "total block cap reached");
            return;
        }
        RelicPattern pattern = job.definition.pattern();
        Set<BlockPosition> candidates;
        if (pattern == RelicPattern.TUNNEL || pattern == RelicPattern.LEVEL) {
            candidates = ReactionPlanner.regionBoundedWave(job.frontier, job.visited, job.region,
                    ReactionPlanner.FAULT_OFFSETS);
        } else if (pattern == RelicPattern.STAIRS || pattern == RelicPattern.STAIRS_UP) {
            // Diagonal propagation: adjacent stair columns are only edge-adjacent
            // (see ReactionPlanner.stairsRegion), so face-only offsets would need
            // extra bridge hops to cross columns. Shatter's 26-neighbor offsets
            // connect same-row cells straight across, one column to the next.
            candidates = ReactionPlanner.regionBoundedWave(job.frontier, job.visited, job.region,
                    ReactionPlanner.SHATTER_OFFSETS);
        } else {
            candidates = ReactionPlanner.nextWave(pattern, job.direction, job.frontier, job.visited);
        }
        job.visited.addAll(candidates);
        Collection<BlockPosition> rolled = candidates;
        if (pattern == RelicPattern.SHATTER) {
            rolled = ReactionPlanner.applyBreakChance(candidates,
                    shatterChanceForWave(s, job.wavesCompleted + 1), random);
        }
        List<BlockPosition> eligible = new ArrayList<>(rolled.size());
        for (BlockPosition pos : rolled) {
            if (eligibility.isEligible(world, pos, job.originMaterial, job.definition.attunement())) {
                eligible.add(pos);
            }
        }
        if (eligible.isEmpty()) {
            cleanup(job, "frontier exhausted");
            return;
        }

        BlockPosition pole = ReactionPlanner.poleFor(job.origin, job.direction, job.wavesCompleted + 1);
        List<List<BlockPosition>> rings = ReactionPlanner.orderIntoRings(eligible, pole, s.maxRingsPerWave);

        int allowance = s.maxBlocksPerReaction - job.blocksBroken;
        List<List<BlockPosition>> trimmed = new ArrayList<>();
        List<BlockPosition> waveAll = new ArrayList<>();
        for (List<BlockPosition> ring : rings) {
            if (allowance <= 0) {
                break;
            }
            List<BlockPosition> kept = ring.size() <= allowance
                    ? ring
                    : new ArrayList<>(ring.subList(0, allowance));
            trimmed.add(kept);
            waveAll.addAll(kept);
            allowance -= kept.size();
        }

        job.rings = trimmed;
        job.currentWaveAll = waveAll;
        job.currentWaveSuccesses.clear();
        job.ringIndex = 0;
        job.previewElapsed = 0;
        job.phase = ReactionJob.Phase.PREVIEW;

        preview.beginWave(job, world, waveAll);
        preview.sendProgress(job, world, waveAll, previewProgress(0, s.waveDelayTicks));
        debug(job, "wave " + (job.wavesCompleted + 1) + ": " + waveAll.size()
                + " blocks in " + trimmed.size() + " rings");
    }

    private void tickPreview(ReactionJob job, World world) {
        PluginSettings s = settings.get();
        job.previewElapsed++;
        preview.sendProgress(job, world, job.currentWaveAll,
                previewProgress(job.previewElapsed, s.waveDelayTicks));
        if (job.previewElapsed >= s.waveDelayTicks) {
            job.phase = ReactionJob.Phase.BREAK;
            job.ringDelayCounter = 0;
            job.ringQueue = new ArrayDeque<>(job.rings.isEmpty() ? List.of() : job.rings.get(0));
        }
    }

    private void tickBreak(ReactionJob job, Player player, World world) {
        if (job.ringDelayCounter > 0) {
            job.ringDelayCounter--;
            return;
        }
        PluginSettings s = settings.get();
        int currentTick = Bukkit.getCurrentTick();
        if (currentTick != budgetTick) {
            budgetTick = currentTick;
            globalBrokenThisTick = 0;
        }
        int budget = Math.min(s.maxBlocksPerTickPerReaction, s.maxBlocksPerTickGlobal - globalBrokenThisTick);
        if (budget <= 0) {
            return;
        }
        int attempts = 0;
        while (attempts < budget && !job.ringQueue.isEmpty() && !job.finished) {
            BlockPosition pos = job.ringQueue.poll();
            attempts += breakOne(job, player, world, pos);
        }
        globalBrokenThisTick += attempts;
        if (job.finished) {
            return;
        }
        if (job.ringQueue.isEmpty()) {
            job.ringIndex++;
            if (job.ringIndex < job.rings.size()) {
                job.ringQueue = new ArrayDeque<>(job.rings.get(job.ringIndex));
                job.ringDelayCounter = s.ringDelayTicks;
            } else {
                completeWave(job, world);
            }
        }
    }

    /** Returns the number of breakBlock attempts consumed from the budget. */
    private int breakOne(ReactionJob job, Player player, World world, BlockPosition pos) {
        if (!eligibility.isEligible(world, pos, job.originMaterial, job.definition.attunement())) {
            preview.clearOne(job, world, pos);
            return 0;
        }
        Block block = pos.toBlock(world);
        Material before = block.getType();
        boolean hadTool = !player.getInventory().getItemInMainHand().getType().isAir();
        boolean ok;
        generatedBreakPlayers.add(job.playerId);
        try {
            ok = player.breakBlock(block);
        } finally {
            generatedBreakPlayers.remove(job.playerId);
        }
        preview.clearOne(job, world, pos);
        boolean success = ok && block.getType() != before;
        if (success) {
            job.currentWaveSuccesses.add(pos);
            job.blocksBroken++;
            bossBars.update(job);
        }
        if (hadTool && player.getInventory().getItemInMainHand().getType().isAir()) {
            cleanup(job, "tool broke");
        }
        return 1;
    }

    private void completeWave(ReactionJob job, World world) {
        for (BlockPosition pos : job.currentWaveAll) {
            preview.clearOne(job, world, pos);
        }
        job.wavesCompleted++;
        job.frontier = new ArrayList<>(job.currentWaveSuccesses);
        if (job.frontier.isEmpty()) {
            cleanup(job, "all branches stopped");
            return;
        }
        startNextWave(job, world);
    }

    private static float previewProgress(int elapsedTicks, int waveDelayTicks) {
        return Math.min(0.9f, (elapsedTicks + 1.0f) / (waveDelayTicks + 1.0f));
    }

    private static double shatterChanceForWave(PluginSettings s, int waveNumber) {
        return s.shatterBreakChance * Math.pow(s.shatterChanceDecayPerWave, waveNumber - 1);
    }

    /** Expected Shatter total under the configured chances, for boss bar progress. */
    private static int expectedShatterBlocks(int depth, PluginSettings s) {
        double total = 0;
        for (int n = 1; n <= depth; n++) {
            int outer = 2 * n + 1;
            int inner = 2 * n - 1;
            int shellSize = outer * outer * outer - inner * inner * inner;
            total += shellSize * Math.min(1.0, shatterChanceForWave(s, n));
        }
        return Math.max(1, Math.min(s.maxBlocksPerReaction, (int) Math.round(total)));
    }

    public void onToolBreak(Player player, ItemStack brokenItem) {
        ReactionJob job = activeJobs.get(player.getUniqueId());
        if (job == null || brokenItem == null) {
            return;
        }
        for (ToolCategory category : settings.get().enabledToolCategories) {
            if (category.matches(brokenItem.getType())) {
                cleanup(job, "tool broke");
                return;
            }
        }
    }

    public boolean cancelFor(UUID playerId, String reason) {
        ReactionJob job = activeJobs.get(playerId);
        if (job == null) {
            return false;
        }
        cleanup(job, reason);
        return true;
    }

    public void cancelAll(String reason) {
        for (ReactionJob job : List.copyOf(activeJobs.values())) {
            cleanup(job, reason);
        }
    }

    /** Idempotent; every finish/cancel path ends here. */
    private void cleanup(ReactionJob job, String reason) {
        if (job.finished) {
            return;
        }
        job.finished = true;
        consumeRelic(job);
        if (job.task != null) {
            job.task.cancel();
            job.task = null;
        }
        World world = Bukkit.getWorld(job.worldId);
        if (world != null) {
            preview.clearAll(job, world);
        } else {
            job.overlayIds.clear();
        }
        bossBars.hide(job);
        activeJobs.remove(job.playerId, job);
        debug(job, "ended: " + reason + " (" + job.blocksBroken + " blocks, "
                + job.wavesCompleted + " waves)");
    }

    /**
     * Relics are one-time use: whatever ends the reaction, natural completion
     * or a cancel, consumes one relic. Checks the offhand first — the common
     * case — but a reaction can also end because the relic left the offhand
     * (e.g. the player pressed F to swap hands mid-reaction), and it
     * shouldn't survive that either, so this falls back to searching the
     * rest of the inventory (main hand included) for a matching stack. If
     * it's gone entirely (dropped, given away), there's nothing left to
     * consume and this is a no-op.
     */
    private void consumeRelic(ReactionJob job) {
        Player player = Bukkit.getPlayer(job.playerId);
        if (player == null) {
            return;
        }
        PlayerInventory inventory = player.getInventory();
        if (consumeIfMatches(job.definition, inventory.getItemInOffHand(), inventory::setItemInOffHand)) {
            return;
        }
        ItemStack[] contents = inventory.getStorageContents();
        for (int slot = 0; slot < contents.length; slot++) {
            int s = slot;
            if (consumeIfMatches(job.definition, contents[slot], item -> inventory.setItem(s, item))) {
                return;
            }
        }
    }

    /** Returns true (and consumes one) if {@code stack} matches {@code definition}. */
    private boolean consumeIfMatches(RelicDefinition definition, ItemStack stack, Consumer<ItemStack> setter) {
        Optional<RelicDefinition> parsed = relicFactory.parse(stack);
        if (parsed.isEmpty() || !parsed.get().equals(definition)) {
            return false;
        }
        if (stack.getAmount() <= 1) {
            setter.accept(null);
        } else {
            stack.setAmount(stack.getAmount() - 1);
            setter.accept(stack);
        }
        return true;
    }

    private void debug(ReactionJob job, String message) {
        if (settings.get().debug) {
            plugin.getLogger().info("[reaction " + job.playerId + "] " + message);
        }
    }
}
