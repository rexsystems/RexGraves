package me.rexsystems.rexGraves.command;

import me.rexsystems.rexGraves.RexGraves;
import me.rexsystems.rexGraves.api.GraveRemoveEvent;
import me.rexsystems.rexGraves.convert.AxGravesConverter;
import me.rexsystems.rexGraves.grave.Grave;
import me.rexsystems.rexGraves.gui.GravesMenu;
import me.rexsystems.rexGraves.util.MessageService;
import me.rexsystems.rexGraves.util.SchedulerUtils;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.OfflinePlayer;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;
import java.io.File;

public class GravesCommand implements CommandExecutor, TabCompleter {

    private final RexGraves plugin;

    public GravesCommand(RexGraves plugin) {
        this.plugin = plugin;
    }

    @Override
    public boolean onCommand(@NotNull CommandSender sender, @NotNull Command command, @NotNull String label, @NotNull String[] args) {
        if (args.length == 0) {
            return sender instanceof Player && sender.hasPermission("rexgraves.list") ? menu(sender) : help(sender);
        }

        String sub = args[0].toLowerCase(Locale.ROOT);
        return switch (sub) {
            case "help" -> help(sender);
            case "reload" -> reload(sender);
            case "list" -> list(sender, args);
            case "menu" -> menu(sender);
            case "locate" -> locate(sender);
            case "track" -> track(sender, args);
            case "tp", "teleport" -> teleport(sender, args);
            case "compass" -> compass(sender, args);
            case "admin" -> admin(sender, args);
            default -> help(sender);
        };
    }

    private boolean help(CommandSender sender) {
        if (!sender.hasPermission("rexgraves.use") && !sender.hasPermission("rexgraves.admin")) {
            deny(sender);
            return true;
        }
        MessageService.send(sender, plugin.getConfigManager().prefixed("help-header"));
        sendHelpLine(sender, "help", "Show this help");
        sendHelpLine(sender, "menu", "Open the menu with your graves");
        sendHelpLine(sender, "list", "List your graves");
        sendHelpLine(sender, "track [index|off]", "Follow an arrow to a grave");
        sendHelpLine(sender, "locate", "Locate your nearest grave");
        sendHelpLine(sender, "tp [index]", "Teleport to a grave");
        sendHelpLine(sender, "compass [index]", "Point compass to a grave");
        if (sender.hasPermission("rexgraves.reload")) {
            sendHelpLine(sender, "reload", "Reload configuration");
        }
        if (sender.hasPermission("rexgraves.admin")) {
            sendHelpLine(sender, "admin list [player] [page]", "List all graves or a player's");
            sendHelpLine(sender, "admin open <id>", "Look into any grave");
            sendHelpLine(sender, "admin return <id>", "Give a grave back to its owner");
            sendHelpLine(sender, "admin remove <id>", "Remove a grave");
            sendHelpLine(sender, "admin tp <id>", "Teleport to any grave");
            sendHelpLine(sender, "admin convert axgraves [path]", "Import AxGraves data.json");
        }
        return true;
    }

    private void sendHelpLine(CommandSender sender, String cmd, String description) {
        Map<String, String> map = new HashMap<>();
        map.put("command", cmd);
        map.put("description", description);
        MessageService.send(sender, plugin.getConfigManager().prefixed("help-line"), map);
    }

    private boolean reload(CommandSender sender) {
        if (!sender.hasPermission("rexgraves.reload")) {
            deny(sender);
            return true;
        }
        plugin.reloadPlugin();
        MessageService.send(sender, plugin.getConfigManager().prefixed("reload"));
        return true;
    }

    private boolean menu(CommandSender sender) {
        if (!(sender instanceof Player player)) {
            sender.sendMessage("Players only.");
            return true;
        }
        if (!player.hasPermission("rexgraves.list")) {
            deny(sender);
            return true;
        }
        if (plugin.getGraveManager().getByOwner(player.getUniqueId()).isEmpty()) {
            MessageService.send(player, plugin.getConfigManager().prefixed("none"));
            return true;
        }
        new GravesMenu(plugin, player).open(player);
        return true;
    }

