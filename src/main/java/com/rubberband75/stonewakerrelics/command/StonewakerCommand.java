package com.rubberband75.stonewakerrelics.command;

import com.rubberband75.stonewakerrelics.StonewakerRelicsPlugin;
import com.rubberband75.stonewakerrelics.config.DirectionSource;
import com.rubberband75.stonewakerrelics.config.PatternShape;
import com.rubberband75.stonewakerrelics.item.EnchantmentPattern;
import com.rubberband75.stonewakerrelics.item.RelicDefinition;
import com.rubberband75.stonewakerrelics.item.RelicPattern;
import com.rubberband75.stonewakerrelics.player.PlayerPreferences;
import com.rubberband75.stonewakerrelics.player.VerticalPreference;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

public final class StonewakerCommand implements CommandExecutor, TabCompleter {

    private static final List<String> SHAPE_FIELDS = List.of("width", "height", "length");

    private final StonewakerRelicsPlugin plugin;

    public StonewakerCommand(StonewakerRelicsPlugin plugin) {
        this.plugin = plugin;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        args = mergeBracketedTokens(args);
        if (args.length == 0 || args[0].equalsIgnoreCase("help")) {
            sendHelp(sender);
            return true;
        }
        switch (args[0].toLowerCase(Locale.ROOT)) {
            case "give" -> handleGive(sender, args);
            case "cancel" -> handleCancel(sender);
            case "reload" -> handleReload(sender);
            case "config" -> handleConfig(sender, args);
            default -> sendHelp(sender);
        }
        return true;
    }

    private void handleConfig(CommandSender sender, String[] args) {
        if (args.length < 2) {
            sendConfigHelp(sender);
            return;
        }
        switch (args[1].toLowerCase(Locale.ROOT)) {
            case "relic" -> handleRelic(sender, args);
            case "enchantment" -> handleEnchantment(sender, args);
            case "vertical" -> handleVertical(sender, args);
            case "debug" -> handleDebug(sender, args);
            case "build" -> handleBuild(sender, args);
            case "particles" -> handleParticles(sender, args);
            case "direction" -> handleDirection(sender, args);
            default -> sendConfigHelp(sender);
        }
    }

    private void sendConfigHelp(CommandSender sender) {
        sender.sendMessage(Component.text(
                "Usage: /stonewaker config <relic|enchantment|vertical|debug|build|particles|direction> ...",
                NamedTextColor.RED));
    }

    /**
     * Dispatches on subcommand, same branching style as {@link #handleConfig}:
     * {@code relic} gives a relic ({@link #handleGiveRelic}), {@code enchanted}
     * gives a Fill-enchanted block of a caller-chosen material
     * ({@link #handleGiveEnchantedBlock}).
     */
    private void handleGive(CommandSender sender, String[] args) {
        if (!sender.hasPermission("stonewaker.command.give")) {
            sender.sendMessage(Component.text("No permission.", NamedTextColor.RED));
            return;
        }
        if (args.length < 2) {
            sendGiveHelp(sender);
            return;
        }
        switch (args[1].toLowerCase(Locale.ROOT)) {
            case "relic" -> handleGiveRelic(sender, args);
            case "enchanted" -> handleGiveEnchantedBlock(sender, args);
            default -> sendGiveHelp(sender);
        }
    }

    private void sendGiveHelp(CommandSender sender) {
        sender.sendMessage(Component.text(
                "Usage: /stonewaker give relic <player|@selector> "
                        + "<tunnel|ascend|descend|excavate>[stonewaker:dimensions={width:W,height:H,length:L}] [amount]",
                NamedTextColor.RED));
        sender.sendMessage(Component.text(
                "   or: /stonewaker give enchanted <player|@selector> "
                        + "<bridging|filling|ascending|descending>[stonewaker:dimensions={width:W,height:H,length:L}] "
                        + "<material> [amount]",
                NamedTextColor.RED));
        sender.sendMessage(Component.text(
                "The [stonewaker:dimensions={...}] suffix is optional and may set any of width/height/length; "
                        + "unset fields keep the pattern's configured value.",
                NamedTextColor.GRAY));
    }

