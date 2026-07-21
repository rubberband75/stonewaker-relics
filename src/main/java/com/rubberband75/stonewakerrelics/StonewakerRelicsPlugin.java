package com.rubberband75.stonewakerrelics;

import com.rubberband75.stonewakerrelics.command.StonewakerCommand;
import com.rubberband75.stonewakerrelics.config.PluginSettings;
import com.rubberband75.stonewakerrelics.item.RelicFactory;
import com.rubberband75.stonewakerrelics.item.RelicRecipeRegistry;
import com.rubberband75.stonewakerrelics.listener.MiningListener;
import com.rubberband75.stonewakerrelics.listener.PlayerCleanupListener;
import com.rubberband75.stonewakerrelics.player.PlayerPreferences;
import com.rubberband75.stonewakerrelics.reaction.BlockEligibilityService;
import com.rubberband75.stonewakerrelics.reaction.ReactionManager;
import org.bukkit.command.PluginCommand;
import org.bukkit.plugin.java.JavaPlugin;

public final class StonewakerRelicsPlugin extends JavaPlugin {

    private volatile PluginSettings settings;
    private RelicFactory relicFactory;
    private BlockEligibilityService eligibility;
    private PlayerPreferences playerPreferences;
    private ReactionManager reactionManager;

    @Override
    public void onEnable() {
        saveDefaultConfig();
        this.settings = PluginSettings.load(this);
        this.relicFactory = new RelicFactory(this);
        this.eligibility = new BlockEligibilityService(this::settings);
        this.playerPreferences = new PlayerPreferences(this);
        this.reactionManager = new ReactionManager(this, this::settings, eligibility, relicFactory, playerPreferences);
        new RelicRecipeRegistry(this, relicFactory).registerAll();

        getServer().getPluginManager().registerEvents(
                new MiningListener(this::settings, relicFactory, eligibility, reactionManager), this);
        getServer().getPluginManager().registerEvents(
                new PlayerCleanupListener(reactionManager), this);

        StonewakerCommand executor = new StonewakerCommand(this);
        PluginCommand command = getCommand("stonewaker");
        if (command != null) {
            command.setExecutor(executor);
            command.setTabCompleter(executor);
        }
        getLogger().info("Stonewaker Relics enabled.");
    }

    @Override
    public void onDisable() {
        if (reactionManager != null) {
            reactionManager.cancelAll("plugin disabled");
        }
    }

    public void reloadSettings() {
        reloadConfig();
        this.settings = PluginSettings.load(this);
        reactionManager.cancelAll("configuration reloaded");
    }

    public PluginSettings settings() {
        return settings;
    }

    public RelicFactory relicFactory() {
        return relicFactory;
    }

    public PlayerPreferences playerPreferences() {
        return playerPreferences;
    }

    public ReactionManager reactionManager() {
        return reactionManager;
    }
}
