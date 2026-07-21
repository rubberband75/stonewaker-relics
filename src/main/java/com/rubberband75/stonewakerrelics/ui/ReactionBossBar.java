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
        BossBar bar = BossBar.bossBar(Component.text(job.definition.displayName()), 0.0f,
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

    /** Keep in sync by hand with {@code RelicPattern#accentColor()} — same four colors. */
    private static BossBar.Color colorFor(ReactionJob job) {
        return switch (job.definition.pattern()) {
            case TUNNEL -> BossBar.Color.GREEN;
            case ASCEND -> BossBar.Color.WHITE;
            case DESCEND -> BossBar.Color.BLUE;
            case EXCAVATE -> BossBar.Color.RED;
        };
    }
}