    private void handleGiveRelic(CommandSender sender, String[] args) {
        if (args.length < 4) {
            sendGiveHelp(sender);
            return;
        }
        ItemPropertyArgument parsed;
        try {
            parsed = ItemPropertyArgument.parse(args[3]);
        } catch (IllegalArgumentException ex) {
            sender.sendMessage(Component.text(ex.getMessage(), NamedTextColor.RED));
            return;
        }
        RelicPattern pattern = parseEnum(RelicPattern.class, parsed.id());
        if (pattern == null) {
            sender.sendMessage(Component.text("Unknown relic.", NamedTextColor.RED));
            return;
        }
        int amount = args.length >= 5 ? parseInt(args[4], 1) : 1;
        amount = Math.max(1, Math.min(16, amount));

        List<Player> targets = resolveGiveTargets(sender, args[2]);
        if (targets == null) {
            sender.sendMessage(Component.text("Invalid selector: " + args[2], NamedTextColor.RED));
            return;
        }
        if (targets.isEmpty()) {
            sender.sendMessage(Component.text(
                    "No matching players found for " + args[2] + ".", NamedTextColor.RED));
            return;
        }

        PatternShape shapeOverride = parsed.hasShapeOverride()
                ? parsed.resolve(plugin.settings().relicShapeFor(pattern))
                : null;
        RelicDefinition definition = new RelicDefinition(pattern, shapeOverride);
        for (Player target : targets) {
            giveOrDrop(target, plugin.relicFactory().createRelic(definition, amount));
        }
        sender.sendMessage(Component.text(
                "Gave " + amount + "x " + definition.displayName() + " to " + describeTargets(targets) + ".",
                NamedTextColor.GREEN));
    }

    private void handleGiveEnchantedBlock(CommandSender sender, String[] args) {
        if (args.length < 5) {
            sendGiveHelp(sender);
            return;
        }
        ItemPropertyArgument parsed;
        try {
            parsed = ItemPropertyArgument.parse(args[3]);
        } catch (IllegalArgumentException ex) {
            sender.sendMessage(Component.text(ex.getMessage(), NamedTextColor.RED));
            return;
        }
        EnchantmentPattern pattern = parseEnum(EnchantmentPattern.class, parsed.id());
        if (pattern == null) {
            sender.sendMessage(Component.text("Unknown enchantment.", NamedTextColor.RED));
            return;
        }
        Material material = Material.matchMaterial(args[4]);
        if (material == null || !material.isBlock() || material.isAir()) {
            sender.sendMessage(Component.text("Unknown block: " + args[4], NamedTextColor.RED));
            return;
        }
        int amount = args.length >= 6 ? parseInt(args[5], 1) : 1;
        amount = Math.max(1, Math.min(64, amount));

        List<Player> targets = resolveGiveTargets(sender, args[2]);
        if (targets == null) {
            sender.sendMessage(Component.text("Invalid selector: " + args[2], NamedTextColor.RED));
            return;
        }
        if (targets.isEmpty()) {
            sender.sendMessage(Component.text(
                    "No matching players found for " + args[2] + ".", NamedTextColor.RED));
            return;
        }

        PatternShape shapeOverride = parsed.hasShapeOverride()
                ? parsed.resolve(plugin.settings().enchantmentShapeFor(pattern))
                : null;
        for (Player target : targets) {
            giveOrDrop(target,
                    plugin.enchantedBlockFactory().createEnchantedBlock(material, pattern, shapeOverride, amount));
        }
        sender.sendMessage(Component.text(
                "Gave " + amount + "x " + pattern.displayName() + " " + material.getKey() + " to "
                        + describeTargets(targets) + ".",
                NamedTextColor.GREEN));
    }

    /**
     * Reassembles bracket-spanning raw tokens before positional dispatch: the
     * server hands {@code args} over already whitespace-split, but
     * {@link ItemPropertyArgument}'s {@code [stonewaker:dimensions={...}]}
     * suffix (mirroring vanilla's own {@code item[components]} give syntax)
     * is allowed to contain spaces, e.g. {@code {width: 3, height: 12}}. Any
     * run of tokens from an unmatched {@code [} through the token whose
     * {@code ]} closes it collapses into one, space-joined; tokens with no
     * brackets at all pass through untouched.
     */
    static String[] mergeBracketedTokens(String[] args) {
        List<String> merged = new ArrayList<>();
        StringBuilder pending = null;
        int depth = 0;
        for (String token : args) {
            if (pending == null) {
                depth = bracketDelta(token);
                if (depth > 0) {
                    pending = new StringBuilder(token);
                } else {
                    merged.add(token);
                }
            } else {
                pending.append(' ').append(token);
                depth += bracketDelta(token);
                if (depth <= 0) {
                    merged.add(pending.toString());
                    pending = null;
                }
            }
        }
        if (pending != null) {
            // Unclosed '[' — leave it for ItemPropertyArgument.parse to report clearly.
            merged.add(pending.toString());
        }
        return merged.toArray(new String[0]);
    }