    private boolean track(CommandSender sender, String[] args) {
        if (!(sender instanceof Player player)) {
            sender.sendMessage("Players only.");
            return true;
        }
        if (!player.hasPermission("rexgraves.locate")) {
            deny(sender);
            return true;
        }
        if (args.length >= 2 && (args[1].equalsIgnoreCase("off") || args[1].equalsIgnoreCase("stop"))) {
            plugin.getTracker().stop(player.getUniqueId());
            MessageService.send(player, plugin.getConfigManager().prefixed("track-stopped"));
            return true;
        }
        int index = ownGraveIndex(player, args);
        if (index > 0) {
            plugin.getTracker().start(player, plugin.getGraveManager().getByOwner(player.getUniqueId()).get(index - 1), index);
        }
        return true;
    }

    /**
     * Grave number from args[1], or the nearest grave without one.
     * @return 0 if there is no such grave; the player has been told
     */
    private int ownGraveIndex(Player player, String[] args) {
        List<Grave> graves = plugin.getGraveManager().getByOwner(player.getUniqueId());
        if (graves.isEmpty()) {
            MessageService.send(player, plugin.getConfigManager().prefixed("none"));
            return 0;
        }
        int index;
        if (args.length < 2) {
            index = plugin.getGraveManager().nearest(player).map(graves::indexOf).orElse(0) + 1;
        } else {
            index = isPositiveInt(args[1]) ? Integer.parseInt(args[1]) : 0;
        }
        if (index < 1 || index > graves.size()) {
            MessageService.send(player, plugin.getConfigManager().prefixed("not-found"));
            return 0;
        }
        return index;
    }

    private boolean list(CommandSender sender, String[] args) {
        if (!(sender instanceof Player player)) {
            sender.sendMessage("Players only.");
            return true;
        }
        if (!player.hasPermission("rexgraves.list")) {
            deny(sender);
            return true;
        }

        List<Grave> graves = plugin.getGraveManager().getByOwner(player.getUniqueId());
        if (graves.isEmpty()) {
            MessageService.send(player, plugin.getConfigManager().prefixed("none"));
            return true;
        }

        Map<String, String> header = new HashMap<>();
        header.put("count", String.valueOf(graves.size()));
        MessageService.send(player, plugin.getConfigManager().prefixed("list-header"), header);

        int index = 1;
        for (Grave grave : graves) {
            MessageService.send(player, plugin.getConfigManager().prefixed("list-entry"),
                    plugin.getGraveManager().placeholders(grave, index++));
        }
        return true;
    }

    private boolean locate(CommandSender sender) {
        if (!(sender instanceof Player player)) {
            sender.sendMessage("Players only.");
            return true;
        }
        if (!player.hasPermission("rexgraves.locate")) {
            deny(sender);
            return true;
        }

        Optional<Grave> nearest = plugin.getGraveManager().nearest(player);
        if (nearest.isEmpty()) {
            MessageService.send(player, plugin.getConfigManager().prefixed("none"));
            return true;
        }

        Grave grave = nearest.get();
        int index = plugin.getGraveManager().getByOwner(player.getUniqueId()).indexOf(grave) + 1;
        Map<String, String> placeholders = plugin.getGraveManager().placeholders(grave, index);
        placeholders.put("distance", plugin.getGraveManager().distance(player, grave));
        MessageService.send(player, plugin.getConfigManager().prefixed("locate"), placeholders);
        return true;
    }

    private boolean teleport(CommandSender sender, String[] args) {
        if (!(sender instanceof Player player)) {
            sender.sendMessage("Players only.");
            return true;
        }
        if (!player.hasPermission("rexgraves.teleport")) {
            deny(sender);
            return true;
        }

        int index = ownGraveIndex(player, args);
        if (index > 0) {
            plugin.getTeleports().request(player, plugin.getGraveManager().getByOwner(player.getUniqueId()).get(index - 1), index);
        }
        return true;
    }

