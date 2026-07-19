package com.rubberband75.stonewakerrelics.reaction;

import com.rubberband75.stonewakerrelics.config.PluginSettings;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Supplier;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Sound;
import org.bukkit.World;
import org.bukkit.entity.Player;

public final class ReactionPreview {

    /**
     * One source ID per previewed block: the client shows at most one crack
     * overlay per source ID. Negative range so IDs never collide with real
     * entity IDs, which are positive.
     */
    private static final AtomicInteger SOURCE_IDS = new AtomicInteger(Integer.MIN_VALUE);

    private final Supplier<PluginSettings> settings;

    public ReactionPreview(Supplier<PluginSettings> settings) {
        this.settings = settings;
    }

    public void beginWave(ReactionJob job, World world, List<BlockPosition> wave) {
        PluginSettings s = settings.get();
        if (!s.previewEnabled) {
            return;
        }
        for (BlockPosition pos : wave) {
            job.overlayIds.computeIfAbsent(pos, p -> SOURCE_IDS.getAndIncrement());
        }
        Location center = centerOf(job.origin, world);
        for (Player viewer : world.getNearbyPlayers(center, s.viewerRadius)) {
            job.viewers.add(viewer.getUniqueId());
        }
        if (s.playSound) {
            float pitch = Math.min(2.0f, 0.8f + 0.2f * job.wavesCompleted);
            world.playSound(center, Sound.BLOCK_AMETHYST_BLOCK_CHIME, 0.7f, pitch);
        }
    }

    public void sendProgress(ReactionJob job, World world, List<BlockPosition> wave, float progress) {
        PluginSettings s = settings.get();
        if (!s.previewEnabled) {
            return;
        }
        for (Player viewer : onlineViewers(job, world)) {
            List<BlockPosition> visible = capForViewer(wave, viewer, s.maxPreviewBlocksPerViewer);
            for (BlockPosition pos : visible) {
                Integer sourceId = job.overlayIds.get(pos);
                if (sourceId == null || !world.isChunkLoaded(pos.x() >> 4, pos.z() >> 4)) {
                    continue;
                }
                viewer.sendBlockDamage(new Location(world, pos.x(), pos.y(), pos.z()), progress, sourceId);
            }
        }
    }

    public void clearOne(ReactionJob job, World world, BlockPosition pos) {
        Integer sourceId = job.overlayIds.remove(pos);
        if (sourceId == null) {
            return;
        }
        Location location = new Location(world, pos.x(), pos.y(), pos.z());
        for (Player viewer : onlineViewers(job, world)) {
            viewer.sendBlockDamage(location, 0.0f, sourceId);
        }
    }

    public void clearAll(ReactionJob job, World world) {
        List<Player> viewers = onlineViewers(job, world);
        job.overlayIds.forEach((pos, sourceId) -> {
            Location location = new Location(world, pos.x(), pos.y(), pos.z());
            for (Player viewer : viewers) {
                viewer.sendBlockDamage(location, 0.0f, sourceId);
            }
        });
        job.overlayIds.clear();
    }

    private List<Player> onlineViewers(ReactionJob job, World world) {
        List<Player> players = new ArrayList<>(job.viewers.size());
        for (UUID viewerId : job.viewers) {
            Player viewer = Bukkit.getPlayer(viewerId);
            if (viewer != null && viewer.getWorld().equals(world)) {
                players.add(viewer);
            }
        }
        return players;
    }

    private static List<BlockPosition> capForViewer(List<BlockPosition> wave, Player viewer, int cap) {
        if (cap <= 0 || wave.size() <= cap) {
            return wave;
        }
        Location loc = viewer.getLocation();
        BlockPosition viewerPos = new BlockPosition(loc.getBlockX(), loc.getBlockY(), loc.getBlockZ());
        List<BlockPosition> sorted = new ArrayList<>(wave);
        sorted.sort(Comparator.comparingLong(p -> p.distanceSquared(viewerPos)));
        return sorted.subList(0, cap);
    }

    private static Location centerOf(BlockPosition pos, World world) {
        return new Location(world, pos.x() + 0.5, pos.y() + 0.5, pos.z() + 0.5);
    }
}
