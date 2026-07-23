package com.rubberband75.stonewakerrelics.reaction;

import com.rubberband75.stonewakerrelics.config.PatternShape;
import com.rubberband75.stonewakerrelics.config.PluginSettings;
import com.rubberband75.stonewakerrelics.item.EnchantedBlockDefinition;
import com.rubberband75.stonewakerrelics.item.EnchantedBlockFactory;
import com.rubberband75.stonewakerrelics.item.EnchantmentPattern;
import com.rubberband75.stonewakerrelics.item.RelicDefinition;
import com.rubberband75.stonewakerrelics.item.RelicFactory;
import com.rubberband75.stonewakerrelics.item.RelicPattern;
import com.rubberband75.stonewakerrelics.player.PlayerPreferences;
import com.rubberband75.stonewakerrelics.player.VerticalPreference;
import com.rubberband75.stonewakerrelics.ui.ReactionBossBar;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.function.Consumer;
import java.util.function.Supplier;
import org.bukkit.Bukkit;
import org.bukkit.GameMode;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.block.BlockState;
import org.bukkit.entity.Player;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.PlayerInventory;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.util.Vector;

public final class ReactionManager {

    private final JavaPlugin plugin;
    private final Supplier<PluginSettings> settings;
    private final BlockEligibilityService eligibility;
    private final RelicFactory relicFactory;
    private final EnchantedBlockFactory enchantedBlockFactory;
    private final PlayerPreferences playerPreferences;
    private final ReactionPreview preview;
    private final ReactionBossBar bossBars;

    /**
     * Every player's concurrently-running jobs. A relic isn't reserved by
     * tagging the physical item (relics in one stack must share identical
     * ItemMeta to stack at all, so per-item "spent" state would immediately
     * split the stack) — instead, "how many relics are spoken for" is simply
     * how many of a player's entries here share that relic's pattern; see
     * {@link #canStart}. Actual consumption happens once per job, the moment
     * its first secondary block successfully breaks; see
     * {@link #maybeConsumeRelic}.
     */
    private final Map<UUID, List<ReactionJob>> activeJobs = new HashMap<>();
    private final Set<UUID> generatedBreakPlayers = new HashSet<>();
    private final Set<UUID> generatedPlacePlayers = new HashSet<>();

    private int budgetTick = -1;
    private int globalBrokenThisTick;

    public ReactionManager(JavaPlugin plugin, Supplier<PluginSettings> settings,
            BlockEligibilityService eligibility, RelicFactory relicFactory,
            EnchantedBlockFactory enchantedBlockFactory, PlayerPreferences playerPreferences) {
        this.plugin = plugin;
        this.settings = settings;
        this.eligibility = eligibility;
        this.relicFactory = relicFactory;
        this.enchantedBlockFactory = enchantedBlockFactory;
        this.playerPreferences = playerPreferences;
        this.preview = new ReactionPreview(settings);
        this.bossBars = new ReactionBossBar(settings);
    }

    public boolean isGeneratedBreak(UUID playerId) {
        return generatedBreakPlayers.contains(playerId);
    }

    /** Guards {@code BuildPlacementListener} against reacting to its own synthetic placements. */
    public boolean isGeneratedPlacement(UUID playerId) {
        return generatedPlacePlayers.contains(playerId);
    }