    private boolean compass(CommandSender sender, String[] args) {
        if (!(sender instanceof Player player)) {
            sender.sendMessage("Players only.");
            return true;
        }
        if (!player.hasPermission("rexgraves.compass")) {
            deny(sender);
            return true;
        }

        int index = ownGraveIndex(player, args);
        if (index == 0) {
            return true;
        }
        Grave grave = plugin.getGraveManager().getByOwner(player.getUniqueId()).get(index - 1);
        Location location = grave.getLocation();
        if (location == null) {
            MessageService.send(player, plugin.getConfigManager().prefixed("not-found"));
            return true;
        }

        player.setCompassTarget(location);
        MessageService.send(player, plugin.getConfigManager().prefixed("compass"),
                plugin.getGraveManager().placeholders(grave, index));
        return true;
    }

    private boolean admin(CommandSender sender, String[] args) {
        if (!sender.hasPermission("rexgraves.admin")) {
            deny(sender);
            return true;
        }
        if (args.length < 2) {
            sendHelpLine(sender, "admin list [player] [page]", "List all graves or a player's");
            sendHelpLine(sender, "admin open <id>", "Look into any grave");
            sendHelpLine(sender, "admin return <id>", "Give a grave back to its owner");
            sendHelpLine(sender, "admin remove <id>", "Remove a grave");
            sendHelpLine(sender, "admin tp <id>", "Teleport to any grave");
            sendHelpLine(sender, "admin convert axgraves [path]", "Import AxGraves data.json");
            return true;
        }

        String action = args[1].toLowerCase(Locale.ROOT);
        return switch (action) {
            case "list" -> adminList(sender, args);
            case "remove" -> adminRemove(sender, args);
            case "tp", "teleport" -> adminTp(sender, args);
            case "open" -> adminOpen(sender, args);
            case "return" -> adminReturn(sender, args);
            case "convert", "import" -> adminConvert(sender, args);
            default -> {
                help(sender);
                yield true;
            }
        };
    }

    private boolean adminConvert(CommandSender sender, String[] args) {
        if (args.length < 3 || !args[2].equalsIgnoreCase("axgraves")) {
            MessageService.send(sender, plugin.getConfigManager().prefixed("convert-usage"));
            return true;
        }

        File file;
        if (args.length >= 4) {
            file = new File(args[3]);
            if (!file.isAbsolute()) {
                file = new File(plugin.getDataFolder(), args[3]);
            }
        } else {
            file = AxGravesConverter.resolveDefaultFile(plugin);
        }

        File target = file;
        new AxGravesConverter(plugin).convertAsync(target, result -> {
            Map<String, String> placeholders = new HashMap<>();
            placeholders.put("path", target.getAbsolutePath());
            placeholders.put("imported", String.valueOf(result.imported()));
            placeholders.put("skipped", String.valueOf(result.skipped()));
            placeholders.put("error", result.error() == null ? "" : result.error());

            if (!target.isFile()) {
                MessageService.send(sender, plugin.getConfigManager().prefixed("convert-missing"), placeholders);
                return;
            }
            if (!result.success()) {
                MessageService.send(sender, plugin.getConfigManager().prefixed("convert-failed"), placeholders);
                return;
            }

            MessageService.send(sender, plugin.getConfigManager().prefixed("convert-done"), placeholders);
            plugin.getLogger().info("AxGraves convert: imported " + result.imported()
                    + ", skipped " + result.skipped() + " from " + target.getAbsolutePath());
        });
        return true;
    }

    private static final int ADMIN_LIST_PAGE_SIZE = 8;

