package com.rubberband75.stonewakerrelics.config;

import com.rubberband75.stonewakerrelics.item.EnchantmentPattern;
import com.rubberband75.stonewakerrelics.item.RelicPattern;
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

    /** Which stance activates a reaction: true requires sneaking, false (default) requires not sneaking. */
    public final boolean mustSneak;
    /** Where a mining reaction's travel direction comes from; see {@link DirectionSource}. */
    public final DirectionSource miningDirectionSource;
    /** Where a build reaction's travel direction comes from; see {@link DirectionSource}. */
    public final DirectionSource buildDirectionSource;
    /** Each relic's own mining shape, keyed by {@code relics.*} in config.yml. */
    public final Map<RelicPattern, PatternShape> relicShapes;
    /** Each Fill-enchantment's build shape, keyed by {@code enchantments.*} in config.yml — independent of the relic's own mining shape. */
    public final Map<EnchantmentPattern, PatternShape> enchantmentShapes;
    public final Map<GameMode, Boolean> gameModes;
    public final boolean worldsDefault;
    public final Map<String, Boolean> worldOverrides;

    public final int initialPreviewDelayTicks;
    public final int waveDelayTicks;
    public final int ringDelayTicks;
    public final int maxRingsPerWave;
    public final int maxBlocksPerReaction;
    public final int maxBlocksPerTickPerReaction;
    public final int maxBlocksPerTickGlobal;
    public final int maxConcurrentReactions;

    public final boolean previewEnabled;
    public final double viewerRadius;
    public final int maxPreviewBlocksPerViewer;
    public final boolean playSound;
    public final boolean reactionParticlesEnabled;

    public final boolean bossbarEnabled;

    public final Set<ToolCategory> enabledToolCategories;
    public final boolean needCorrectTool;

    public final boolean protectContainers;
    public final boolean protectBlockEntities;
    public final boolean protectLiquidNeighbors;
    public final Set<Material> unboundedMaterialDenylist;
    public final boolean buildEnabled;
    public final Set<Material> buildAllowedBlocks;

    public final boolean debug;

    private PluginSettings(JavaPlugin plugin) {
        FileConfiguration c = plugin.getConfig();

        Map<RelicPattern, PatternShape> relics = new EnumMap<>(RelicPattern.class);
        relics.put(RelicPattern.TUNNEL, loadShape(c, "relics.tunnel", 1, 2, 4));
        relics.put(RelicPattern.ASCEND, loadShape(c, "relics.ascend", 1, 3, 4));
        relics.put(RelicPattern.DESCEND, loadShape(c, "relics.descend", 1, 3, 4));
        relics.put(RelicPattern.EXCAVATE, loadShape(c, "relics.excavate", 3, 2, 3));
        this.relicShapes = relics;

        Map<EnchantmentPattern, PatternShape> enchantments = new EnumMap<>(EnchantmentPattern.class);
        enchantments.put(EnchantmentPattern.BRIDGING, loadShape(c, "enchantments.bridging", 1, 1, 4));
        enchantments.put(EnchantmentPattern.FILLING, loadShape(c, "enchantments.filling", 3, 1, 3));
        enchantments.put(EnchantmentPattern.ASCENDING, loadShape(c, "enchantments.ascending", 1, 4, 2));
        enchantments.put(EnchantmentPattern.DESCENDING, loadShape(c, "enchantments.descending", 1, 2, 4));
        this.enchantmentShapes = enchantments;

        this.mustSneak = c.getBoolean("activation.must-sneak", false);
        this.miningDirectionSource = loadDirectionSource(plugin, c, "direction.mining", DirectionSource.BLOCK_FACE);
        this.buildDirectionSource = loadDirectionSource(plugin, c, "direction.build", DirectionSource.LOOK_DIRECTION);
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
        this.waveDelayTicks = clamp(c.getInt("reaction.wave-delay-ticks", 5), 1, 40);
        this.ringDelayTicks = clamp(c.getInt("reaction.ring-delay-ticks", 2), 0, 20);
        this.maxRingsPerWave = clamp(c.getInt("reaction.max-rings-per-wave", 8), 1, 16);
        this.maxBlocksPerReaction = clamp(c.getInt("reaction.max-blocks-per-reaction", 64), 1, 4096);
        this.maxBlocksPerTickPerReaction = clamp(c.getInt("reaction.max-blocks-per-tick-per-reaction", 48), 1, 512);
        this.maxBlocksPerTickGlobal = clamp(c.getInt("reaction.max-blocks-per-tick-global", 96), 1, 1024);
        this.maxConcurrentReactions = clamp(c.getInt("reaction.max-concurrent-reactions", 4), 1, 16);

        this.previewEnabled = c.getBoolean("preview.enabled", true);
        this.viewerRadius = clamp(c.getDouble("preview.viewer-radius", 32.0), 4.0, 64.0);
        this.maxPreviewBlocksPerViewer = clamp(c.getInt("preview.max-preview-blocks-per-viewer", 128), 0, 512);
        this.playSound = c.getBoolean("preview.play-sound", true);
        this.reactionParticlesEnabled = c.getBoolean("preview.reaction-particles", true);

        this.bossbarEnabled = c.getBoolean("ui.bossbar-enabled", true);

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
        this.needCorrectTool = c.getBoolean("tools.need-correct-tool", true);

        this.protectContainers = c.getBoolean("safety.protect-containers", true);
        this.protectBlockEntities = c.getBoolean("safety.protect-block-entities", true);
        this.protectLiquidNeighbors = c.getBoolean("safety.protect-liquid-neighbors", true);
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
        this.buildEnabled = c.getBoolean("build.enabled", true);
        Set<Material> buildMaterials = EnumSet.noneOf(Material.class);
        for (String name : c.getStringList("build.allowed-blocks")) {
            Material material = Material.matchMaterial(name.trim());
            if (material != null) {
                buildMaterials.add(material);
            } else {
                plugin.getLogger().warning("Unknown material in build allowed-blocks: " + name);
            }
        }
        this.buildAllowedBlocks = buildMaterials;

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

    public PatternShape relicShapeFor(RelicPattern pattern) {
        return relicShapes.get(pattern);
    }

    public PatternShape enchantmentShapeFor(EnchantmentPattern pattern) {
        return enchantmentShapes.get(pattern);
    }

    private static PatternShape loadShape(FileConfiguration c, String base,
            int defWidth, int defHeight, int defLength) {
        String prefix = base + ".";
        return new PatternShape(
                c.getInt(prefix + "width", defWidth),
                c.getInt(prefix + "height", defHeight),
                c.getInt(prefix + "length", defLength));
    }

    private static DirectionSource loadDirectionSource(JavaPlugin plugin, FileConfiguration c, String path,
            DirectionSource def) {
        String raw = c.getString(path, def.argument());
        DirectionSource parsed = DirectionSource.fromArgument(raw);
        if (parsed == null) {
            plugin.getLogger().warning("Unknown direction source '" + raw + "' at " + path
                    + "; using " + def.argument());
            return def;
        }
        return parsed;
    }

    private static int clamp(int value, int min, int max) {
        return Math.max(min, Math.min(max, value));
    }

    private static double clamp(double value, double min, double max) {
        return Math.max(min, Math.min(max, value));
    }
}
