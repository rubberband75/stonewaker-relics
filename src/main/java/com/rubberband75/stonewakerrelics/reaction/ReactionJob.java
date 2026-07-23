package com.rubberband75.stonewakerrelics.reaction;

import com.rubberband75.stonewakerrelics.item.RelicDefinition;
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

    /** Whether a wave's blocks are removed (mining relics) or placed (filling Fill-enchanted blocks). */
    public enum Mode {
        MINE,
        FILL
    }

    public final UUID playerId;
    public final UUID worldId;
    public final BlockPosition origin;
    public final Material originMaterial;
    public final BlockPosition direction;
    /** The relic's fixed legal footprint; every wave's candidates are drawn from within it. */
    public final Set<BlockPosition> region;
    /** Which neighbor offsets the region floods through; see {@code ReactionPlanner.adjacencyFor}. */
    public final List<BlockPosition> adjacency;
    public final RelicDefinition definition;
    public final int totalWaves;
    public final int plannedTotalBlocks;
    public final Mode mode;

    public final Set<BlockPosition> visited = new HashSet<>();
    public final Set<BlockPosition> currentWaveSuccesses = new LinkedHashSet<>();
    public final Map<BlockPosition, Integer> overlayIds = new HashMap<>();
    public final Set<UUID> viewers = new HashSet<>();
    /**
     * Fill blocks only: ticks elapsed since each position was placed, counting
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
     * {@code ReactionManager.breakOne}. Always false for FILL jobs, which never
     * hold a physical relic in the first place — its relic was already spent
     * at the anvil that made the Fill-enchanted block; see
     * {@code ReactionManager.canStart}, which excludes FILL jobs from its
     * reservation counting for exactly this reason.
     */
    public boolean relicConsumed;

    public ReactionJob(UUID playerId, UUID worldId, BlockPosition origin, Material originMaterial,
            BlockPosition direction, Set<BlockPosition> region, List<BlockPosition> adjacency,
            RelicDefinition definition, int totalWaves, int plannedTotalBlocks, Mode mode) {
        this.playerId = playerId;
        this.worldId = worldId;
        this.origin = origin;
        this.originMaterial = originMaterial;
        this.direction = direction;
        this.region = region;
        this.adjacency = adjacency;
        this.definition = definition;
        this.totalWaves = totalWaves;
        this.plannedTotalBlocks = plannedTotalBlocks;
        this.mode = mode;
        this.visited.add(origin);
        this.frontier.add(origin);
    }
}