    private boolean adminList(CommandSender sender, String[] args) {
        // /admin list
        // /admin list <page>
        // /admin list <player> [page]
        if (args.length < 3 || isPositiveInt(args[2])) {
            int page = args.length >= 3 ? Integer.parseInt(args[2]) : 1;
            return sendAdminList(sender, args, null, page);
        }

        int page = 1;
        if (args.length >= 4) {
            if (!isPositiveInt(args[3])) {
                MessageService.send(sender, plugin.getConfigManager().prefixed("admin-list-usage"));
                return true;
            }
            page = Integer.parseInt(args[3]);
        }

        String name = args[2];
        OfflinePlayer fast = resolveKnownPlayerFast(name);
        if (fast != null) {
            return sendAdminList(sender, args, fast, page);
        }

        // Scanning every offline player reads player data from disk; keep it off the server thread.
        int finalPage = page;
        SchedulerUtils.runAsync(plugin, () -> {
            OfflinePlayer found = scanOfflinePlayers(name);
            SchedulerUtils.runSync(plugin, () -> {
                if (found == null) {
                    Map<String, String> missing = new HashMap<>();
                    missing.put("player", name);
                    MessageService.send(sender, plugin.getConfigManager().prefixed("admin-player-not-found"), missing);
                    return;
                }
                sendAdminList(sender, args, found, finalPage);
            });
        });
        return true;
    }

    private boolean sendAdminList(CommandSender sender, String[] args, OfflinePlayer target, int page) {
        List<Grave> graves = target == null
                ? plugin.getGraveManager().getAllSorted()
                : plugin.getGraveManager().getByOwner(target.getUniqueId());

        if (graves.isEmpty()) {
            if (target != null) {
                Map<String, String> none = new HashMap<>();
                none.put("player", displayName(target, args.length >= 3 ? args[2] : "?"));
                MessageService.send(sender, plugin.getConfigManager().prefixed("admin-none"), none);
            } else {
                MessageService.send(sender, plugin.getConfigManager().prefixed("admin-none-all"));
            }
            return true;
        }

        int totalPages = Math.max(1, (int) Math.ceil(graves.size() / (double) ADMIN_LIST_PAGE_SIZE));
        if (page > totalPages) {
            page = totalPages;
        }

        int from = (page - 1) * ADMIN_LIST_PAGE_SIZE;
        int to = Math.min(from + ADMIN_LIST_PAGE_SIZE, graves.size());

        Map<String, String> header = new HashMap<>();
        header.put("count", String.valueOf(graves.size()));
        header.put("page", String.valueOf(page));
        header.put("pages", String.valueOf(totalPages));
        if (target == null) {
            MessageService.send(sender, plugin.getConfigManager().prefixed("admin-list-all-header"), header);
        } else {
            header.put("player", displayName(target, args[2]));
            MessageService.send(sender, plugin.getConfigManager().prefixed("admin-list-header"), header);
        }

        for (int i = from; i < to; i++) {
            Grave grave = graves.get(i);
            int index = i + 1;
            Map<String, String> placeholders = plugin.getGraveManager().placeholders(grave, index);
            placeholders.put("id", grave.getId());
            String entryKey = target == null ? "admin-list-all-entry" : "admin-list-entry";
            MessageService.send(sender, plugin.getConfigManager().prefixed(entryKey), placeholders);
        }

        if (totalPages > 1) {
            Map<String, String> footer = new HashMap<>();
            footer.put("page", String.valueOf(page));
            footer.put("pages", String.valueOf(totalPages));
            if (target == null) {
                footer.put("next", page < totalPages
                        ? "/rexgraves admin list " + (page + 1)
                        : "/rexgraves admin list " + page);
            } else {
                String name = displayName(target, args[2]);
                footer.put("next", page < totalPages
                        ? "/rexgraves admin list " + name + " " + (page + 1)
                        : "/rexgraves admin list " + name + " " + page);
            }
            MessageService.send(sender, plugin.getConfigManager().prefixed("admin-list-page"), footer);
        }
        return true;
    }

    private static boolean isPositiveInt(String raw) {
        try {
            return Integer.parseInt(raw) > 0;
        } catch (NumberFormatException e) {
            return false;
        }
    }

