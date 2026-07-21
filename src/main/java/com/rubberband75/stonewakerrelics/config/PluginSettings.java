package com.rubberband75.stonewakerrelics.config;

import com.rubberband75.stonewakerrelics.reaction.ToolCategory;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import org.bukkit.GameMode;
import org.bukkit.Material;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.plugin.java.JavaPlugin;

public final class PluginSettings {

    public final boolean sneakBypassesReaction;
    public final Map<GameMode, Boolean> gameModes;
    public final boolean worldsDefault;
    public final Map<String, Boolean> worldOverrides;

    public final int initialPreviewDelayTicks;
    public final int waveDelayTicks;
    public final int ringDelayTicks;
    public final int maxRingsPerWave;
    public final int maxDepth;
    public final int boreDepthMultiplier;
    public final int maxBlocksPerReaction;
    public final int maxBlocksPerTickPerReaction;
    public final int maxBlocksPerTickGlobal;
    public final double shatterBreakChance;
    public final double shatterChanceDecayPerWave;

    public final boolean previewEnabled;
    public final double viewerRadius;
    public final int maxPreviewBlocksPerViewer;
    public final boolean playSound;

    public final boolean bossbarEnabled;
    public final boolean actionbarMessages;

    public final Set<ToolCategory> enabledToolCategories;

    public final boolean protectContainers;
    public final boolean protectBlockEntities;
    public final Set<Material> unboundedMaterialDenylist;

    public volatile boolean debug;

    private PluginSettings(JavaPlugin plugin) {
        FileConfiguration c = plugin.getConfig();

        this.sneakBypassesReaction = c.getBoolean("activation.sneak-bypasses-reaction", true);
        Map<GameMode, Boolean> modes = new EnumMap<>(GameMode.class);
        for (GameMode mode : GameMode.values()) {
            boolean def = mode == GameMode.SURVIVAL || mode == GameMode.CREATIVE;
            modes.put(mode, c.getBoolean("activation.game-modes." + mode.name(), def));
        }
        this.gameModes = modes;
        this.worldsDefault = c.getBoolean("activation.worlds.default", true);
        Map<String, Boolean> overrides = new HashMap<>();
        ConfigurationSection worldSection = c.getConfigurationSection("activation.worlds.overrides");
        if (worldSection != null) {
            for (String key : worldSection.getKeys(false)) {
                overrides.put(key, worldSection.getBoolean(key, worldsDefault));
            }
        }
        this.worldOverrides = overrides;

        this.initialPreviewDelayTicks = clamp(c.getInt("reaction.initial-preview-delay-ticks", 1), 1, 20);
        this.waveDelayTicks = clamp(c.getInt("reaction.wave-delay-ticks", 3), 1, 40);
        this.ringDelayTicks = clamp(c.getInt("reaction.ring-delay-ticks", 1), 0, 20);
        this.maxRingsPerWave = clamp(c.getInt("reaction.max-rings-per-wave", 8), 1, 16);
        this.maxDepth = clamp(c.getInt("reaction.max-depth", 3), 1, 10);
        this.boreDepthMultiplier = clamp(c.getInt("reaction.bore-depth-multiplier", 4), 1, 16);
        this.maxBlocksPerReaction = clamp(c.getInt("reaction.max-blocks-per-reaction", 384), 1, 4096);
        this.maxBlocksPerTickPerReaction = clamp(c.getInt("reaction.max-blocks-per-tick-per-reaction", 48), 1, 512);
        this.maxBlocksPerTickGlobal = clamp(c.getInt("reaction.max-blocks-per-tick-global", 96), 1, 1024);
        this.shatterBreakChance = clamp(c.getDouble("reaction.shatter-break-chance", 0.9), 0.05, 1.0);
        this.shatterChanceDecayPerWave = clamp(c.getDouble("reaction.shatter-chance-decay-per-wave", 0.75), 0.25, 1.0);

        this.previewEnabled = c.getBoolean("preview.enabled", true);
        this.viewerRadius = clamp(c.getDouble("preview.viewer-radius", 32.0), 4.0, 64.0);
        this.maxPreviewBlocksPerViewer = clamp(c.getInt("preview.max-preview-blocks-per-viewer", 128), 0, 512);
        this.playSound = c.getBoolean("preview.play-sound", true);

        this.bossbarEnabled = c.getBoolean("ui.bossbar-enabled", true);
        this.actionbarMessages = c.getBoolean("ui.actionbar-messages", true);

        Set<ToolCategory> categories = EnumSet.noneOf(ToolCategory.class);
        for (String name : c.getStringList("tools.enabled-categories")) {
            try {
                categories.add(ToolCategory.valueOf(name.trim().toUpperCase(Locale.ROOT)));
            } catch (IllegalArgumentException ex) {
                plugin.getLogger().warning("Unknown tool category in config: " + name);
            }
        }
        if (categories.isEmpty()) {
            categories.addAll(Set.of(ToolCategory.PICKAXE, ToolCategory.SHOVEL, ToolCategory.AXE, ToolCategory.HOE));
        }
        this.enabledToolCategories = categories;

        this.protectContainers = c.getBoolean("safety.protect-containers", true);
        this.protectBlockEntities = c.getBoolean("safety.protect-block-entities", true);
        Set<Material> denylist = EnumSet.noneOf(Material.class);
        for (String name : c.getStringList("safety.unbounded-material-denylist")) {
            Material material = Material.matchMaterial(name.trim());
            if (material != null) {
                denylist.add(material);
            } else {
                plugin.getLogger().warning("Unknown material in denylist: " + name);
            }
        }
        this.unboundedMaterialDenylist = denylist;

        this.debug = c.getBoolean("debug.enabled", false);
    }

    public static PluginSettings load(JavaPlugin plugin) {
        return new PluginSettings(plugin);
    }

    public boolean isGameModeEnabled(GameMode mode) {
        return gameModes.getOrDefault(mode, false);
    }

    public boolean isWorldEnabled(String worldName) {
        return worldOverrides.getOrDefault(worldName, worldsDefault);
    }

    private static int clamp(int value, int min, int max) {
        return Math.max(min, Math.min(max, value));
    }

    private static double clamp(double value, double min, double max) {
        return Math.max(min, Math.min(max, value));
    }
}
