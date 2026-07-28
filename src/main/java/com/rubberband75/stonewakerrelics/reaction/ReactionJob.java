package com.rubberband75.stonewakerrelics.reaction;

import com.rubberband75.stonewakerrelics.item.EnchantmentPattern;
import com.rubberband75.stonewakerrelics.item.RelicPattern;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Queue;
import java.util.Set;
import java.util.UUID;
import net.kyori.adventure.bossbar.BossBar;
import org.bukkit.Material;
import org.bukkit.scheduler.BukkitTask;

/** Mutable per-reaction state. All access happens on the main thread. */
public final class ReactionJob {

    public enum Phase {
        VERIFY_ORIGIN,
        PREVIEW,
        BREAK
    }

    /** Whether a wave's blocks are removed (mining relics) or placed (Fill-enchanted blocks). */
    public enum Mode {
        MINE,
        BUILD
    }

    public final UUID playerId;
    public final UUID worldId;
    public final BlockPosition origin;
    public final Material originMaterial;
    public final BlockPosition direction;
    /** The pattern's fixed legal footprint; every wave's candidates are drawn from within it. */
    public final Set<BlockPosition> region;
    /** Which neighbor offsets the region floods through; see {@code ReactionPlanner.adjacencyFor}. */
    public final List<BlockPosition> adjacency;
    /** Set (non-null) for MINE jobs only — which relic is mining. */
    public final RelicPattern minePattern;
    /** Set (non-null) for BUILD jobs only — which enchantment is building. */
    public final EnchantmentPattern buildPattern;
    public final int totalWaves;
    public final int plannedTotalBlocks;
    public final Mode mode;

    public final Set<BlockPosition> visited = new HashSet<>();
    public final Set<BlockPosition> currentWaveSuccesses = new LinkedHashSet<>();
    public final Map<BlockPosition, Integer> overlayIds = new HashMap<>();
    public final Set<UUID> viewers = new HashSet<>();
    /**
     * Build blocks only: ticks elapsed since each position was placed, counting
     * up toward {@code waveDelayTicks} while its crack overlay heals back down to
     * clean — see {@code ReactionManager.advanceFades}. Always empty for MINE jobs.
     */
    public final Map<BlockPosition, Integer> fadeTicksElapsed = new HashMap<>();

    public Phase phase = Phase.VERIFY_ORIGIN;
    public List<BlockPosition> frontier = new ArrayList<>();
    public List<List<BlockPosition>> rings = List.of();
    public List<BlockPosition> currentWaveAll = List.of();
    public Queue<BlockPosition> ringQueue = new ArrayDeque<>();
    public int ringIndex;
    public int ringDelayCounter;
    public int previewElapsed;
    public int wavesCompleted;
    public int blocksBroken;
    public BukkitTask task;
    public BossBar bossBar;
    public boolean finished;
    /**
     * MINE jobs only: whether this job's relic has already been consumed; see
     * {@code ReactionManager.breakOne}. Always false for BUILD jobs, which
     * never hold a physical relic in the first place — its relic was already
     * spent at the anvil that made the Fill-enchanted block; see
     * {@code ReactionManager.canStart}, which excludes BUILD jobs from its
     * reservation counting for exactly this reason.
     */
    public boolean relicConsumed;

    private ReactionJob(UUID playerId, UUID worldId, BlockPosition origin, Material originMaterial,
            BlockPosition direction, Set<BlockPosition> region, List<BlockPosition> adjacency,
            RelicPattern minePattern, EnchantmentPattern buildPattern,
            int totalWaves, int plannedTotalBlocks, Mode mode) {
        this.playerId = playerId;
        this.worldId = worldId;
        this.origin = origin;
        this.originMaterial = originMaterial;
        this.direction = direction;
        this.region = region;
        this.adjacency = adjacency;
        this.minePattern = minePattern;
        this.buildPattern = buildPattern;
        this.totalWaves = totalWaves;
        this.plannedTotalBlocks = plannedTotalBlocks;
        this.mode = mode;
        this.visited.add(origin);
        this.frontier.add(origin);
    }

    public static ReactionJob forMine(UUID playerId, UUID worldId, BlockPosition origin, Material originMaterial,
            BlockPosition direction, Set<BlockPosition> region, List<BlockPosition> adjacency,
            RelicPattern pattern, int totalWaves, int plannedTotalBlocks) {
        return new ReactionJob(playerId, worldId, origin, originMaterial, direction, region, adjacency,
                pattern, null, totalWaves, plannedTotalBlocks, Mode.MINE);
    }

    public static ReactionJob forBuild(UUID playerId, UUID worldId, BlockPosition origin, Material originMaterial,
            BlockPosition direction, Set<BlockPosition> region, List<BlockPosition> adjacency,
            EnchantmentPattern pattern, int totalWaves, int plannedTotalBlocks) {
        return new ReactionJob(playerId, worldId, origin, originMaterial, direction, region, adjacency,
                null, pattern, totalWaves, plannedTotalBlocks, Mode.BUILD);
    }
}