    private static String displayName(OfflinePlayer player, String fallback) {
        if (player.getName() != null && !player.getName().isBlank()) {
            return player.getName();
        }
        return fallback == null || fallback.isBlank() ? "Unknown" : fallback;
    }

    /**
     * Resolve a real known player: online, grave owner match, or hasPlayedBefore.
     * Avoids inventing offline UUIDs for random names.
     */
    private OfflinePlayer resolveKnownPlayerFast(String name) {
        if (name == null || name.isBlank()) {
            return null;
        }

        Player online = Bukkit.getPlayerExact(name);
        if (online != null) {
            return online;
        }

        for (Grave grave : plugin.getGraveManager().getAll()) {
            if (grave.getOwnerName() != null && grave.getOwnerName().equalsIgnoreCase(name)) {
                return Bukkit.getOfflinePlayer(grave.getOwnerId());
            }
        }

        try {
            UUID uuid = UUID.fromString(name);
            OfflinePlayer byId = Bukkit.getOfflinePlayer(uuid);
            if (byId.isOnline() || byId.hasPlayedBefore() || !plugin.getGraveManager().getByOwner(uuid).isEmpty()) {
                return byId;
            }
        } catch (IllegalArgumentException ignored) {
        }
        return null;
    }

    private static OfflinePlayer scanOfflinePlayers(String name) {
        for (OfflinePlayer offline : Bukkit.getOfflinePlayers()) {
            if (offline.getName() != null && offline.getName().equalsIgnoreCase(name)
                    && (offline.hasPlayedBefore() || offline.isOnline())) {
                return offline;
            }
        }
        return null;
    }

    private boolean adminRemove(CommandSender sender, String[] args) {
        if (args.length < 3) {
            sender.sendMessage("Usage: /rexgraves admin remove <id>");
            return true;
        }
        Optional<Grave> graveOpt = plugin.getGraveManager().get(args[2]);
        if (graveOpt.isEmpty()) {
            MessageService.send(sender, plugin.getConfigManager().prefixed("not-found"));
            return true;
        }
        Grave grave = graveOpt.get();
        plugin.getGraveManager().removeGrave(grave, GraveRemoveEvent.Reason.ADMIN, false);
        plugin.getGraveManager().notifyRemoved(grave);
        Map<String, String> placeholders = plugin.getGraveManager().placeholders(grave, 1);
        MessageService.send(sender, plugin.getConfigManager().prefixed("admin-removed"), placeholders);
        return true;
    }

    private boolean adminTp(CommandSender sender, String[] args) {
        if (!(sender instanceof Player player)) {
            sender.sendMessage("Players only.");
            return true;
        }
        if (args.length < 3) {
            sender.sendMessage("Usage: /rexgraves admin tp <id>");
            return true;
        }
        Optional<Grave> graveOpt = plugin.getGraveManager().get(args[2]);
        if (graveOpt.isEmpty()) {
            MessageService.send(player, plugin.getConfigManager().prefixed("not-found"));
            return true;
        }
        plugin.getTeleports().teleport(player, graveOpt.get(), 1, true);
        return true;
    }

    private boolean adminOpen(CommandSender sender, String[] args) {
        if (!(sender instanceof Player player)) {
            sender.sendMessage("Players only.");
            return true;
        }
        if (args.length < 3) {
            sender.sendMessage("Usage: /rexgraves admin open <id>");
            return true;
        }
        Optional<Grave> grave = plugin.getGraveManager().get(args[2]);
        if (grave.isEmpty()) {
            MessageService.send(player, plugin.getConfigManager().prefixed("not-found"));
            return true;
        }
        plugin.getGraveManager().openGrave(player, grave.get(), false);
        return true;
    }

