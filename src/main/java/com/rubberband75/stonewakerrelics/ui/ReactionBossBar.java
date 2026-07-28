package com.rubberband75.stonewakerrelics.ui;

import com.rubberband75.stonewakerrelics.config.PluginSettings;
import com.rubberband75.stonewakerrelics.reaction.ReactionJob;
import java.util.function.Supplier;
import net.kyori.adventure.bossbar.BossBar;
import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;

public final class ReactionBossBar {

    private final Supplier<PluginSettings> settings;

    public ReactionBossBar(Supplier<PluginSettings> settings) {
        this.settings = settings;
    }

    public void show(ReactionJob job, Player player) {
        if (!settings.get().bossbarEnabled) {
            return;
        }
        // A BUILD job's relic was already spent at the anvil, so its own
        // enchantment name (e.g. "Bridging") stands alone — no "<Pattern>
        // Relic" wording, which would misleadingly suggest one is still
        // being consumed here.
        String label = job.mode == ReactionJob.Mode.BUILD
                ? job.buildPattern.displayName()
                : job.minePattern.displayName() + " Relic";
        BossBar bar = BossBar.bossBar(Component.text(label), 0.0f,
                colorFor(job), BossBar.Overlay.PROGRESS);
        job.bossBar = bar;
        player.showBossBar(bar);
    }

    public void update(ReactionJob job) {
        if (job.bossBar == null || job.plannedTotalBlocks <= 0) {
            return;
        }
        float progress = Math.min(1.0f, job.blocksBroken / (float) job.plannedTotalBlocks);
        job.bossBar.progress(progress);
    }

    public void hide(ReactionJob job) {
        if (job.bossBar == null) {
            return;
        }
        Player player = Bukkit.getPlayer(job.playerId);
        if (player != null) {
            player.hideBossBar(job.bossBar);
        }
        job.bossBar = null;
    }

    /**
     * Keep in sync by hand with {@code RelicPattern#accentColor()} and
     * {@code EnchantmentPattern#accentColor()} — same four colors, same
     * pattern, in both Adventure color types.
     */
    private static BossBar.Color colorFor(ReactionJob job) {
        return job.mode == ReactionJob.Mode.BUILD
                ? switch (job.buildPattern) {
                    case BRIDGING -> BossBar.Color.RED;
                    case ASCENDING -> BossBar.Color.GREEN;
                    case DESCENDING -> BossBar.Color.PURPLE;
                    case FILLING -> BossBar.Color.BLUE;
                }
                : switch (job.minePattern) {
                    case TUNNEL -> BossBar.Color.RED;
                    case ASCEND -> BossBar.Color.GREEN;
                    case DESCEND -> BossBar.Color.PURPLE;
                    case EXCAVATE -> BossBar.Color.BLUE;
                };
    }
}