    private static int bracketDelta(String token) {
        int delta = 0;
        for (int i = 0; i < token.length(); i++) {
            if (token.charAt(i) == '[') {
                delta++;
            } else if (token.charAt(i) == ']') {
                delta--;
            }
        }
        return delta;
    }

    private static void giveOrDrop(Player target, ItemStack item) {
        Map<Integer, ItemStack> leftover = target.getInventory().addItem(item);
        for (ItemStack rest : leftover.values()) {
            target.getWorld().dropItemNaturally(target.getLocation(), rest);
        }
    }

    /**
     * Resolves a give target: a literal player name/UUID, or a vanilla
     * target selector ({@code @p}, {@code @a}, {@code @r}, {@code @s}, or
     * anything else the server's selector grammar accepts) narrowed to
     * players, since giving a relic requires a player inventory. Returns
     * {@code null} for a syntactically invalid selector, and an empty list
     * for valid input that currently matches no online player.
     */
    private static List<Player> resolveGiveTargets(CommandSender sender, String token) {
        List<Entity> selected;
        try {
            selected = Bukkit.selectEntities(sender, token);
        } catch (IllegalArgumentException ex) {
            return null;
        }
        List<Player> players = new ArrayList<>(selected.size());
        for (Entity entity : selected) {
            if (entity instanceof Player player) {
                players.add(player);
            }
        }
        return players;
    }

    private static String describeTargets(List<Player> targets) {
        if (targets.size() == 1) {
            return targets.get(0).getName();
        }
        List<String> names = new ArrayList<>(targets.size());
        for (Player target : targets) {
            names.add(target.getName());
        }
        return targets.size() + " players (" + String.join(", ", names) + ")";
    }

    private void handleCancel(CommandSender sender) {
        if (!(sender instanceof Player player)) {
            sender.sendMessage(Component.text("Players only.", NamedTextColor.RED));
            return;
        }
        if (!player.hasPermission("stonewaker.use")) {
            player.sendMessage(Component.text("No permission.", NamedTextColor.RED));
            return;
        }
        int cancelled = plugin.reactionManager()
                .cancelFor(player.getUniqueId(), "cancelled by command");
        player.sendMessage(switch (cancelled) {
            case 0 -> Component.text("No active reaction.", NamedTextColor.GRAY);
            case 1 -> Component.text("Reaction cancelled.", NamedTextColor.YELLOW);
            default -> Component.text(cancelled + " reactions cancelled.", NamedTextColor.YELLOW);
        });
    }

    private void handleVertical(CommandSender sender, String[] args) {
        if (!(sender instanceof Player player)) {
            sender.sendMessage(Component.text("Players only.", NamedTextColor.RED));
            return;
        }
        if (!player.hasPermission("stonewaker.use")) {
            player.sendMessage(Component.text("No permission.", NamedTextColor.RED));
            return;
        }
        PlayerPreferences preferences = plugin.playerPreferences();
        if (args.length < 3) {
            VerticalPreference current = preferences.verticalPreference(player);
            player.sendMessage(Component.text(
                    "Tunnel/Excavate vertical mode: " + current.argument()
                            + ". Usage: /stonewaker config vertical <auto|always-up|always-down>",
                    NamedTextColor.GRAY));
            return;
        }
        VerticalPreference chosen = VerticalPreference.fromArgument(args[2]);
        if (chosen == null) {
            player.sendMessage(Component.text(
                    "Usage: /stonewaker config vertical <auto|always-up|always-down>", NamedTextColor.RED));
            return;
        }
        preferences.setVerticalPreference(player, chosen);
        player.sendMessage(Component.text(
                "Tunnel/Excavate will now open " + describeVerticalPreference(chosen) + ".",
                NamedTextColor.GREEN));
    }