    private boolean adminReturn(CommandSender sender, String[] args) {
        if (args.length < 3) {
            sender.sendMessage("Usage: /rexgraves admin return <id>");
            return true;
        }
        Grave grave = plugin.getGraveManager().get(args[2]).orElse(null);
        if (grave == null) {
            MessageService.send(sender, plugin.getConfigManager().prefixed("not-found"));
            return true;
        }
        Player owner = Bukkit.getPlayer(grave.getOwnerId());
        Map<String, String> placeholders = plugin.getGraveManager().placeholders(grave, 1);
        if (owner == null || owner.isDead()) {
            MessageService.send(sender, plugin.getConfigManager().prefixed("return-offline"), placeholders);
            return true;
        }
        SchedulerUtils.runForPlayer(plugin, owner, () -> {
            boolean complete = plugin.getGraveManager().returnToOwner(owner, grave);
            if (complete) {
                MessageService.send(owner, plugin.getConfigManager().prefixed("returned"), placeholders);
            }
            MessageService.send(sender, plugin.getConfigManager().prefixed(complete ? "admin-returned" : "admin-returned-partial"),
                    placeholders);
        });
        return true;
    }

    private void deny(CommandSender sender) {
        MessageService.send(sender, plugin.getConfigManager().prefixed("no-permission"));
    }

    @Override
    public @Nullable List<String> onTabComplete(@NotNull CommandSender sender, @NotNull Command command, @NotNull String alias, @NotNull String[] args) {
        if (args.length == 1) {
            List<String> options = new ArrayList<>(Arrays.asList("help", "menu", "list", "locate", "track", "tp", "compass"));
            if (sender.hasPermission("rexgraves.reload")) {
                options.add("reload");
            }
            if (sender.hasPermission("rexgraves.admin")) {
                options.add("admin");
            }
            return filter(options, args[0]);
        }

        if (args.length == 2 && args[0].equalsIgnoreCase("admin") && sender.hasPermission("rexgraves.admin")) {
            return filter(Arrays.asList("list", "open", "return", "remove", "tp", "convert"), args[1]);
        }

        if (args.length == 3 && args[0].equalsIgnoreCase("admin") && args[1].equalsIgnoreCase("list")) {
            List<String> suggestions = new ArrayList<>();
            suggestions.add("1");
            for (Player online : Bukkit.getOnlinePlayers()) {
                suggestions.add(online.getName());
            }
            for (Grave grave : plugin.getGraveManager().getAll()) {
                if (grave.getOwnerName() != null && !suggestions.contains(grave.getOwnerName())) {
                    suggestions.add(grave.getOwnerName());
                }
            }
            return filter(suggestions, args[2]);
        }

        if (args.length == 4 && args[0].equalsIgnoreCase("admin") && args[1].equalsIgnoreCase("list")) {
            return filter(List.of("1", "2", "3"), args[3]);
        }

        if (args.length == 3 && args[0].equalsIgnoreCase("admin") && args[1].equalsIgnoreCase("convert")) {
            return filter(List.of("axgraves"), args[2]);
        }

        if (args.length == 3 && args[0].equalsIgnoreCase("admin")
                && Set.of("remove", "tp", "open", "return").contains(args[1].toLowerCase(Locale.ROOT))
                && sender.hasPermission("rexgraves.admin")) {
            return filter(plugin.getGraveManager().getAll().stream().map(Grave::getId).collect(Collectors.toList()), args[2]);
        }

        if (args.length == 2 && Set.of("tp", "compass", "track").contains(args[0].toLowerCase(Locale.ROOT))
                && sender instanceof Player player) {
            List<Grave> graves = plugin.getGraveManager().getByOwner(player.getUniqueId());
            List<String> indexes = new ArrayList<>();
            if (args[0].equalsIgnoreCase("track")) {
                indexes.add("off");
            }
            for (int i = 1; i <= graves.size(); i++) {
                indexes.add(String.valueOf(i));
            }
            return filter(indexes, args[1]);
        }

        return List.of();
    }

    private List<String> filter(List<String> options, String input) {
        String needle = input.toLowerCase(Locale.ROOT);
        return options.stream()
                .filter(option -> option.toLowerCase(Locale.ROOT).startsWith(needle))
                .collect(Collectors.toList());
    }
}