    /**
     * Whether {@code player} can start another MINE reaction with
     * {@code definition} right now: fewer than {@code max-concurrent-reactions}
     * already running, and at least one relic in the offhand stack not already
     * claimed by one of the player's own in-progress MINE reactions (see
     * {@link #activeJobs}). Only MINE jobs count toward the reservation —
     * BUILD jobs never hold a physical relic at all (theirs was already spent
     * at the anvil that made the Fill-enchanted block; see
     * {@link #canStartBuild}), so including them here would double-count
     * against an offhand stack they never actually reserved from. Only jobs
     * that haven't consumed their relic yet count as "reserved" — once a
     * job's relic is actually consumed (see {@link #maybeConsumeRelic}), the
     * offhand stack has already shrunk to reflect that, so counting it again
     * here would double-charge the same relic.
     *
     * <p>Creative players skip the reservation check entirely: a creative
     * job's relic never actually gets consumed (see {@link #maybeConsumeRelic}),
     * so it would otherwise stay "reserved" against the current offhand stack
     * amount for the job's whole lifetime — silently capping concurrency at
     * whatever the stack happens to be (often 1) instead of
     * {@code max-concurrent-reactions}, the setting that's actually supposed
     * to govern this. The reservation check exists to avoid starting more
     * reactions than physical relics exist to back; that constraint is
     * meaningless in creative, where nothing is ever actually consumed.
     */
    public boolean canStart(Player player, RelicDefinition definition) {
        List<ReactionJob> jobs = activeJobs.getOrDefault(player.getUniqueId(), List.of());
        if (jobs.size() >= settings.get().maxConcurrentReactions) {
            return false;
        }
        if (player.getGameMode() == GameMode.CREATIVE) {
            return true;
        }
        long reserved = jobs.stream()
                .filter(job -> job.mode == ReactionJob.Mode.MINE
                        && job.minePattern == definition.pattern() && !job.relicConsumed)
                .count();
        int available = player.getInventory().getItemInOffHand().getAmount();
        return reserved < available;
    }

    /**
     * Whether {@code player} can start another BUILD reaction right now: just
     * {@code max-concurrent-reactions}, shared with MINE jobs via the same
     * {@link #activeJobs} count. No relic-reservation check applies — a BUILD
     * job's relic was already spent when its Fill-enchanted block was made at
     * the anvil, so there's nothing left to reserve; the only remaining
     * resource is the enchanted stack in hand, which the placement/consumption
     * path (see {@link #placeOne}) already governs on its own.
     */
    public boolean canStartBuild(Player player) {
        List<ReactionJob> jobs = activeJobs.getOrDefault(player.getUniqueId(), List.of());
        return jobs.size() < settings.get().maxConcurrentReactions;
    }

    /**
     * {@code hitFace} must be non-null: every pattern mines horizontally and
     * needs a real raytraced face, both for direction and (for Ascend/Descend)
     * which cell of its origin column/row the mined block occupies.
     */
    public void start(Player player, RelicDefinition definition, Block originBlock, BlockFace hitFace) {
        PluginSettings s = settings.get();
        RelicPattern pattern = definition.pattern();

        Vector look = player.getLocation().getDirection();
        BlockPosition direction = ReactionPlanner.resolveDirection(
                s.miningDirectionSource, hitFace, look.getX(), look.getZ());

        BlockPosition origin = BlockPosition.of(originBlock);
        VerticalPreference preference = playerPreferences.verticalPreference(player);
        BlockPosition companionOffset = ReactionPlanner.resolveCompanionOffset(
                preference, originBlock.getY(), player.getLocation().getBlockY());
        PatternShape shape = definition.hasShapeOverride() ? definition.shapeOverride() : s.relicShapeFor(pattern);
        Set<BlockPosition> region = ReactionPlanner.regionForMine(
                pattern, origin, direction, hitFace, companionOffset, shape);
        List<BlockPosition> adjacency = ReactionPlanner.adjacencyFor(ReactionPlanner.signForMine(pattern));
        int totalWaves = region.size();
        int planned = Math.min(region.size(), s.maxBlocksPerReaction);

        ReactionJob job = ReactionJob.forMine(player.getUniqueId(), player.getWorld().getUID(),
                origin, originBlock.getType(), direction, region, adjacency, pattern, totalWaves, planned);
        activeJobs.computeIfAbsent(player.getUniqueId(), k -> new ArrayList<>()).add(job);

        job.task = Bukkit.getScheduler().runTaskTimer(plugin,
                () -> tick(job), s.initialPreviewDelayTicks, 1L);
        debug(job, "started (" + definition.displayName() + ", waves=" + totalWaves
                + ", planned=" + planned + ")");
    }