    private static String describeVerticalPreference(VerticalPreference preference) {
        return switch (preference) {
            case AUTO -> "toward you automatically, based on your stance";
            case ALWAYS_UP -> "upward, always";
            case ALWAYS_DOWN -> "downward, always";
        };
    }

    private void handleRelic(CommandSender sender, String[] args) {
        if (!sender.hasPermission("stonewaker.command.config.relic")) {
            sender.sendMessage(Component.text("No permission.", NamedTextColor.RED));
            return;
        }
        if (args.length < 3) {
            sender.sendMessage(Component.text(
                    "Usage: /stonewaker config relic <tunnel|ascend|descend|excavate> "
                            + "[width|height|length] [value]",
                    NamedTextColor.RED));
            return;
        }
        RelicPattern pattern = parseEnum(RelicPattern.class, args[2]);
        if (pattern == null) {
            sender.sendMessage(Component.text("Unknown relic.", NamedTextColor.RED));
            return;
        }
        if (args.length < 5) {
            sender.sendMessage(Component.text(describeShape(pattern.displayName(), plugin.settings().relicShapeFor(pattern)),
                    NamedTextColor.GRAY));
            sender.sendMessage(Component.text(
                    "Usage: /stonewaker config relic <pattern> <width|height|length> <value>",
                    NamedTextColor.GRAY));
            return;
        }
        String field = args[3].toLowerCase(Locale.ROOT);
        if (!SHAPE_FIELDS.contains(field)) {
            sender.sendMessage(Component.text(
                    "Unknown field. Use width, height, or length.", NamedTextColor.RED));
            return;
        }
        Integer requested = parseIntOrNull(args[4]);
        if (requested == null) {
            sender.sendMessage(Component.text("Value must be a whole number.", NamedTextColor.RED));
            return;
        }
        plugin.saveRelicShapeField(pattern, field, requested);
        PatternShape updated = plugin.settings().relicShapeFor(pattern);
        int actual = shapeField(updated, field);
        String adjusted = actual == requested ? "" : " (adjusted from " + requested + ")";
        sender.sendMessage(Component.text(
                pattern.displayName() + " " + field + " set to " + actual + adjusted + ". "
                        + describeShape(pattern.displayName(), updated),
                NamedTextColor.GREEN));
    }

    private void handleEnchantment(CommandSender sender, String[] args) {
        if (!sender.hasPermission("stonewaker.command.config.enchantment")) {
            sender.sendMessage(Component.text("No permission.", NamedTextColor.RED));
            return;
        }
        if (args.length < 3) {
            sender.sendMessage(Component.text(
                    "Usage: /stonewaker config enchantment <bridging|filling|ascending|descending> "
                            + "[width|height|length] [value]",
                    NamedTextColor.RED));
            return;
        }
        EnchantmentPattern pattern = parseEnum(EnchantmentPattern.class, args[2]);
        if (pattern == null) {
            sender.sendMessage(Component.text("Unknown enchantment.", NamedTextColor.RED));
            return;
        }
        if (args.length < 5) {
            sender.sendMessage(Component.text(
                    describeShape(pattern.displayName(), plugin.settings().enchantmentShapeFor(pattern)),
                    NamedTextColor.GRAY));
            sender.sendMessage(Component.text(
                    "Usage: /stonewaker config enchantment <pattern> <width|height|length> <value>",
                    NamedTextColor.GRAY));
            return;
        }
        String field = args[3].toLowerCase(Locale.ROOT);
        if (!SHAPE_FIELDS.contains(field)) {
            sender.sendMessage(Component.text(
                    "Unknown field. Use width, height, or length.", NamedTextColor.RED));
            return;
        }
        Integer requested = parseIntOrNull(args[4]);
        if (requested == null) {
            sender.sendMessage(Component.text("Value must be a whole number.", NamedTextColor.RED));
            return;
        }
        plugin.saveEnchantmentShapeField(pattern, field, requested);
        PatternShape updated = plugin.settings().enchantmentShapeFor(pattern);
        int actual = shapeField(updated, field);
        String adjusted = actual == requested ? "" : " (adjusted from " + requested + ")";
        sender.sendMessage(Component.text(
                pattern.displayName() + " " + field + " set to " + actual + adjusted + ". "
                        + describeShape(pattern.displayName(), updated),
                NamedTextColor.GREEN));
    }

