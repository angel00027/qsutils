package org.qs.qsutils.command;

import me.clip.placeholderapi.PlaceholderAPI;
import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.qs.qsutils.Qsutils;
import org.qs.qsutils.discord.DiscordWebhook;
import org.qs.qsutils.util.ColorUtil;
import org.qs.qsutils.util.ColorUtil2;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

public class QSUtilsCommand implements CommandExecutor, TabCompleter {

    private final Qsutils plugin;

    public QSUtilsCommand(Qsutils plugin) {
        this.plugin = plugin;
    }

    // =====================================================
    // 🔹 CORE MINECRAFT SENDER (OPTIMIZADO)
    // =====================================================
    private void sendMinecraft(List<?> lines, CommandSender sender, boolean papi) {

        for (Object obj : lines) {

            if (!(obj instanceof String line)) {
                continue;
            }

            boolean center = false;

            // =====================================================
            // CENTER SUPPORT
            // =====================================================
            if (line.startsWith("center:")) {
                center = true;
                line = line.replaceFirst("center:\\s*", "");
            }

            // =====================================================
            // PLACEHOLDERAPI
            // =====================================================
            if (sender instanceof Player player && papi) {
                line = PlaceholderAPI.setPlaceholders(player, line);
            }

            // =====================================================
            // COUNTDOWN PLACEHOLDERS
            // =====================================================
            line = applyCountdownPlaceholders(line);

            // =====================================================
            // CENTER TEXT
            // =====================================================
            if (center) {

                // centramos SOLO el texto limpio
                String stripped = ColorUtil2.strip(line);

                int spaces = Math.max(0, (80 - stripped.length()) / 2);

                line = " ".repeat(spaces) + line;
            }

            // =====================================================
            // PARSE COMPONENT
            // =====================================================
            Component finalMsg = ColorUtil2.parse(line);

            // =====================================================
            // SEND TO ALL PLAYERS
            // =====================================================
            Bukkit.broadcast(finalMsg);
        }
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {

        if (!sender.hasPermission("qsutils.use")) {
            sender.sendMessage("§cNo tienes permiso.");
            return true;
        }

        if (args.length == 0) {
            sendHelp(sender);
            return true;
        }

        switch (args[0].toLowerCase()) {

            case "version":
                sender.sendMessage("§6QSUtils §fv1.1");
                return true;

            case "parse":
            case "debug":

                if (!sender.hasPermission("qsutils.debug")) {
                    sender.sendMessage("§cNo tienes permiso.");
                    return true;
                }

                if (!(sender instanceof Player player)) {
                    sender.sendMessage("§cSolo jugadores.");
                    return true;
                }

                if (args.length < 2) {
                    sender.sendMessage("§cDebes especificar un placeholder.");
                    return true;
                }

                if (args[0].equalsIgnoreCase("parse")) {
                    parsePlaceholder(player, sender, args[1]);
                } else {
                    debugPlaceholder(player, sender, args[1]);
                }

                return true;

            case "item":

                if (!(sender instanceof Player player)) {
                    sender.sendMessage("§cSolo jugadores.");
                    return true;
                }

                if (!sender.hasPermission("qsutils.item")) {
                    sender.sendMessage("§cNo tienes permiso.");
                    return true;
                }

                if (args.length < 3) {
                    sender.sendMessage("§cUso: /qsutils item <categoria> <item>");
                    return true;
                }

                String category = args[1].toLowerCase();
                String itemId = args[2].toLowerCase();

                if (!plugin.getItemManager().existsCategory(category)) {
                    sender.sendMessage("§cLa categoría no existe.");
                    return true;
                }

                // =====================================================
                // ALL
                // =====================================================
                if (itemId.equalsIgnoreCase("all")) {

                    for (String id : plugin.getItemManager().getItems(category)) {

                        player.getInventory().addItem(
                                plugin.getItemManager()
                                        .buildItem(category, id)
                        );
                    }

                    sender.sendMessage("§aTodos los items entregados.");
                    return true;
                }

                // =====================================================
                // SINGLE ITEM
                // =====================================================
                if (!plugin.getItemManager().getItems(category).contains(itemId)) {
                    sender.sendMessage("§cEse item no existe.");
                    return true;
                }

                player.getInventory().addItem(
                        plugin.getItemManager()
                                .buildItem(category, itemId)
                );

                sender.sendMessage("§aItem entregado: §e" + itemId);

                return true;

            case "reload":

                if (!sender.hasPermission("qsutils.reload")) {
                    sender.sendMessage("§cNo tienes permiso.");
                    return true;
                }

                plugin.getScheduler().stop();              // 👈 parar task viejo
                plugin.reloadPluginConfig();              // 👈 recargar config
                plugin.getScheduler().reloadData();       // 👈 recargar YAML interno
                plugin.getScheduler().start();            // 👈 iniciar task nuevo

                sender.sendMessage("§aConfiguración recargada correctamente.");
                return true;


            case "scheduler":

                if (!sender.hasPermission("qsutils.scheduler")) {
                    sender.sendMessage("§cNo tienes permiso.");
                    return true;
                }

                if (args.length < 2) {
                    sender.sendMessage("§cUso: /qsutils scheduler <reset>");
                    return true;
                }

                if (args[1].equalsIgnoreCase("reset")) {

                    if (args.length < 3) {
                        sender.sendMessage("§cUso: /qsutils scheduler reset <task>");
                        return true;
                    }

                    String task = args[2].toLowerCase();

                    if (!plugin.getConfig().isConfigurationSection("scheduler.tasks." + task)) {
                        sender.sendMessage("§cLa tarea no existe.");
                        return true;
                    }

                    plugin.getScheduler().resetTask(task);

                    sender.sendMessage("§aTarea reseteada: §e" + task);
                    return true;
                }

                sender.sendMessage("§cSubcomando inválido.");
                return true;

            case "give":

                if (!sender.hasPermission("qsutils.give")) {
                    sender.sendMessage("§cNo tienes permiso.");
                    return true;
                }

                if (args.length < 4) {
                    sender.sendMessage("§cUso: /qsutils give <player> <categoria> <item> [cantidad]");
                    return true;
                }

                Player target = Bukkit.getPlayerExact(args[1]);

                if (target == null) {
                    sender.sendMessage("§cJugador no encontrado.");
                    return true;
                }

                String categorys = args[2].toLowerCase();
                String itemIds = args[3].toLowerCase();

                int amount = 1;

                if (args.length >= 5) {
                    try {
                        amount = Integer.parseInt(args[4]);
                    } catch (NumberFormatException e) {
                        sender.sendMessage("§cCantidad inválida.");
                        return true;
                    }
                }

                if (!plugin.getItemManager().existsCategory(categorys)) {
                    sender.sendMessage("§cCategoría no existe.");
                    return true;
                }

                if (!plugin.getItemManager().getItems(categorys).contains(itemIds)) {
                    sender.sendMessage("§cItem no existe.");
                    return true;
                }

                ItemStack item = plugin.getItemManager().buildItem(categorys, itemIds);
                item.setAmount(Math.max(1, amount));

                target.getInventory().addItem(item);

                sender.sendMessage("§aItem enviado a §e" + target.getName() +
                        " §7(" + itemIds + " x" + amount + ")");

                return true;

            case "discord":

                if (args.length < 2) {
                    sender.sendMessage("§cUso: /qsutils discord <announce|broadcast>");
                    return true;
                }

                boolean papi = plugin.getServer().getPluginManager().isPluginEnabled("PlaceholderAPI");

                // =====================================================
                // 🔹 ANNOUNCE
                // =====================================================
                if (args[1].equalsIgnoreCase("announce")) {

                    if (args.length < 3) {
                        sender.sendMessage("§cUso: /qsutils discord announce <mensaje>");
                        return true;
                    }

                    String raw = String.join(" ", Arrays.copyOfRange(args, 2, args.length));

                    String webhook = plugin.getConfig().getString("discord.webhook");
                    if (webhook == null || webhook.isEmpty()) {
                        sender.sendMessage("§cWebhook no configurado.");
                        return true;
                    }

                    boolean sendToMinecraft = plugin.getConfig().getBoolean("discord.send-to-minecraft", false);

                    // =========================
                    // 🔹 DISCORD (SIN COLORES)
                    // =========================
                    String discordMessage = ColorUtil2.toDiscord(raw);

                    new DiscordWebhook(webhook).sendMessage(discordMessage);

                    // =========================
                    // 🔹 MINECRAFT (CON COLORES)
                    // =========================
                    if (sendToMinecraft) {

                        // NO PlaceholderAPI (como pediste)
                        List<String> mcMessages = Arrays.asList(raw.split("\n"));

                        sendMinecraft(mcMessages, sender, false);
                    }

                    sender.sendMessage("§aMensaje enviado a Discord.");
                    return true;
                }


                // =====================================================
                // 🔹 BROADCAST
                // =====================================================
                if (args[1].equalsIgnoreCase("broadcast")) {

                    if (args.length < 3) {
                        sender.sendMessage("§cUso: /qsutils discord broadcast <tipo>");
                        return true;
                    }

                    String type = args[2].toLowerCase();
                    String basePath = "discord.broadcasts." + type;

                    if (!plugin.getConfig().isConfigurationSection(basePath)) {
                        sender.sendMessage("§cBroadcast no existe: " + type);
                        return true;
                    }

                    // 🔥 FIX: SIN fallback global
                    boolean sendToMinecraft = plugin.getConfig()
                            .getBoolean(basePath + ".send-to-minecraft", false);

                    String webhookUrl = plugin.getConfig().getString(basePath + ".webhook");
                    if (webhookUrl == null || webhookUrl.isEmpty()) {
                        webhookUrl = plugin.getConfig().getString("discord.webhook");
                    }

                    if (webhookUrl == null || webhookUrl.isEmpty()) {
                        sender.sendMessage("§cWebhook no configurado.");
                        return true;
                    }

                    // =====================================================
                    // 🔹 EMBED
                    // =====================================================
                    if (plugin.getConfig().isConfigurationSection(basePath + ".embed")) {

                        String title = plugin.getConfig().getString(basePath + ".embed.title", "");
                        List<String> descList = plugin.getConfig().getStringList(basePath + ".embed.description");
                        String description = String.join("\n", descList);

                        int color = plugin.getConfig().getInt(basePath + ".embed.color", 16777215);
                        String footer = plugin.getConfig().getString(basePath + ".embed.footer", "");
                        String image = plugin.getConfig().getString(basePath + ".embed.image");
                        String thumbnail = plugin.getConfig().getString(basePath + ".embed.thumbnail");
                        String author = plugin.getConfig().getString(basePath + ".embed.author");

                        if (sender instanceof Player player && papi) {
                            title = PlaceholderAPI.setPlaceholders(player, title);
                            description = PlaceholderAPI.setPlaceholders(player, description);
                            footer = PlaceholderAPI.setPlaceholders(player, footer);
                            if (author != null) author = PlaceholderAPI.setPlaceholders(player, author);
                        }

                        new DiscordWebhook(webhookUrl).sendEmbed(
                                ColorUtil2.strip(title),
                                ColorUtil2.strip(description),
                                color,
                                ColorUtil2.strip(footer),
                                image,
                                thumbnail,
                                author != null ? ColorUtil2.strip(author) : null
                        );

                        // 🔹 SOLO si el evento lo permite
                        if (sendToMinecraft) {

                            List<String> mcMessages = plugin.getConfig()
                                    .getStringList(basePath + ".minecraft.message");

                            if (!mcMessages.isEmpty()) {
                                sendMinecraft(mcMessages, sender, papi);
                            }
                        }

                        sender.sendMessage("§aBroadcast embed enviado: §e" + type);
                        return true;
                    }

                    // =====================================================
                    // 🔹 MENSAJE SIMPLE
                    // =====================================================
                    String message = plugin.getConfig().isList(basePath + ".message")
                            ? String.join("\n", plugin.getConfig().getStringList(basePath + ".message"))
                            : plugin.getConfig().getString(basePath + ".message");

                    if (message == null || message.isEmpty()) {
                        sender.sendMessage("§cMensaje no configurado.");
                        return true;
                    }

                    if (sender instanceof Player player && papi) {
                        message = PlaceholderAPI.setPlaceholders(player, message);
                    }

                    new DiscordWebhook(webhookUrl).sendMessage(ColorUtil2.strip(message));

                    if (sendToMinecraft) {
                        sendMinecraft(Arrays.asList(message.split("\n")), sender, papi);
                    }

                    sender.sendMessage("§aBroadcast enviado: §e" + type);
                    return true;
                }

                sender.sendMessage("§cSubcomando inválido.");
                return true;

            default:
                sender.sendMessage("§cSubcomando desconocido.");
                sendHelp(sender);
                return true;
        }
    }

    private void sendHelp(CommandSender sender) {

        sender.sendMessage(" ");
        sender.sendMessage("§6§lQSUtils §7v1.1");
        sender.sendMessage("§8Plugins utilities system");
        sender.sendMessage(" ");

        if (sender.hasPermission("qsutils.use")) {
            sender.sendMessage("§e/qsutils version §7- Ver versión");
        }

        if (sender.hasPermission("qsutils.debug")) {
            sender.sendMessage("§e/qsutils parse <placeholder>");
            sender.sendMessage("§e/qsutils debug <placeholder>");
        }

        if (sender.hasPermission("qsutils.item")) {
            sender.sendMessage("§e/qsutils item <categoria> <item>");
            sender.sendMessage("§e/qsutils item <categoria> all");
        }

        if (sender.hasPermission("qsutils.scheduler")) {
            sender.sendMessage("§e/qsutils scheduler reset <task>");
        }

        if (sender.hasPermission("qsutils.reload")) {
            sender.sendMessage("§e/qsutils reload");
        }

        sender.sendMessage(" ");
    }


    private String centerText(String text, int lineLength) {
        if (text == null) return "";

        int messageLength = text.length();
        int spaces = Math.max(0, (lineLength - messageLength) / 2);

        return " ".repeat(spaces) + text;
    }

    private void parsePlaceholder(Player player, CommandSender sender, String placeholder) {
        String parsed = PlaceholderAPI.setPlaceholders(player, placeholder);

        sender.sendMessage("§6--- QSUtils Parse ---");
        sender.sendMessage("§f" + parsed);
    }

    private void debugPlaceholder(Player player, CommandSender sender, String placeholder) {
        String raw = PlaceholderAPI.setPlaceholders(player, placeholder);

        sender.sendMessage("§6--- QSUtils Debug ---");
        sender.sendMessage("§eOriginal: §f" + raw);
        sender.sendMessage("§eLegacy: §f" + ColorUtil.toLegacy(raw));
        sender.sendMessage("§eStripped: §f" + ColorUtil.strip(raw));
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {

        List<String> completions = new ArrayList<>();

        // =====================================================
        // ROOT
        // =====================================================
        if (args.length == 1) {

            if (sender.hasPermission("qsutils.use")) {
                completions.add("version");
                completions.add("discord");
            }

            if (sender.hasPermission("qsutils.debug")) {
                completions.add("parse");
                completions.add("debug");
            }

            if (sender.hasPermission("qsutils.item")) {
                completions.add("item");
            }

            if (sender.hasPermission("qsutils.scheduler")) {
                completions.add("scheduler");
            }

            if (sender.hasPermission("qsutils.reload")) {
                completions.add("reload");
            }

            if (sender.hasPermission("qsutils.give")) {
                completions.add("give");
            }
        }

        // =====================================================
        // DISCORD
        // =====================================================
        if (args.length == 2
                && args[0].equalsIgnoreCase("discord")) {

            completions.add("announce");
            completions.add("broadcast");
        }

        // =====================================================
        // DISCORD BROADCAST TYPES
        // =====================================================
        if (args.length == 3
                && args[0].equalsIgnoreCase("discord")
                && args[1].equalsIgnoreCase("broadcast")) {

            if (plugin.getConfig().isConfigurationSection("discord.broadcasts")) {

                completions.addAll(
                        plugin.getConfig()
                                .getConfigurationSection("discord.broadcasts")
                                .getKeys(false)
                );
            }
        }

        // =====================================================
        // ITEM CATEGORY
        // =====================================================
        if (args.length == 2
                && args[0].equalsIgnoreCase("item")) {

            completions.addAll(
                    plugin.getItemManager().getCategories()
            );
        }

        // =====================================================
        // ITEM IDS
        // =====================================================
        if (args.length == 3
                && args[0].equalsIgnoreCase("item")) {

            String category = args[1].toLowerCase();

            if (plugin.getItemManager().existsCategory(category)) {

                completions.addAll(
                        plugin.getItemManager().getItems(category)
                );

                completions.add("all");
            }
        }

        // =====================================================
        // GIVE - PLAYER
        // =====================================================
        if (args.length == 2
                && args[0].equalsIgnoreCase("give")) {

            for (Player p : Bukkit.getOnlinePlayers()) {
                completions.add(p.getName());
            }
        }

        // =====================================================
        // GIVE - CATEGORY
        // =====================================================
        if (args.length == 3
                && args[0].equalsIgnoreCase("give")) {

            completions.addAll(
                    plugin.getItemManager().getCategories()
            );
        }

        // =====================================================
        // GIVE - ITEM
        // =====================================================
        if (args.length == 4
                && args[0].equalsIgnoreCase("give")) {

            String category = args[2];

            if (plugin.getItemManager().existsCategory(category)) {
                completions.addAll(
                        plugin.getItemManager().getItems(category)
                );
            }
        }

        // =====================================================
        // GIVE - AMOUNT
        // =====================================================
        if (args.length == 5
                && args[0].equalsIgnoreCase("give")) {

            completions.add("1");
            completions.add("5");
            completions.add("16");
            completions.add("32");
            completions.add("64");
        }

        // =====================================================
        // SCHEDULER
        // =====================================================
        if (args.length == 2
                && args[0].equalsIgnoreCase("scheduler")) {

            completions.add("reset");
        }

        // =====================================================
        // SCHEDULER TASKS
        // =====================================================
        if (args.length == 3
                && args[0].equalsIgnoreCase("scheduler")
                && args[1].equalsIgnoreCase("reset")) {

            if (plugin.getConfig().isConfigurationSection("scheduler.tasks")) {

                completions.addAll(
                        plugin.getConfig()
                                .getConfigurationSection("scheduler.tasks")
                                .getKeys(false)
                );
            }
        }

        return completions;
    }


    private String applyCountdownPlaceholders(String line) {

        if (line == null || line.isEmpty()) {
            return "";
        }

        while (line.contains("%qsutils_countdown_")) {

            int start = line.indexOf("%qsutils_countdown_");

            if (start == -1) {
                break;
            }

            int end = line.indexOf("%", start + "%qsutils_countdown_".length());

            if (end == -1) {
                break;
            }

            String full = line.substring(start, end + 1);

            String key = full
                    .replace("%qsutils_countdown_", "")
                    .replace("%", "");

            String value = plugin.getScheduler().getCountdownFormatted(key);

            if (value == null) {
                value = "0s";
            }

            line = line.replace(full, value);
        }

        return line;
    }
}