    /**
     * Starts a build reaction: {@code originBlock} is a Fill-enchanted block
     * the player just placed normally (against {@code placedAgainstFace}),
     * and the job continues placing more of the same material outward from
     * there, drawn from the rest of that stack — see {@link #placeOne}. No
     * relic is reserved or consumed here; it was already spent at the anvil
     * that made the enchanted block (see {@code RelicAnvilListener}).
     *
     * <p>Every enchantment has its own independently-configured shape
     * ({@code enchantments.*}, unrelated to its source relic's own mining
     * shape) and its own dedicated geometry via
     * {@link ReactionPlanner#regionForBuild} — Bridging/Filling are flat
     * columns, Ascending is a rows staircase, Descending is a columns
     * staircase; see {@code RELICS.md} for why the pairing with each mining
     * pattern's own algorithm is deliberately "rotated."
     */
    public void startBuild(Player player, EnchantedBlockDefinition definition, Block originBlock,
            BlockFace placedAgainstFace) {
        PluginSettings s = settings.get();
        EnchantmentPattern pattern = definition.pattern();

        Vector look = player.getLocation().getDirection();
        BlockPosition direction = ReactionPlanner.resolveDirection(
                s.buildDirectionSource, placedAgainstFace, look.getX(), look.getZ());

        BlockPosition origin = BlockPosition.of(originBlock);
        VerticalPreference preference = playerPreferences.verticalPreference(player);
        BlockPosition companionOffset = ReactionPlanner.resolveCompanionOffset(
                preference, originBlock.getY(), player.getLocation().getBlockY());
        PatternShape shape = definition.hasShapeOverride() ? definition.shapeOverride() : s.enchantmentShapeFor(pattern);
        Set<BlockPosition> region = ReactionPlanner.regionForBuild(pattern, origin, direction, companionOffset, shape);
        List<BlockPosition> adjacency = ReactionPlanner.adjacencyFor(ReactionPlanner.signForBuild(pattern));
        int totalWaves = region.size();
        int planned = Math.min(region.size(), s.maxBlocksPerReaction);

        ReactionJob job = ReactionJob.forBuild(player.getUniqueId(), player.getWorld().getUID(),
                origin, originBlock.getType(), direction, region, adjacency, pattern, totalWaves, planned);
        activeJobs.computeIfAbsent(player.getUniqueId(), k -> new ArrayList<>()).add(job);

        job.task = Bukkit.getScheduler().runTaskTimer(plugin,
                () -> tick(job), s.initialPreviewDelayTicks, 1L);
        debug(job, "build started (" + pattern.displayName() + ", waves=" + totalWaves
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
        World world = player.getWorld();
        advanceFades(job, world);
        switch (job.phase) {
            case VERIFY_ORIGIN -> verifyOrigin(job, player, world);
            case PREVIEW -> tickPreview(job, world);
            case BREAK -> tickBreak(job, player, world);
        }
    }

    private void verifyOrigin(ReactionJob job, Player player, World world) {
        Block origin = job.origin.toBlock(world);
        boolean verified = job.mode == ReactionJob.Mode.BUILD
                ? origin.getType() == job.originMaterial
                : origin.getType() != job.originMaterial;
        if (!verified) {
            cleanup(job, job.mode == ReactionJob.Mode.BUILD
                    ? "origin block was not placed (synthetic or reverted placement)"
                    : "origin block was not removed (synthetic or reverted break)");
            return;
        }
        // The origin block already broke or placed via the vanilla event before
        // this job existed; count it toward the job's total so the boss bar (and
        // the "N total" figure in the relic's lore) share one consistent
        // denominator.
        job.blocksBroken++;
        bossBars.show(job, player);
        bossBars.update(job);
        startNextWave(job, player, world);
    }

    private void startNextWave(ReactionJob job, Player player, World world) {
        PluginSettings s = settings.get();
        if (job.wavesCompleted >= job.totalWaves) {
            cleanup(job, "depth reached");
            return;
        }
        if (job.blocksBroken >= s.maxBlocksPerReaction) {
            cleanup(job, "total block cap reached");
            return;
        }
        Set<BlockPosition> candidates = ReactionPlanner.regionBoundedWave(job.frontier, job.visited, job.region,
                job.adjacency);
        job.visited.addAll(candidates);
        ItemStack mainHand = player.getInventory().getItemInMainHand();
        boolean building = job.mode == ReactionJob.Mode.BUILD;
        List<BlockPosition> eligible = new ArrayList<>(candidates.size());
        for (BlockPosition pos : candidates) {
            boolean ok = building
                    ? isBuildPlaceable(world, pos, mainHand, job)
                    : eligibility.isEligible(world, pos, mainHand);
            if (ok) {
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
        // Build blocks don't exist yet at wave start — nothing to crack, same
        // reasoning as tickPreview's MINE-only guard below.
        if (job.mode == ReactionJob.Mode.MINE) {
            preview.sendProgress(job, world, waveAll, previewProgress(0, s.waveDelayTicks));
        }
        debug(job, "wave " + (job.wavesCompleted + 1) + ": " + waveAll.size()
                + " blocks in " + trimmed.size() + " rings");
    }

    private void tickPreview(ReactionJob job, World world) {
        PluginSettings s = settings.get();
        job.previewElapsed++;
        // Build blocks don't exist yet at this point, so there's nothing to
        // crack a preview onto — they get their own crack-and-heal animation
        // after being placed instead; see placeOne/advanceFades. The pacing
        // (wave-delay-ticks pause before the ring loop starts) still applies
        // to both modes equally.
        if (job.mode == ReactionJob.Mode.MINE) {
            preview.sendProgress(job, world, job.currentWaveAll,
                    previewProgress(job.previewElapsed, s.waveDelayTicks));
        }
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
            attempts += job.mode == ReactionJob.Mode.BUILD
                    ? placeOne(job, player, world, pos)
                    : breakOne(job, player, world, pos);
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
                completeWave(job, player, world);
            }
        }
    }

    /** Returns the number of breakBlock attempts consumed from the budget. */
    private int breakOne(ReactionJob job, Player player, World world, BlockPosition pos) {
        ItemStack mainHand = player.getInventory().getItemInMainHand();
        if (!eligibility.isToolAllowed(mainHand)) {
            cancelFor(job.playerId, "tool no longer allowed");
            return 0;
        }
        if (!eligibility.isEligible(world, pos, mainHand)) {
            preview.clearOne(job, world, pos);
            return 0;
        }
        Block block = pos.toBlock(world);
        Material before = block.getType();
        boolean hadTool = !mainHand.getType().isAir();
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
            preview.spawnBurst(job, world, pos);
            maybeConsumeRelic(job, player);
        }
        if (hadTool && player.getInventory().getItemInMainHand().getType().isAir()) {
            cancelFor(job.playerId, "tool broke");
        }
        return 1;
    }

