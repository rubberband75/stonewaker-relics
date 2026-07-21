package com.rubberband75.stonewakerrelics.command;

import com.rubberband75.stonewakerrelics.StonewakerRelicsPlugin;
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
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

public final class StonewakerCommand implements CommandExecutor, TabCompleter {

    private final StonewakerRelicsPlugin plugin;

    public StonewakerCommand(StonewakerRelicsPlugin plugin) {
        this.plugin = plugin;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (args.length == 0 || args[0].equalsIgnoreCase("help")) {
            sendHelp(sender);
            return true;
        }
        switch (args[0].toLowerCase(Locale.ROOT)) {
            case "give" -> handleGive(sender, args);
            case "cancel" -> handleCancel(sender);
            case "reload" -> handleReload(sender);
            case "debug" -> handleDebug(sender, args);
            case "vertical" -> handleVertical(sender, args);
            default -> sendHelp(sender);
        }
        return true;
    }

    private void handleGive(CommandSender sender, String[] args) {
        if (!sender.hasPermission("stonewaker.command.give")) {
            sender.sendMessage(Component.text("No permission.", NamedTextColor.RED));
            return;
        }
        if (args.length < 3) {
            sender.sendMessage(Component.text(
                    "Usage: /stonewaker give <player|@selector> <tunnel|ascend|descend|excavate> [amount]",
                    NamedTextColor.RED));
            return;
        }
        RelicPattern pattern = parseEnum(RelicPattern.class, args[2]);
        if (pattern == null) {
            sender.sendMessage(Component.text("Unknown pattern.", NamedTextColor.RED));
            return;
        }
        int amount = args.length >= 4 ? parseInt(args[3], 1) : 1;
        amount = Math.max(1, Math.min(16, amount));

        List<Player> targets = resolveGiveTargets(sender, args[1]);
        if (targets == null) {
            sender.sendMessage(Component.text("Invalid selector: " + args[1], NamedTextColor.RED));
            return;
        }
        if (targets.isEmpty()) {
            sender.sendMessage(Component.text(
                    "No matching players found for " + args[1] + ".", NamedTextColor.RED));
            return;
        }

        RelicDefinition definition = new RelicDefinition(pattern);
        for (Player target : targets) {
            ItemStack item = plugin.relicFactory().createRelic(definition, amount);
            Map<Integer, ItemStack> leftover = target.getInventory().addItem(item);
            for (ItemStack rest : leftover.values()) {
                target.getWorld().dropItemNaturally(target.getLocation(), rest);
            }
        }
        sender.sendMessage(Component.text(
                "Gave " + amount + "x " + definition.displayName() + " to " + describeTargets(targets) + ".",
                NamedTextColor.GREEN));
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
        if (args.length < 2) {
            VerticalPreference current = preferences.verticalPreference(player);
            player.sendMessage(Component.text(
                    "Tunnel/Excavate vertical mode: " + current.argument()
                            + ". Usage: /stonewaker vertical <auto|always-up|always-down>",
                    NamedTextColor.GRAY));
            return;
        }
        VerticalPreference chosen = VerticalPreference.fromArgument(args[1]);
        if (chosen == null) {
            player.sendMessage(Component.text(
                    "Usage: /stonewaker vertical <auto|always-up|always-down>", NamedTextColor.RED));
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
        if (!sender.hasPermission("stonewaker.command.debug")) {
            sender.sendMessage(Component.text("No permission.", NamedTextColor.RED));
            return;
        }
        if (args.length < 2 || !(args[1].equalsIgnoreCase("on") || args[1].equalsIgnoreCase("off"))) {
            sender.sendMessage(Component.text("Usage: /stonewaker debug <on|off>", NamedTextColor.RED));
            return;
        }
        boolean enabled = args[1].equalsIgnoreCase("on");
        plugin.settings().debug = enabled;
        sender.sendMessage(Component.text("Debug logging " + (enabled ? "enabled" : "disabled") + ".",
                NamedTextColor.GREEN));
    }

    private void sendHelp(CommandSender sender) {
        String version = plugin.getPluginMeta().getVersion();
        sender.sendMessage(Component.text("Stonewaker Relics v" + version, NamedTextColor.LIGHT_PURPLE));
        sender.sendMessage(Component.text(
                "/stonewaker give <player|@selector> <tunnel|ascend|descend|excavate> [amount]",
                NamedTextColor.GRAY));
        sender.sendMessage(Component.text("/stonewaker cancel — cancel your active reaction",
                NamedTextColor.GRAY));
        sender.sendMessage(Component.text(
                "/stonewaker vertical <auto|always-up|always-down> — which way Tunnel/Excavate open",
                NamedTextColor.GRAY));
        sender.sendMessage(Component.text("/stonewaker reload | debug <on|off>", NamedTextColor.GRAY));
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
        if (args.length == 1) {
            return filter(List.of("give", "cancel", "reload", "debug", "vertical", "help"), args[0]);
        }
        if (args[0].equalsIgnoreCase("give")) {
            return switch (args.length) {
                case 2 -> filter(giveTargetSuggestions(), args[1]);
                case 3 -> filter(List.of("tunnel", "ascend", "descend", "excavate"), args[2]);
                case 4 -> filter(List.of("1", "16"), args[3]);
                default -> List.of();
            };
        }
        if (args[0].equalsIgnoreCase("debug") && args.length == 2) {
            return filter(List.of("on", "off"), args[1]);
        }
        if (args[0].equalsIgnoreCase("vertical") && args.length == 2) {
            return filter(List.of("auto", "always-up", "always-down"), args[1]);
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
}
