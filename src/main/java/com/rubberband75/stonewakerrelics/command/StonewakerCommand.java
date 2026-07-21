package com.rubberband75.stonewakerrelics.command;

import com.rubberband75.stonewakerrelics.StonewakerRelicsPlugin;
import com.rubberband75.stonewakerrelics.item.RelicAttunement;
import com.rubberband75.stonewakerrelics.item.RelicDefinition;
import com.rubberband75.stonewakerrelics.item.RelicPattern;
import java.util.ArrayList;
import java.util.HashMap;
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
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

public final class StonewakerCommand implements CommandExecutor, TabCompleter {

    private static final int MAX_GIVE_DEPTH = 99;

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
            default -> sendHelp(sender);
        }
        return true;
    }

    private void handleGive(CommandSender sender, String[] args) {
        if (!sender.hasPermission("stonewaker.command.give")) {
            sender.sendMessage(Component.text("No permission.", NamedTextColor.RED));
            return;
        }
        if (args.length < 5) {
            sender.sendMessage(Component.text(
                    "Usage: /stonewaker give <player> <bore|tunnel|stairs|stairs_up|level|fault|shatter> "
                            + "<attuned|unbounded> <depth> [amount]",
                    NamedTextColor.RED));
            return;
        }
        Player target = Bukkit.getPlayerExact(args[1]);
        if (target == null) {
            sender.sendMessage(Component.text("Player not found: " + args[1], NamedTextColor.RED));
            return;
        }
        RelicPattern pattern = parseEnum(RelicPattern.class, args[2]);
        RelicAttunement attunement = parseEnum(RelicAttunement.class, args[3]);
        if (pattern == null || attunement == null) {
            sender.sendMessage(Component.text("Unknown pattern or attunement.", NamedTextColor.RED));
            return;
        }
        int depth = parseInt(args[4], -1);
        if (depth < 1 || depth > MAX_GIVE_DEPTH) {
            sender.sendMessage(Component.text("Depth must be 1-" + MAX_GIVE_DEPTH + ".", NamedTextColor.RED));
            return;
        }
        int amount = args.length >= 6 ? parseInt(args[5], 1) : 1;
        amount = Math.max(1, Math.min(16, amount));

        RelicDefinition definition = new RelicDefinition(pattern, attunement, depth);
        ItemStack item = plugin.relicFactory().createRelic(definition, amount);
        Map<Integer, ItemStack> leftover = target.getInventory().addItem(item);
        for (ItemStack rest : leftover.values()) {
            target.getWorld().dropItemNaturally(target.getLocation(), rest);
        }
        sender.sendMessage(Component.text(
                "Gave " + amount + "x " + definition.displayName() + " to " + target.getName() + ".",
                NamedTextColor.GREEN));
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
        boolean cancelled = plugin.reactionManager()
                .cancelFor(player.getUniqueId(), "cancelled by command");
        player.sendMessage(cancelled
                ? Component.text("Reaction cancelled.", NamedTextColor.YELLOW)
                : Component.text("No active reaction.", NamedTextColor.GRAY));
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
                "/stonewaker give <player> <bore|tunnel|stairs|stairs_up|level|fault|shatter> "
                        + "<attuned|unbounded> <depth> [amount]",
                NamedTextColor.GRAY));
        sender.sendMessage(Component.text("/stonewaker cancel — cancel your active reaction",
                NamedTextColor.GRAY));
        sender.sendMessage(Component.text("/stonewaker reload | debug <on|off>", NamedTextColor.GRAY));
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
        if (args.length == 1) {
            return filter(List.of("give", "cancel", "reload", "debug", "help"), args[0]);
        }
        if (args[0].equalsIgnoreCase("give")) {
            return switch (args.length) {
                case 2 -> null; // player names
                case 3 -> filter(
                        List.of("bore", "tunnel", "stairs", "stairs_up", "level", "fault", "shatter"), args[2]);
                case 4 -> filter(List.of("attuned", "unbounded"), args[3]);
                case 5 -> filter(List.of("1", "2", "3"), args[4]);
                case 6 -> filter(List.of("1", "16"), args[5]);
                default -> List.of();
            };
        }
        if (args[0].equalsIgnoreCase("debug") && args.length == 2) {
            return filter(List.of("on", "off"), args[1]);
        }
        return List.of();
    }

    private static List<String> filter(List<String> options, String prefix) {
        String lower = prefix.toLowerCase(Locale.ROOT);
        List<String> out = new ArrayList<>();
        for (String option : options) {
            if (option.startsWith(lower)) {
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