    /**
     * Whether a BUILD job may place at {@code pos} right now: the position
     * itself must be open ({@link BlockEligibilityService#isPlaceableLocation})
     * and {@code mainHand} must still be a Fill-enchanted block matching this
     * job's own enchantment pattern and material — a stack the player
     * switched away from, or one that's simply run out, no longer matches.
     */
    private boolean isBuildPlaceable(World world, BlockPosition pos, ItemStack mainHand, ReactionJob job) {
        return enchantedBlockFactory.matches(mainHand, job.buildPattern, job.originMaterial)
                && eligibility.isPlaceableLocation(world, pos);
    }

    /**
     * Places one build block, mirroring {@link #breakOne}'s structure and
     * tick/budget pacing exactly: same per-tick budget accounting, same
     * "revalidate right before acting" and "main hand governs every reaction"
     * rules, just inverted (placing material instead of removing rock). Fires
     * a real {@link BlockPlaceEvent} so other plugins' protection checks see
     * and can cancel each placement, same as {@code Player#breakBlock} already
     * lets them see and cancel every secondary break. Never touches a relic —
     * a BUILD job's relic was already spent at the anvil that made the
     * Fill-enchanted block in the first place; see {@link #startBuild}.
     */
    private int placeOne(ReactionJob job, Player player, World world, BlockPosition pos) {
        ItemStack mainHand = player.getInventory().getItemInMainHand();
        if (!enchantedBlockFactory.matches(mainHand, job.buildPattern, job.originMaterial)) {
            cancelFor(job.playerId, "build material no longer allowed");
            return 0;
        }
        if (mainHand.getAmount() <= 0) {
            cancelFor(job.playerId, "out of build material");
            return 0;
        }
        if (!eligibility.isPlaceableLocation(world, pos)) {
            preview.clearOne(job, world, pos);
            return 0;
        }
        Block block = pos.toBlock(world);
        BlockState before = block.getState();
        Material material = mainHand.getType();
        block.setType(material, true);
        Block against = block.getRelative(BlockFace.DOWN);
        BlockPlaceEvent event = new BlockPlaceEvent(
                block, before, against, mainHand, player, true, EquipmentSlot.HAND);
        generatedPlacePlayers.add(job.playerId);
        try {
            Bukkit.getPluginManager().callEvent(event);
        } finally {
            generatedPlacePlayers.remove(job.playerId);
        }
        if (event.isCancelled()) {
            before.update(true, false);
            return 1;
        }
        // Creative never loses the blocks it places, same as vanilla.
        if (player.getGameMode() != GameMode.CREATIVE) {
            mainHand.setAmount(mainHand.getAmount() - 1);
            player.getInventory().setItemInMainHand(mainHand);
        }
        job.currentWaveSuccesses.add(pos);
        job.blocksBroken++;
        bossBars.update(job);
        // Show up cracked, then heal back to clean over waveDelayTicks — the
        // inverse of the mining preview's crack-up-then-break animation.
        job.fadeTicksElapsed.put(pos, 0);
        preview.sendProgress(job, world, List.of(pos), 0.9f);
        preview.spawnBurst(job, world, pos);
        return 1;
    }