    private static String describeShape(String name, PatternShape shape) {
        return name + ": width=" + shape.width() + " height=" + shape.height()
                + " length=" + shape.length() + " (" + shape.totalBlocks() + " blocks total)";
    }

    private static int shapeField(PatternShape shape, String field) {
        return switch (field) {
            case "width" -> shape.width();
            case "height" -> shape.height();
            default -> shape.length();
        };
    }

    private void handleReload(CommandSender sender) {
        if (!sender.hasPermission("stonewaker.command.reload")) {
            sender.sendMessage(Component.text("No permission.", NamedTextColor.RED));
            return;
        }
        plugin.reloadSettings();
        sender.sendMessage(Component.text(
                "Stonewaker Relics reloaded. Active reactions were cancelled.", NamedTextColor.GREEN));
    }

    private void handleDebug(CommandSender sender, String[] args) {
        if (!sender.hasPermission("stonewaker.command.config.debug")) {
            sender.sendMessage(Component.text("No permission.", NamedTextColor.RED));
            return;
        }
        if (args.length < 3 || !(args[2].equalsIgnoreCase("on") || args[2].equalsIgnoreCase("off"))) {
            sender.sendMessage(Component.text("Usage: /stonewaker config debug <on|off>", NamedTextColor.RED));
            return;
        }
        boolean enabled = args[2].equalsIgnoreCase("on");
        plugin.saveDebugSetting(enabled);
        sender.sendMessage(Component.text("Debug logging " + (enabled ? "enabled" : "disabled") + ".",
                NamedTextColor.GREEN));
    }

    private void handleBuild(CommandSender sender, String[] args) {
        if (!sender.hasPermission("stonewaker.command.config.build")) {
            sender.sendMessage(Component.text("No permission.", NamedTextColor.RED));
            return;
        }
        if (args.length < 3 || !args[2].equalsIgnoreCase("enabled")) {
            sender.sendMessage(Component.text(
                    "Usage: /stonewaker config build enabled <true|false>", NamedTextColor.RED));
            return;
        }
        if (args.length < 4) {
            sender.sendMessage(Component.text(
                    "Building is currently " + (plugin.settings().buildEnabled ? "enabled" : "disabled") + ".",
                    NamedTextColor.GRAY));
            sender.sendMessage(Component.text(
                    "Usage: /stonewaker config build enabled <true|false>", NamedTextColor.GRAY));
            return;
        }
        Boolean value = parseBoolOrNull(args[3]);
        if (value == null) {
            sender.sendMessage(Component.text("Value must be true or false.", NamedTextColor.RED));
            return;
        }
        plugin.saveBuildEnabled(value);
        sender.sendMessage(Component.text(
                "Building " + (value ? "enabled" : "disabled") + ".", NamedTextColor.GREEN));
    }

    private void handleParticles(CommandSender sender, String[] args) {
        if (!sender.hasPermission("stonewaker.command.config.particles")) {
            sender.sendMessage(Component.text("No permission.", NamedTextColor.RED));
            return;
        }
        if (args.length < 3) {
            sender.sendMessage(Component.text(
                    "Reaction particles are currently "
                            + (plugin.settings().reactionParticlesEnabled ? "enabled" : "disabled") + ".",
                    NamedTextColor.GRAY));
            sender.sendMessage(Component.text(
                    "Usage: /stonewaker config particles <true|false>", NamedTextColor.GRAY));
            return;
        }
        Boolean value = parseBoolOrNull(args[2]);
        if (value == null) {
            sender.sendMessage(Component.text("Value must be true or false.", NamedTextColor.RED));
            return;
        }
        plugin.saveReactionParticlesEnabled(value);
        sender.sendMessage(Component.text(
                "Reaction particles " + (value ? "enabled" : "disabled") + ".", NamedTextColor.GREEN));
    }

