package com.rubberband75.stonewakerrelics;

import com.rubberband75.stonewakerrelics.command.StonewakerCommand;
import com.rubberband75.stonewakerrelics.config.DirectionSource;
import com.rubberband75.stonewakerrelics.config.PluginSettings;
import com.rubberband75.stonewakerrelics.item.FillBlockFactory;
import com.rubberband75.stonewakerrelics.item.RelicFactory;
import com.rubberband75.stonewakerrelics.item.RelicPattern;
import com.rubberband75.stonewakerrelics.item.RelicRecipeRegistry;
import com.rubberband75.stonewakerrelics.listener.FillPlacementListener;
import com.rubberband75.stonewakerrelics.listener.MiningListener;
import com.rubberband75.stonewakerrelics.listener.PlayerCleanupListener;
import com.rubberband75.stonewakerrelics.listener.RelicAnvilListener;
import com.rubberband75.stonewakerrelics.player.PlayerPreferences;
import com.rubberband75.stonewakerrelics.reaction.BlockEligibilityService;
import com.rubberband75.stonewakerrelics.reaction.ReactionManager;
import java.util.Locale;
import org.bukkit.command.PluginCommand;
import org.bukkit.plugin.java.JavaPlugin;

public final class StonewakerRelicsPlugin extends JavaPlugin {

    private volatile PluginSettings settings;
    private RelicFactory relicFactory;
    private FillBlockFactory fillBlockFactory;
    private BlockEligibilityService eligibility;
    private PlayerPreferences playerPreferences;
    private ReactionManager reactionManager;

    @Override
    public void onEnable() {
        saveDefaultConfig();
        this.settings = PluginSettings.load(this);
        this.relicFactory = new RelicFactory(this);
        this.fillBlockFactory = new FillBlockFactory(this);
        this.eligibility = new BlockEligibilityService(this::settings);
        this.playerPreferences = new PlayerPreferences(this);
        this.reactionManager = new ReactionManager(
                this, this::settings, eligibility, relicFactory, fillBlockFactory, playerPreferences);
        new RelicRecipeRegistry(this, relicFactory).registerAll();

        getServer().getPluginManager().registerEvents(
                new MiningListener(this::settings, relicFactory, eligibility, reactionManager), this);
        getServer().getPluginManager().registerEvents(
                new FillPlacementListener(this::settings, fillBlockFactory, reactionManager), this);
        getServer().getPluginManager().registerEvents(
                new RelicAnvilListener(this::settings, relicFactory, fillBlockFactory, eligibility), this);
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

    /**
     * Persists one pattern-shape field to config.yml and re-derives settings
     * immediately. Doesn't cancel active reactions — each already captured
     * its own fixed region at cast time, so a live shape tweak only affects
     * reactions started after it.
     */
    public void savePatternShapeField(RelicPattern pattern, String field, int value) {
        getConfig().set("patterns." + pattern.name().toLowerCase(Locale.ROOT) + "." + field, value);
        saveConfig();
        this.settings = PluginSettings.load(this);
    }

    /**
     * Persists the debug flag to config.yml and re-derives settings immediately,
     * the same in-place-reassignment mechanism {@link #savePatternShapeField} uses.
     * {@code debug} is otherwise a normal field on the immutable-per-load
     * {@link PluginSettings}, so without this it would silently revert on the
     * next {@code /stonewaker reload} or pattern-shape edit.
     */
    public void saveDebugSetting(boolean enabled) {
        getConfig().set("debug.enabled", enabled);
        saveConfig();
        this.settings = PluginSettings.load(this);
    }

    /** Persists {@code fill.enabled}, same reassignment mechanism as {@link #saveDebugSetting}. */
    public void saveFillEnabled(boolean enabled) {
        getConfig().set("fill.enabled", enabled);
        saveConfig();
        this.settings = PluginSettings.load(this);
    }

    /** Persists {@code preview.reaction-particles}, same reassignment mechanism as {@link #saveDebugSetting}. */
    public void saveReactionParticlesEnabled(boolean enabled) {
        getConfig().set("preview.reaction-particles", enabled);
        saveConfig();
        this.settings = PluginSettings.load(this);
    }

    /**
     * Persists {@code direction.mining} or {@code direction.fill}, same
     * reassignment mechanism as {@link #saveDebugSetting}.
     */
    public void saveDirectionSource(boolean mining, DirectionSource source) {
        getConfig().set("direction." + (mining ? "mining" : "fill"), source.argument());
        saveConfig();
        this.settings = PluginSettings.load(this);
    }

    public PluginSettings settings() {
        return settings;
    }

    public RelicFactory relicFactory() {
        return relicFactory;
    }

    public FillBlockFactory fillBlockFactory() {
        return fillBlockFactory;
    }

    public PlayerPreferences playerPreferences() {
        return playerPreferences;
    }

    public ReactionManager reactionManager() {
        return reactionManager;
    }
}