    /**
     * Placed build blocks show up cracked and heal back to clean over
     * {@code waveDelayTicks} ticks — run every tick regardless of phase so a
     * block keeps healing even while later rings or waves are still in
     * progress. No-op for mining jobs, which never populate {@code fadeTicksElapsed}.
     */
    private void advanceFades(ReactionJob job, World world) {
        if (job.fadeTicksElapsed.isEmpty()) {
            return;
        }
        int duration = Math.max(1, settings.get().waveDelayTicks);
        Iterator<Map.Entry<BlockPosition, Integer>> it = job.fadeTicksElapsed.entrySet().iterator();
        while (it.hasNext()) {
            Map.Entry<BlockPosition, Integer> entry = it.next();
            int elapsed = entry.getValue() + 1;
            if (elapsed >= duration) {
                preview.clearOne(job, world, entry.getKey());
                it.remove();
            } else {
                entry.setValue(elapsed);
                float progress = 0.9f * (1f - (float) elapsed / duration);
                preview.sendProgress(job, world, List.of(entry.getKey()), progress);
            }
        }
    }

    /**
     * Creative players never lose the blocks/items they interact with in
     * vanilla; relics follow the same rule and are never consumed there.
     * Otherwise consumes exactly once per job, the first time this is called
     * with a successful secondary break.
     */
    private void maybeConsumeRelic(ReactionJob job, Player player) {
        if (!job.relicConsumed && player.getGameMode() != GameMode.CREATIVE) {
            job.relicConsumed = true;
            consumeRelic(job);
        }
    }

    private void completeWave(ReactionJob job, Player player, World world) {
        for (BlockPosition pos : job.currentWaveAll) {
            // A build block that just placed is still fading via advanceFades()
            // (see the field's own javadoc) — clearing its overlay here would cut
            // that heal animation short. advanceFades() clears it itself once done.
            if (!job.fadeTicksElapsed.containsKey(pos)) {
                preview.clearOne(job, world, pos);
            }
        }
        job.wavesCompleted++;
        job.frontier = new ArrayList<>(job.currentWaveSuccesses);
        if (job.frontier.isEmpty()) {
            cleanup(job, "all branches stopped");
            return;
        }
        startNextWave(job, player, world);
    }