    private void handleDirection(CommandSender sender, String[] args) {
        if (!sender.hasPermission("stonewaker.command.config.direction")) {
            sender.sendMessage(Component.text("No permission.", NamedTextColor.RED));
            return;
        }
        boolean mining = args.length >= 3 && args[2].equalsIgnoreCase("mining");
        boolean build = args.length >= 3 && args[2].equalsIgnoreCase("build");
        if (!mining && !build) {
            sender.sendMessage(Component.text(
                    "Usage: /stonewaker config direction <mining|build> [block-face|look-direction]",
                    NamedTextColor.RED));
            return;
        }
        if (args.length < 4) {
            DirectionSource current = mining
                    ? plugin.settings().miningDirectionSource
                    : plugin.settings().buildDirectionSource;
            sender.sendMessage(Component.text(
                    (mining ? "Mining" : "Build") + " direction source: " + current.argument(),
                    NamedTextColor.GRAY));
            sender.sendMessage(Component.text(
                    "Usage: /stonewaker config direction <mining|build> <block-face|look-direction>",
                    NamedTextColor.GRAY));
            return;
        }
        DirectionSource chosen = DirectionSource.fromArgument(args[3]);
        if (chosen == null) {
            sender.sendMessage(Component.text(
                    "Value must be block-face or look-direction.", NamedTextColor.RED));
            return;
        }
        plugin.saveDirectionSource(mining, chosen);
        sender.sendMessage(Component.text(
                (mining ? "Mining" : "Build") + " direction source set to " + chosen.argument() + ".",
                NamedTextColor.GREEN));
    }

    private void sendHelp(CommandSender sender) {
        String version = plugin.getPluginMeta().getVersion();
        sender.sendMessage(Component.text("Stonewaker Relics v" + version, NamedTextColor.LIGHT_PURPLE));
        sender.sendMessage(Component.text(
                "/stonewaker give relic <player|@selector> "
                        + "<tunnel|ascend|descend|excavate>[stonewaker:dimensions={width:W,height:H,length:L}] [amount]",
                NamedTextColor.GRAY));
        sender.sendMessage(Component.text(
                "/stonewaker give enchanted <player|@selector> "
                        + "<bridging|filling|ascending|descending>[stonewaker:dimensions={width:W,height:H,length:L}] "
                        + "<material> [amount]",
                NamedTextColor.GRAY));
        sender.sendMessage(Component.text("/stonewaker cancel — cancel your active reaction",
                NamedTextColor.GRAY));
        sender.sendMessage(Component.text("/stonewaker reload", NamedTextColor.GRAY));
        sender.sendMessage(Component.text(
                "/stonewaker config vertical <auto|always-up|always-down> — which way Tunnel/Excavate open",
                NamedTextColor.GRAY));
        sender.sendMessage(Component.text(
                "/stonewaker config relic <pattern> [width|height|length] [value] — view or resize a relic's mining shape",
                NamedTextColor.GRAY));
        sender.sendMessage(Component.text(
                "/stonewaker config enchantment <pattern> [width|height|length] [value] — view or resize a Fill-enchantment's build shape",
                NamedTextColor.GRAY));
        sender.sendMessage(Component.text("/stonewaker config debug <on|off>", NamedTextColor.GRAY));
        sender.sendMessage(Component.text(
                "/stonewaker config build enabled <true|false> — toggle placing Fill-enchanted blocks",
                NamedTextColor.GRAY));
        sender.sendMessage(Component.text(
                "/stonewaker config particles <true|false> — toggle the per-block reaction particle burst",
                NamedTextColor.GRAY));
        sender.sendMessage(Component.text(
                "/stonewaker config direction <mining|build> <block-face|look-direction>",
                NamedTextColor.GRAY));
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
        if (args.length == 1) {
            return filter(List.of("give", "cancel", "reload", "config", "help"), args[0]);
        }
        if (args[0].equalsIgnoreCase("give")) {
            return giveTabComplete(args);
        }
        if (args[0].equalsIgnoreCase("config")) {
            return configTabComplete(args);
        }
        return List.of();
    }