    private static float previewProgress(int elapsedTicks, int waveDelayTicks) {
        return Math.min(0.9f, (elapsedTicks + 1.0f) / (waveDelayTicks + 1.0f));
    }

    /**
     * All of a player's reactions share the same one main hand, so a tool
     * breaking ends every reaction that player has running, not just
     * whichever one happened to be mid-break when it happened.
     */
    public void onToolBreak(Player player, ItemStack brokenItem) {
        if (brokenItem == null) {
            return;
        }
        for (ToolCategory category : settings.get().enabledToolCategories) {
            if (category.matches(brokenItem.getType())) {
                cancelFor(player.getUniqueId(), "tool broke");
                return;
            }
        }
    }

    /** Cancels every active reaction for {@code playerId}. Returns how many were cancelled. */
    public int cancelFor(UUID playerId, String reason) {
        List<ReactionJob> jobs = activeJobs.get(playerId);
        if (jobs == null || jobs.isEmpty()) {
            return 0;
        }
        List<ReactionJob> snapshot = List.copyOf(jobs);
        for (ReactionJob job : snapshot) {
            cleanup(job, reason);
        }
        return snapshot.size();
    }

    public void cancelAll(String reason) {
        List<ReactionJob> jobs = activeJobs.values().stream().flatMap(List::stream).toList();
        for (ReactionJob job : jobs) {
            cleanup(job, reason);
        }
    }

    /** Idempotent; every finish/cancel path ends here. */
    private void cleanup(ReactionJob job, String reason) {
        if (job.finished) {
            return;
        }
        job.finished = true;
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
        List<ReactionJob> jobs = activeJobs.get(job.playerId);
        if (jobs != null) {
            jobs.remove(job);
            if (jobs.isEmpty()) {
                activeJobs.remove(job.playerId);
            }
        }
        debug(job, "ended: " + reason + " (" + job.blocksBroken + " blocks, "
                + job.wavesCompleted + " waves)");
    }

    /**
     * Relics are one-time use, but only once the reaction proves out: this
     * runs from {@link #maybeConsumeRelic} the moment a job's first secondary
     * block successfully breaks, not at job end. An origin block whose chain
     * immediately dead-ends (no eligible neighbors at all) never calls this,
     * so the relic is never touched — a one-time buffer against wasting a
     * relic on a spot that can't actually chain. Checks the offhand first —
     * the common case — but the relic may have already been moved elsewhere
     * by the time this runs (swapping hands no longer cancels the reaction),
     * so this falls back to searching the rest of the inventory (main hand
     * included) for a matching stack. If it's gone entirely (dropped, given
     * away), there's nothing left to consume and this is a no-op. MINE jobs
     * only — see {@link #maybeConsumeRelic}'s only caller.
     */
    private void consumeRelic(ReactionJob job) {
        Player player = Bukkit.getPlayer(job.playerId);
        if (player == null) {
            return;
        }
        PlayerInventory inventory = player.getInventory();
        if (consumeIfMatches(job.minePattern, inventory.getItemInOffHand(), inventory::setItemInOffHand)) {
            return;
        }
        ItemStack[] contents = inventory.getStorageContents();
        for (int slot = 0; slot < contents.length; slot++) {
            int s = slot;
            if (consumeIfMatches(job.minePattern, contents[slot], item -> inventory.setItem(s, item))) {
                return;
            }
        }
    }

    /** Returns true (and consumes one) if {@code stack} is a relic matching {@code pattern}. */
    private boolean consumeIfMatches(RelicPattern pattern, ItemStack stack, Consumer<ItemStack> setter) {
        Optional<RelicDefinition> parsed = relicFactory.parse(stack);
        if (parsed.isEmpty() || parsed.get().pattern() != pattern) {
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