    private List<String> giveTabComplete(String[] args) {
        if (args.length == 2) {
            return filter(List.of("relic", "enchanted"), args[1]);
        }
        if (args[1].equalsIgnoreCase("relic")) {
            return switch (args.length) {
                case 3 -> filter(giveTargetSuggestions(), args[2]);
                case 4 -> filter(List.of("tunnel", "ascend", "descend", "excavate"), args[3]);
                case 5 -> filter(List.of("1", "16"), args[4]);
                default -> List.of();
            };
        }
        if (args[1].equalsIgnoreCase("enchanted")) {
            return switch (args.length) {
                case 3 -> filter(giveTargetSuggestions(), args[2]);
                case 4 -> filter(List.of("bridging", "filling", "ascending", "descending"), args[3]);
                case 5 -> filter(allowedBlockSuggestions(), args[4]);
                case 6 -> filter(List.of("1", "64"), args[5]);
                default -> List.of();
            };
        }
        return List.of();
    }

    private static List<String> configTabComplete(String[] args) {
        if (args.length == 2) {
            return filter(List.of("relic", "enchantment", "vertical", "debug", "build", "particles", "direction"),
                    args[1]);
        }
        if (args[1].equalsIgnoreCase("debug") && args.length == 3) {
            return filter(List.of("on", "off"), args[2]);
        }
        if (args[1].equalsIgnoreCase("particles") && args.length == 3) {
            return filter(List.of("true", "false"), args[2]);
        }
        if (args[1].equalsIgnoreCase("direction")) {
            return switch (args.length) {
                case 3 -> filter(List.of("mining", "build"), args[2]);
                case 4 -> filter(List.of("block-face", "look-direction"), args[3]);
                default -> List.of();
            };
        }
        if (args[1].equalsIgnoreCase("vertical") && args.length == 3) {
            return filter(List.of("auto", "always-up", "always-down"), args[2]);
        }
        if (args[1].equalsIgnoreCase("build")) {
            return switch (args.length) {
                case 3 -> filter(List.of("enabled"), args[2]);
                case 4 -> filter(List.of("true", "false"), args[3]);
                default -> List.of();
            };
        }
        if (args[1].equalsIgnoreCase("relic")) {
            return switch (args.length) {
                case 3 -> filter(List.of("tunnel", "ascend", "descend", "excavate"), args[2]);
                case 4 -> filter(SHAPE_FIELDS, args[3]);
                default -> List.of();
            };
        }
        if (args[1].equalsIgnoreCase("enchantment")) {
            return switch (args.length) {
                case 3 -> filter(List.of("bridging", "filling", "ascending", "descending"), args[2]);
                case 4 -> filter(SHAPE_FIELDS, args[3]);
                default -> List.of();
            };
        }
        return List.of();
    }

    /** {@code @p}/{@code @a}/{@code @r}/{@code @s} plus every online player's name. */
    private static List<String> giveTargetSuggestions() {
        List<String> suggestions = new ArrayList<>(List.of("@p", "@a", "@r", "@s"));
        for (Player player : Bukkit.getOnlinePlayers()) {
            suggestions.add(player.getName());
        }
        return suggestions;
    }

    /** Every material currently allowed onto the anvil-enchanting whitelist, as namespaced keys. */
    private List<String> allowedBlockSuggestions() {
        List<String> out = new ArrayList<>();
        for (Material material : plugin.settings().buildAllowedBlocks) {
            out.add(material.getKey().toString());
        }
        return out;
    }

    private static List<String> filter(List<String> options, String prefix) {
        String lower = prefix.toLowerCase(Locale.ROOT);
        List<String> out = new ArrayList<>();
        for (String option : options) {
            if (option.toLowerCase(Locale.ROOT).startsWith(lower)) {
                out.add(option);
            }
        }
        return out;
    }

    private static <T extends Enum<T>> T parseEnum(Class<T> type, String value) {
        try {
            return Enum.valueOf(type, value.toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException ex) {
            return null;
        }
    }

    private static int parseInt(String value, int fallback) {
        try {
            return Integer.parseInt(value);
        } catch (NumberFormatException ex) {
            return fallback;
        }
    }

    private static Integer parseIntOrNull(String value) {
        try {
            return Integer.parseInt(value);
        } catch (NumberFormatException ex) {
            return null;
        }
    }

    private static Boolean parseBoolOrNull(String value) {
        if (value.equalsIgnoreCase("true")) {
            return Boolean.TRUE;
        }
        if (value.equalsIgnoreCase("false")) {
            return Boolean.FALSE;
        }
        return null;
    }
}
