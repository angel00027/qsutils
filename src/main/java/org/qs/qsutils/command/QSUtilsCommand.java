package org.qs.qsutils.command;

import me.clip.placeholderapi.PlaceholderAPI;
import net.kyori.adventure.text.Component;
import org.bukkit.*;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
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
import java.util.UUID;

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

            case "addons": {
                org.qs.qsutils.addon.AddonLoader al = plugin.getAddonLoader();
                if (al == null || al.loaded().isEmpty()) {
                    sender.sendMessage("§7No hay addons en §fplugins/qsutils/addons/");
                    return true;
                }
                sender.sendMessage("§6Addons de qsutils §7(" + al.loaded().size() + "):");
                for (org.bukkit.plugin.Plugin p : al.loaded()) {
                    sender.sendMessage((p.isEnabled() ? " §a● " : " §c● ") + "§f" + p.getName()
                            + " §7v" + p.getDescription().getVersion());
                }
                return true;
            }

            case "version": {

                String name = plugin.getDescription().getName();
                String version = plugin.getDescription().getVersion();

                String format = plugin.getConfig().getString(
                        "plugin.version-format",
                        "&6{name} &fv{version}"
                );

                boolean showServer = plugin.getConfig().getBoolean("plugin.show-server", true);

                String message = format
                        .replace("{name}", name)
                        .replace("{version}", version);

                sender.sendMessage(ColorUtil2.parse(message));

                if (showServer) {
                    sender.sendMessage("§7Server: §f" + Bukkit.getVersion());
                }

                return true;
            }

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

                if (args.length < 2) {
                    sender.sendMessage("§cUso: /qsutils reload <config|items|scheduler|all>");
                    return true;
                }

                switch (args[1].toLowerCase()) {

                    case "config" -> {
                        plugin.reloadPluginConfig();
                        plugin.getMessageManager().reload();
                        plugin.getEventCodeManager().reload();
                        sender.sendMessage("§aConfig recargada.");
                    }

                    case "items" -> {
                        plugin.getItemManager().reload();
                        sender.sendMessage("§aItems recargados.");
                    }

                    case "scheduler" -> {

                        plugin.reloadPluginConfig();

                        plugin.getScheduler().reload();

                        sender.sendMessage("§aScheduler recargado.");
                    }

                    case "all" -> {
                        plugin.reloadPluginConfig();
                        plugin.getMessageManager().reload();
                        plugin.getItemManager().reload();
                        plugin.getEventCodeManager().reload();
                        plugin.getScheduler().reload();

                        sender.sendMessage("§aTodo recargado correctamente.");
                    }

                    default -> sender.sendMessage("§cUso: /qsutils reload <config|items|scheduler|all>");
                }

                return true;

            case "streamer": {

                if (!sender.hasPermission("qsutils.streamer")) {
                    sender.sendMessage("§cNo tienes permiso.");
                    return true;
                }

                if (args.length < 2) {
                    sender.sendMessage("§cUso:");
                    sender.sendMessage("§7/qsutils streamer addvote <owner>");
                    sender.sendMessage("§7/qsutils streamer resetvotes <owner>");
                    sender.sendMessage("§7/qsutils streamer votes <owner>");
                    return true;
                }

                // =====================================================
                // ADDVOTE
                // =====================================================
                if (args[1].equalsIgnoreCase("addvote")) {

                    if (args.length < 3) {
                        sender.sendMessage("§cUso: /qsutils streamer addvote <owner>");
                        return true;
                    }

                    String owner = args[2];

                    UUID fakeUUID = UUID.randomUUID();

                    plugin.getStreamerManager().addTestVote(
                            owner,
                            fakeUUID
                    );

                    // =====================================================
                    // CHECK REWARDS
                    // =====================================================

                    Player ownerPlayer =
                            plugin.getServer().getPlayerExact(owner);

                    if (ownerPlayer != null) {

                        plugin.getStreamerRewardManager()
                                .checkRewards(ownerPlayer, owner);
                    }

                    int votes = plugin.getStreamerManager()
                            .getTotalVotes(owner);

                    sender.sendMessage(
                            "§aVoto agregado a §e" + owner
                                    + " §7(Total: " + votes + ")"
                    );

                    return true;
                }

                // =====================================================
                // RESETVOTES
                // =====================================================
                if (args[1].equalsIgnoreCase("resetvotes")) {

                    if (args.length < 3) {
                        sender.sendMessage("§cUso: /qsutils streamer resetvotes <owner>");
                        return true;
                    }

                    String owner = args[2];

                    plugin.getStreamerManager().resetVotes(owner);

                    sender.sendMessage(
                            "§eVotos reiniciados de §6" + owner
                    );

                    return true;
                }

                // =====================================================
                // VOTES
                // =====================================================
                if (args[1].equalsIgnoreCase("votes")) {

                    if (args.length < 3) {
                        sender.sendMessage("§cUso: /qsutils streamer votes <owner>");
                        return true;
                    }

                    String owner = args[2];

                    int votes = plugin.getStreamerManager()
                            .getTotalVotes(owner);

                    sender.sendMessage(
                            "§a" + owner + " tiene §e" + votes + " §avotos."
                    );

                    return true;
                }

                sender.sendMessage("§cSubcomando inválido.");
                return true;
            }

            case "scheduler":

                if (!sender.hasPermission("qsutils.scheduler")) {
                    sender.sendMessage("§cNo tienes permiso.");
                    return true;
                }

                if (args.length < 2) {
                    sender.sendMessage("§cUso: /qsutils scheduler <reset|run>");
                    return true;
                }

                // =====================================================
                // RESET
                // =====================================================
                if (args[1].equalsIgnoreCase("reset")) {

                    if (args.length < 3) {
                        sender.sendMessage("§cUso: /qsutils scheduler reset <task>");
                        return true;
                    }

                    String task = args[2].toLowerCase();

                    if (!plugin.getConfig().isConfigurationSection(
                            "scheduler.tasks." + task
                    )) {

                        sender.sendMessage("§cLa tarea no existe.");
                        return true;
                    }

                    plugin.getScheduler().resetTask(task);
                    plugin.getScheduler().reload();
                    sender.sendMessage(
                            "§aTarea reseteada: §e" + task
                    );

                    return true;
                }

                // =====================================================
                // STOP
                // =====================================================
                if (args[1].equalsIgnoreCase("stop")) {

                    if (args.length < 3) {
                        sender.sendMessage("§cUso: /qsutils scheduler stop <task>");
                        return true;
                    }

                    String task = args[2].toLowerCase();

                    boolean success =
                            plugin.getScheduler().stopTask(task);

                    if (!success) {
                        sender.sendMessage("§cLa tarea no existe.");
                        return true;
                    }

                    sender.sendMessage(
                            "§eTarea detenida: §6" + task
                    );

                    return true;
                }

                // =====================================================
                // RUN
                // =====================================================
                if (args[1].equalsIgnoreCase("run")) {

                    if (args.length < 3) {
                        sender.sendMessage("§cUso: /qsutils scheduler run <task>");
                        return true;
                    }

                    String task = args[2].toLowerCase();

                    boolean success =
                            plugin.getScheduler().runTaskNow(task);

                    if (!success) {
                        sender.sendMessage("§cLa tarea no existe.");
                        return true;
                    }

                    sender.sendMessage(
                            "§aTarea ejecutada manualmente: §e" + task
                    );

                    return true;
                }

                sender.sendMessage("§cSubcomando inválido.");
                return true;


            case "craft": {

                if (!(sender instanceof Player player)) {
                    sender.sendMessage("§cSolo jugadores.");
                    return true;
                }

                if (!sender.hasPermission("qsutils.craft")) {
                    sender.sendMessage("§cNo tienes permiso.");
                    return true;
                }

                if (plugin.getRecipeManager().getRecipes().isEmpty()) {
                    sender.sendMessage("§cNo hay crafteos configurados.");
                    return true;
                }

                plugin.getRecipeManager().openFor(player);
                return true;
            }


            case "craftadmin": {

                if (!(sender instanceof Player player)) {
                    sender.sendMessage("§cSolo jugadores.");
                    return true;
                }

                if (!sender.hasPermission("qsutils.craft.admin")) {
                    sender.sendMessage("§cNo tienes permiso.");
                    return true;
                }

                plugin.getCraftAdminGUI().openMain(player);
                return true;
            }


            case "saveitem": {

                if (!(sender instanceof Player player)) {
                    sender.sendMessage("§cSolo jugadores.");
                    return true;
                }

                if (!sender.hasPermission("qsutils.item.save")) {
                    sender.sendMessage("§cNo tienes permiso.");
                    return true;
                }

                if (args.length < 2) {
                    sender.sendMessage("§cUso: /qsutils saveitem <id>");
                    return true;
                }

                String id = args[1].toLowerCase();
                ItemStack item = player.getInventory().getItemInMainHand();

                if (item.getType().isAir()) {
                    sender.sendMessage("§cNo puedes guardar aire.");
                    return true;
                }

                // 🔹 PROTECCIÓN: ya existe
                if (plugin.getItemStorageManager().getItem(id) != null) {
                    sender.sendMessage("§cYa existe un item con ese ID.");
                    sender.sendMessage("§7Usa §e/qsutils replaceitem " + id);
                    return true;
                }

                plugin.getItemStorageManager().saveItem(id, item);

                sender.sendMessage("§aItem guardado como §e" + id);
                return true;
            }


            case "replaceitem": {

                if (!(sender instanceof Player player)) {
                    sender.sendMessage("§cSolo jugadores.");
                    return true;
                }

                if (!sender.hasPermission("qsutils.item.save")) {
                    sender.sendMessage("§cNo tienes permiso.");
                    return true;
                }

                if (args.length < 2) {
                    sender.sendMessage("§cUso: /qsutils replaceitem <id>");
                    return true;
                }

                String id = args[1].toLowerCase();
                ItemStack item = player.getInventory().getItemInMainHand();

                if (item.getType().isAir()) {
                    sender.sendMessage("§cNo puedes guardar aire.");
                    return true;
                }

                plugin.getItemStorageManager().saveItem(id, item);

                sender.sendMessage("§eItem reemplazado: §6" + id);
                return true;
            }


            case "getitem": {

                if (!(sender instanceof Player player)) {
                    sender.sendMessage("§cSolo jugadores.");
                    return true;
                }

                if (!sender.hasPermission("qsutils.item.get")) {
                    sender.sendMessage("§cNo tienes permiso.");
                    return true;
                }

                if (args.length < 2) {
                    sender.sendMessage("§cUso: /qsutils getitem <id>");
                    return true;
                }

                String id = args[1].toLowerCase();

                ItemStack item = plugin.getItemStorageManager().getItem(id);

                if (item == null) {
                    sender.sendMessage("§cEse item no existe.");
                    return true;
                }

                player.getInventory().addItem(item);
                sender.sendMessage("§aItem recibido: §e" + id);

                return true;
            }

            case "elevator": {

                if (!sender.hasPermission("qsutils.elevator.admin")) {
                    sender.sendMessage("§cNo tienes permiso.");
                    return true;
                }

                if (args.length < 2) {
                    sender.sendMessage("§cUso: /qsutils elevator <give|set|unset|list|blocks>");
                    sender.sendMessage("§7/qsutils elevator give <id> [jugador]");
                    sender.sendMessage("§7/qsutils elevator set <id> §8- §fRegistra el bloque que miras");
                    sender.sendMessage("§7/qsutils elevator unset [id] §8- §fElimina un bloque registrado");
                    sender.sendMessage("§7/qsutils elevator list");
                    sender.sendMessage("§7/qsutils elevator blocks");
                    return true;
                }

                // =====================================================
                // LIST (items definidos en config)
                // =====================================================
                if (args[1].equalsIgnoreCase("list")) {

                    var elevatorManager = plugin.getElevatorManager();

                    if (elevatorManager.getBlockIds().isEmpty()) {
                        sender.sendMessage("§cNo hay bloques de ascensor configurados.");
                        return true;
                    }

                    sender.sendMessage("§6Bloques de ascensor (items):");

                    for (String id : elevatorManager.getBlockIds()) {
                        var def = elevatorManager.getBlockDef(id);
                        sender.sendMessage("§7- §e" + id + " §7-> §f" + def.getMaterial().name());
                    }

                    return true;
                }

                // =====================================================
                // BLOCKS (bloques registrados persistidos)
                // =====================================================
                if (args[1].equalsIgnoreCase("blocks")) {

                    var registered = plugin.getElevatorManager().getRegisteredBlocks();

                    if (registered.isEmpty()) {
                        sender.sendMessage("§cNo hay bloques de ascensor registrados.");
                        return true;
                    }

                    sender.sendMessage("§6Bloques de ascensor registrados: §e" + registered.size());

                    for (var data : registered) {
                        sender.sendMessage(
                                "§7- §e" + data.id()
                                        + " §7-> §f" + data.material()
                                        + " §7(" + data.world()
                                        + " " + data.x() + ", " + data.y() + ", " + data.z() + ")"
                        );
                    }

                    return true;
                }

                // =====================================================
                // SET (registrar un bloque ya colocado, con id custom)
                // =====================================================
                if (args[1].equalsIgnoreCase("set")) {

                    if (args.length < 3) {
                        sender.sendMessage("§cUso: /qsutils elevator set <id>");
                        return true;
                    }

                    if (!(sender instanceof Player player)) {
                        sender.sendMessage("§cSolo jugadores.");
                        return true;
                    }

                    String id = args[2].toLowerCase();

                    Block target = getElevatorTargetBlock(player);
                    if (target.getType().isAir()) {
                        sender.sendMessage("§cDebes mirar un bloque solido.");
                        return true;
                    }

                    plugin.getElevatorManager().registerBlock(target, id, null, player.getUniqueId().toString());

                    sender.sendMessage(
                            "§aBloque registrado como ascensor: §e" + id
                                    + " §7(" + target.getX() + ", " + target.getY() + ", " + target.getZ() + ")"
                    );

                    return true;
                }

                // =====================================================
                // UNSET (eliminar registro por id o mirando el bloque)
                // =====================================================
                if (args[1].equalsIgnoreCase("unset")) {

                    boolean removed;

                    if (args.length >= 3) {
                        removed = plugin.getElevatorManager().unregisterBlockById(args[2]);
                    } else {
                        if (!(sender instanceof Player player)) {
                            sender.sendMessage("§cDebes especificar un id o ser un jugador.");
                            return true;
                        }
                        Block target = getElevatorTargetBlock(player);
                        removed = plugin.getElevatorManager().unregisterBlock(target);
                    }

                    if (!removed) {
                        sender.sendMessage("§cNo se encontro ese bloque de ascensor.");
                        return true;
                    }

                    sender.sendMessage("§cBloque de ascensor eliminado.");
                    return true;
                }

                // =====================================================
                // GIVE
                // =====================================================
                if (args[1].equalsIgnoreCase("give")) {

                    if (args.length < 3) {
                        sender.sendMessage("§cUso: /qsutils elevator give <id> [jugador]");
                        return true;
                    }

                    String blockId = args[2].toLowerCase();

                    if (!plugin.getElevatorManager().getGiveIds().contains(blockId)) {
                        sender.sendMessage("§cEse bloque de ascensor no existe.");
                        return true;
                    }

                    Player target;

                    if (args.length >= 4) {
                        target = Bukkit.getPlayerExact(args[3]);
                        if (target == null) {
                            sender.sendMessage("§cJugador no encontrado.");
                            return true;
                        }
                    } else {
                        if (!(sender instanceof Player player)) {
                            sender.sendMessage("§cDebes especificar un jugador.");
                            return true;
                        }
                        target = player;
                    }

                    ItemStack item = plugin.getElevatorManager().buildItem(blockId);
                    target.getInventory().addItem(item);

                    sender.sendMessage(
                            "§aBloque de ascensor entregado a §e" + target.getName()
                                    + " §7(" + blockId + ")"
                    );

                    return true;
                }

                sender.sendMessage("§cSubcomando inválido.");
                return true;
            }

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


            case "gui": {

                if (!(sender instanceof Player player)) {
                    sender.sendMessage("§cSolo jugadores.");
                    return true;
                }

                if (!sender.hasPermission("qsutils.getitem")) {
                    sender.sendMessage("§cNo tienes permiso.");
                    return true;
                }

                plugin.getItemStorageGUI().open(player);

                return true;
            }



            case "clearframes": {

                if (!sender.hasPermission("qsutils.clearframes")) {
                    sender.sendMessage("§cNo tienes permiso.");
                    return true;
                }

                sender.sendMessage("§eBuscando y limpiando marcos de anuncios redundantes...");

                int removedAmount = 0;

                // 1. Limpiar entidades físicas cargadas en todos los mundos
                for (org.bukkit.World world : Bukkit.getWorlds()) {
                    for (org.bukkit.entity.GlowItemFrame gif : world.getEntitiesByClass(org.bukkit.entity.GlowItemFrame.class)) {

                        // Validar si el marco pertenece a este plugin usando el adDisplayKey del AdManager
                        if (gif.getPersistentDataContainer().has(plugin.getAdManager().getAdButtonKey().getNamespace() != null
                                ? new org.bukkit.NamespacedKey(plugin, "ad_display")
                                : null, org.bukkit.persistence.PersistentDataType.STRING) ||
                                gif.getPersistentDataContainer().has(plugin.getAdManager().getAdButtonKey(), org.bukkit.persistence.PersistentDataType.STRING)) {

                            gif.remove();
                            removedAmount++;
                        }
                    }
                }

                // 2. Vaciar las estructuras de datos del gestor para evitar punteros muertos
                plugin.getAdManager().clearAllFrames();

                // 3. Forzar un render limpio para volver a dibujar solo los necesarios
                plugin.getAdManager().renderAll();

                sender.sendMessage("§a¡Limpieza completada! Se eliminaron §e" + removedAmount + " §amarcos huérfanos.");
                return true;
            }



            case "debugcount": {

                if (!(sender instanceof Player player)) {
                    sender.sendMessage("§cSolo jugadores.");
                    return true;
                }

                if (!sender.hasPermission("qsutils.debug")) {
                    sender.sendMessage("§cNo tienes permiso.");
                    return true;
                }

                if (args.length < 2) {
                    sender.sendMessage("§cUso: /qsutils debugcount <radio>");
                    return true;
                }

                int radius;
                try {
                    radius = Integer.parseInt(args[1]);
                } catch (NumberFormatException e) {
                    sender.sendMessage("§cEl radio debe ser un número entero válido.");
                    return true;
                }

                if (radius <= 0) {
                    sender.sendMessage("§cEl radio debe ser mayor a 0.");
                    return true;
                }

                // Limitar radio de escaneo por rendimiento
                if (radius > 150) {
                    radius = 150;
                    player.sendMessage("§eRadio limitado a 150 bloques para el escaneo.");
                }

                // Mapa para agrupar tipos de entidad y sus cantidades
                java.util.Map<org.bukkit.entity.EntityType, Integer> entityCounts = new java.util.HashMap<>();
                int totalEntities = 0;

                // Escanear entidades en el área cuadrada/cúbica
                for (org.bukkit.entity.Entity entity : player.getNearbyEntities(radius, radius, radius)) {
                    org.bukkit.entity.EntityType type = entity.getType();
                    entityCounts.put(type, entityCounts.getOrDefault(type, 0) + 1);
                    totalEntities++;
                }

                player.sendMessage("§6===== DIAGNÓSTICO DE ENTIDADES (Radio: " + radius + ") =====");
                player.sendMessage("§7Total de entidades detectadas: §e" + totalEntities);

                if (totalEntities == 0) {
                    player.sendMessage("§7No hay entidades alrededor.");
                    return true;
                }

                // Ordenar los resultados de mayor a menor cantidad para identificar el problema rápido
                entityCounts.entrySet().stream()
                        .sorted((e1, e2) -> e2.getValue().compareTo(e1.getValue()))
                        .forEach(entry -> {
                            String name = entry.getKey().name().toLowerCase();
                            int count = entry.getValue();

                            // Color rojo si hay demasiadas de un solo tipo (potencial peligro de lag)
                            String color = (count > 50) ? "§c" : "§e";

                            player.sendMessage("§7- " + color + name + "§7: §f" + count);
                        });

                return true;
            }

            case "debugkill": {

                if (!(sender instanceof Player player)) {
                    sender.sendMessage("§cSolo jugadores.");
                    return true;
                }

                if (!sender.hasPermission("qsutils.debug")) {
                    sender.sendMessage("§cNo tienes permiso.");
                    return true;
                }

                if (args.length < 2) {
                    sender.sendMessage("§cUso: /qsutils debugkill <radio> [tipo_entidad]");
                    return true;
                }

                int radius;
                try {
                    radius = Integer.parseInt(args[1]);
                } catch (NumberFormatException e) {
                    sender.sendMessage("§cEl radio debe ser un número entero válido.");
                    return true;
                }

                if (radius <= 0) {
                    sender.sendMessage("§cEl radio debe ser mayor a 0.");
                    return true;
                }

                // Limitar el radio máximo por seguridad para no sobrecargar el servidor
                if (radius > 100) {
                    radius = 100;
                    player.sendMessage("§eRadio limitado a 100 bloques por seguridad.");
                }

                // Comprobar si se especificó un tipo de entidad concreto (Ej: ZOMBIE, DROPPED_ITEM, ARROW)
                org.bukkit.entity.EntityType targetType = null;
                if (args.length >= 3) {
                    try {
                        targetType = org.bukkit.entity.EntityType.valueOf(args[2].toUpperCase());
                    } catch (IllegalArgumentException e) {
                        sender.sendMessage("§cTipo de entidad inválido. Ejemplo: ZOMBIE, ARROW, DROPPED_ITEM");
                        return true;
                    }
                }

                int removedCount = 0;
                final org.bukkit.entity.EntityType finalTargetType = targetType;

                // Iterar sobre las entidades cercanas dentro del radio (Cubo)
                for (org.bukkit.entity.Entity entity : player.getNearbyEntities(radius, radius, radius)) {

                    // SEGURIDAD: Nunca eliminar a otros jugadores
                    if (entity instanceof Player) {
                        continue;
                    }

                    // Si especificamos tipo, filtramos por él. Si no, borramos casi todo.
                    if (finalTargetType != null) {
                        if (entity.getType() == finalTargetType) {
                            entity.remove();
                            removedCount++;
                        }
                    } else {
                        // SEGURIDAD EXTRA si borramos "todo": Evitar borrar tus propios marcos publicitarios por accidente
                        var pdc = entity.getPersistentDataContainer();
                        if (pdc.has(new org.bukkit.NamespacedKey(plugin, "ad_display"), org.bukkit.persistence.PersistentDataType.STRING) ||
                                pdc.has(plugin.getAdManager().getAdButtonKey(), org.bukkit.persistence.PersistentDataType.STRING)) {
                            continue;
                        }

                        entity.remove();
                        removedCount++;
                    }
                }

                if (removedCount > 0) {
                    player.sendMessage("§a¡Purga completada! Se eliminaron §e" + removedCount + " §aentidades en un radio de " + radius + " bloques" +
                            (finalTargetType != null ? " del tipo §b" + finalTargetType.name() : "") + ".");
                } else {
                    player.sendMessage("§7No se encontraron entidades para eliminar en ese rango.");
                }

                return true;
            }
            /*
            case "spawn": {
                if (!(sender instanceof Player player)) {
                    sender.sendMessage("§cSolo jugadores.");
                    return true;
                }

                if (!sender.hasPermission("qsutils.admin")) {
                    sender.sendMessage("§cNo tienes permiso.");
                    return true;
                }

                if (args.length < 2) {
                    sender.sendMessage("§cUso: /qsutils spawn <entidad> [profesión] [nivel] [encantamiento] [nivel_encant]");
                    return true;
                }

                // 1. Validar Tipo de Entidad General
                org.bukkit.entity.EntityType entityType;

                try {
                    entityType = org.bukkit.entity.EntityType.valueOf(args[1].toUpperCase());
                } catch (IllegalArgumentException e) {
                    sender.sendMessage("§cEntidad inválida.");
                    return true;
                }

                Location loc = player.getLocation();
                World world = loc.getWorld();
                if (world == null) return true;

                // Spawnear la entidad base de forma segura
                org.bukkit.entity.Entity entity = world.spawn(loc, entityType.getEntityClass());
                player.sendMessage("§aSe ha generado un(a) §e" + entityType.name());

                // 2. Lógica específica si la entidad elegida es un Aldeano
                if (entity instanceof org.bukkit.entity.Villager villager) {
                    villager.setPersistent(true);

                    // Parámetro de Profesión (Argumento 2)
                    org.bukkit.entity.Villager.Profession profession = org.bukkit.entity.Villager.Profession.NONE;
                    if (args.length >= 3) {
                        try {
                            profession = org.bukkit.entity.Villager.Profession.valueOf(args[2].toUpperCase());
                            villager.setProfession(profession);
                        } catch (IllegalArgumentException e) {
                            player.sendMessage("§cProfesión inválida.");
                        }
                    }

                    // Parámetro de Nivel (Argumento 3)
                    int level = 1;
                    if (args.length >= 4) {
                        try {
                            level = Integer.parseInt(args[3]);
                        } catch (NumberFormatException e) {
                            player.sendMessage("§cEl nivel debe ser un número entero.");
                        }
                    }

                    // Si es agricultor (o cualquier otra profesión) y NO se define nivel, lo hacemos Maestro (5) por defecto
                    int targetLevel = Math.max(1, Math.min(5, level));
                    if (profession != org.bukkit.entity.Villager.Profession.NONE && profession != org.bukkit.entity.Villager.Profession.LIBRARIAN && args.length < 4) {
                        targetLevel = 5;
                    }

                    // Fijamos el nivel visual y la experiencia requerida para ese nivel
                    villager.setVillagerLevel(targetLevel);
                    switch (targetLevel) {
                        case 2 -> villager.setVillagerExperience(15);
                        case 3 -> villager.setVillagerExperience(75);
                        case 4 -> villager.setVillagerExperience(160);
                        case 5 -> villager.setVillagerExperience(260);
                        default -> villager.setVillagerExperience(0);
                    }

                    // Variables finales necesarias para la tarea programada (Scheduler)
                    final org.bukkit.entity.Villager.Profession finalProf = profession;
                    final int finalTargetLevel = targetLevel;

                    // 🔥 TRUCO MAESTRO: Esperamos 1 tick del servidor (0.05s).
                    // Esto permite que el juego genere nativamente las recetas de los niveles superiores.
                    final org.bukkit.entity.Villager finalVillager = villager;
                    Bukkit.getScheduler().runTaskLater(plugin, () -> {
                        if (!finalVillager.isValid()) return; // Seguridad por si matan al aldeano en ese microsegundo

                        // Ahora sí, extraemos las recetas de TODOS los niveles autogenerados por el juego
                        List<org.bukkit.inventory.MerchantRecipe> nativeRecipes = new ArrayList<>(finalVillager.getRecipes());

                        // Ordenamos matemáticamente de Novato a Maestro basándonos en la experiencia que otorga cada receta
                        nativeRecipes.sort((r1, r2) -> Integer.compare(r1.getVillagerExperience(), r2.getVillagerExperience()));

                        // 🔥 CASO AGRICULTOR / GENERAL
                        if (finalProf != org.bukkit.entity.Villager.Profession.NONE && finalProf != org.bukkit.entity.Villager.Profession.LIBRARIAN) {
                            finalVillager.setRecipes(nativeRecipes); // Seteamos el catálogo masivo ordenado
                            player.sendMessage("§a¡" + finalProf.name() + " actualizado con sus tradeos completos de Novato a Maestro!");
                        }

                        // 🔥 CASO LIBRERO: Mantener catálogo + Libro personalizado en Slot 1
                        if (finalProf == org.bukkit.entity.Villager.Profession.LIBRARIAN && args.length >= 5) {
                            try {
                                NamespacedKey key = NamespacedKey.minecraft(args[4].toLowerCase());
                                org.bukkit.enchantments.Enchantment enchant = org.bukkit.enchantments.Enchantment.getByKey(key);

                                if (enchant != null) {
                                    int enchantLevel = 1;
                                    if (args.length >= 6) {
                                        enchantLevel = Integer.parseInt(args[5]);
                                    }

                                    // Crear el libro encantado customizado
                                    ItemStack customBook = new ItemStack(Material.ENCHANTED_BOOK);
                                    org.bukkit.inventory.meta.EnchantmentStorageMeta meta = (org.bukkit.inventory.meta.EnchantmentStorageMeta) customBook.getItemMeta();
                                    if (meta != null) {
                                        meta.addStoredEnchant(enchant, enchantLevel, true);
                                        customBook.setItemMeta(meta);
                                    }

                                    // Crear la receta personalizada con descuento visual
                                    org.bukkit.inventory.MerchantRecipe customTrade = new org.bukkit.inventory.MerchantRecipe(customBook, 999999);
                                    customTrade.addIngredient(new ItemStack(Material.EMERALD, 1));
                                    customTrade.addIngredient(new ItemStack(Material.BOOK, 1));
                                    customTrade.setDemand(-1000);
                                    customTrade.setPriceMultiplier(0.0F);
                                    customTrade.setVillagerExperience(1); // Mantiene coherencia de nivel bajo

                                    // Limpiamos los libros vanilla aleatorios que puedan competir con el tuyo
                                    nativeRecipes.removeIf(recipe -> recipe.getResult().getType() == Material.ENCHANTED_BOOK);

                                    // Lista final armada y ordenada
                                    List<org.bukkit.inventory.MerchantRecipe> finalRecipes = new ArrayList<>();
                                    finalRecipes.add(customTrade); // El tuyo va al principio (Slot 1)
                                    finalRecipes.addAll(nativeRecipes); // El resto del catálogo nativo ordenado

                                    finalVillager.setRecipes(finalRecipes);

                                    finalVillager.setCustomName("§b§lMaestro: §e" + enchant.getKey().getKey());
                                    finalVillager.setCustomNameVisible(true);
                                    player.sendMessage("§a¡Librero configurado! Catálogo completo y ordenado.");
                                } else {
                                    player.sendMessage("§cEncantamiento no encontrado.");
                                }
                            } catch (Exception e) {
                                player.sendMessage("§cError configurando el catálogo del librero.");
                                e.printStackTrace();
                            }
                        }
                    }, 1L); // 1L = 1 tick de delay
                }
                return true;
            }
*/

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

                    // =====================================================
                    // CONFIG
                    // =====================================================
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

                        String title = plugin.getConfig()
                                .getString(basePath + ".embed.title", "");

                        List<String> descList = plugin.getConfig()
                                .getStringList(basePath + ".embed.description");

                        String description = String.join("\n", descList);

                        int color = plugin.getConfig()
                                .getInt(basePath + ".embed.color", 16777215);

                        String footer = plugin.getConfig()
                                .getString(basePath + ".embed.footer", "");

                        String image = plugin.getConfig()
                                .getString(basePath + ".embed.image");

                        String thumbnail = plugin.getConfig()
                                .getString(basePath + ".embed.thumbnail");

                        String author = plugin.getConfig()
                                .getString(basePath + ".embed.author");

                        // =====================================================
                        // PLACEHOLDERAPI
                        // =====================================================
                        if (sender instanceof Player player && papi) {

                            title = PlaceholderAPI.setPlaceholders(player, title);
                            description = PlaceholderAPI.setPlaceholders(player, description);
                            footer = PlaceholderAPI.setPlaceholders(player, footer);

                            if (author != null) {
                                author = PlaceholderAPI.setPlaceholders(player, author);
                            }
                        }

                        // =====================================================
                        // COUNTDOWN PLACEHOLDERS
                        // =====================================================
                        title = applyCountdownPlaceholders(title);
                        description = applyCountdownPlaceholders(description);
                        footer = applyCountdownPlaceholders(footer);

                        if (author != null) {
                            author = applyCountdownPlaceholders(author);
                        }

                        // =====================================================
                        // SEND DISCORD
                        // =====================================================
                        new DiscordWebhook(webhookUrl).sendEmbed(
                                ColorUtil2.strip(title),
                                ColorUtil2.strip(description),
                                color,
                                ColorUtil2.strip(footer),
                                image,
                                thumbnail,
                                author != null
                                        ? ColorUtil2.strip(author)
                                        : null
                        );

                        // =====================================================
                        // SEND MINECRAFT
                        // =====================================================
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
                            ? String.join("\n",
                            plugin.getConfig().getStringList(basePath + ".message"))
                            : plugin.getConfig().getString(basePath + ".message");

                    if (message == null || message.isEmpty()) {
                        sender.sendMessage("§cMensaje no configurado.");
                        return true;
                    }

                    // =====================================================
                    // PLACEHOLDERAPI
                    // =====================================================
                    if (sender instanceof Player player && papi) {
                        message = PlaceholderAPI.setPlaceholders(player, message);
                    }

                    // =====================================================
                    // COUNTDOWN PLACEHOLDERS
                    // =====================================================
                    message = applyCountdownPlaceholders(message);

                    // =====================================================
                    // SEND DISCORD
                    // =====================================================
                    new DiscordWebhook(webhookUrl).sendMessage(
                            ColorUtil2.strip(message)
                    );

                    // =====================================================
                    // SEND MINECRAFT
                    // =====================================================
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
        sender.sendMessage("§8Sistema de utilidades avanzado");
        sender.sendMessage(" ");

        sender.sendMessage("§eComandos generales:");
        sender.sendMessage("§7/qsutils version");

        if (sender.hasPermission("qsutils.discord")) {
            sender.sendMessage("§7/qsutils discord <announce|broadcast>");
        }

        if (sender.hasPermission("qsutils.item")) {
            sender.sendMessage("§7/qsutils item <categoria> <item>");
            sender.sendMessage("§7/qsutils give <player> <cat> <item>");
        }

        if (sender.hasPermission("qsutils.scheduler")) {
            sender.sendMessage("§7/qsutils scheduler reset <task>");
            sender.sendMessage("§7/qsutils scheduler run <task>");
            sender.sendMessage("§7/qsutils scheduler stop <task>");
        }

        if (sender.hasPermission("qsutils.item.save")) {
            sender.sendMessage("§7/qsutils saveitem <id>");
            sender.sendMessage("§7/qsutils replaceitem <id>");
        }

        if (sender.hasPermission("qsutils.item.get")) {
            sender.sendMessage("§7/qsutils getitem <id>");
            sender.sendMessage("§7/qsutils gui");
        }

        if (sender.hasPermission("qsutils.craft")) {
            sender.sendMessage("§7/qsutils craft §8- §fAbre el menú de crafteo");
        }

        if (sender.hasPermission("qsutils.craft.admin")) {
            sender.sendMessage("§7/qsutils craftadmin §8- §fCrea/edita/elimina recetas (menú)");
        }

        if (sender.hasPermission("qsutils.elevator.admin")) {
            sender.sendMessage("§7/qsutils elevator give <id> [jugador] §8- §fEntrega bloques de ascensor");
            sender.sendMessage("§7/qsutils elevator set <id> §8- §fRegistra el bloque que miras");
            sender.sendMessage("§7/qsutils elevator unset [id] §8- §fElimina un bloque registrado");
            sender.sendMessage("§7/qsutils elevator list §8- §fLista items de bloques");
            sender.sendMessage("§7/qsutils elevator blocks §8- §fLista bloques registrados");
        }

        sender.sendMessage("§7/qsutils clearframes §8- §fLimpia y recrea todos los marcos publicitarios.");
        sender.sendMessage("§7/qsutils debugkill <radio> [tipo] §8- §fLimpia entidades bugeadas dentro del servidor.");
        /*sender.sendMessage("§7 /qsutils spawn <entidad> [profesión/opciones] §8- §fcrea entidades ejemplo villager con tradeos y que nivel");

*/




        sender.sendMessage(" ");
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

    private Block getElevatorTargetBlock(Player player) {
        Block target = player.getTargetBlockExact(5);
        if (target == null || target.getType().isAir()) {
            return player.getLocation().getBlock().getRelative(BlockFace.DOWN);
        }
        return target;
    }
    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
        List<String> completions = new ArrayList<>();

        // Validación de seguridad por si no hay argumentos iniciales
        if (args.length == 0) return completions;

        // =====================================================
        // PRIMER ARGUMENTO: Subcomandos principales
        // =====================================================
        if (args.length == 1) {
            if (sender.hasPermission("qsutils.use")) {
                completions.add("version");
                completions.add("discord");
                completions.add("addons");
            }

            if (sender.hasPermission("qsutils.debug")) {
                completions.add("parse");
                completions.add("debug");
            }

            completions.add("clearframes");
            completions.add("streamer");
            completions.add("debugkill");
            completions.add("debugcount");
            completions.add("spawn");

            if (sender.hasPermission("qsutils.item")) completions.add("item");
            if (sender.hasPermission("qsutils.scheduler")) completions.add("scheduler");
            if (sender.hasPermission("qsutils.reload")) completions.add("reload");
            if (sender.hasPermission("qsutils.give")) completions.add("give");

            if (sender.hasPermission("qsutils.item.save")) {
                completions.add("saveitem");
                completions.add("replaceitem");
            }

            if (sender.hasPermission("qsutils.item.get")) {
                completions.add("getitem");
                completions.add("gui");
            }

if (sender.hasPermission("qsutils.craft")) {
                completions.add("craft");
            }
            if (sender.hasPermission("qsutils.craft.admin")) {
                completions.add("craftadmin");
            }
            if (sender.hasPermission("qsutils.elevator.admin")) {
                completions.add("elevator");
            }
        }


        /*
        // =====================================================
        // SUBCOMANDO: SPAWN (Estructurado sin romper el flujo)
        // =====================================================
        else if (args[0].equalsIgnoreCase("spawn")) {
            // Argumento 2: Sugerir TODAS las entidades de Minecraft
            if (args.length == 2) {
                String input = args[1].toUpperCase();
                for (org.bukkit.entity.EntityType type : org.bukkit.entity.EntityType.values()) {
                    if (type.isSpawnable() && type.name().startsWith(input)) {
                        completions.add(type.name().toLowerCase());
                    }
                }
            }
            // Argumento 3: Solo si la entidad anterior fue un "VILLAGER", sugerir profesiones
            else if (args.length == 3 && args[1].equalsIgnoreCase("villager")) {
                String input = args[2].toUpperCase();
                for (org.bukkit.entity.Villager.Profession prof : org.bukkit.entity.Villager.Profession.values()) {
                    if (prof != org.bukkit.entity.Villager.Profession.NONE && prof.name().startsWith(input)) {
                        completions.add(prof.name().toLowerCase());
                    }
                }
            }
            // Argumento 4: Si es un villager, sugerir niveles de profesión (1 al 5)
            else if (args.length == 4 && args[1].equalsIgnoreCase("villager")) {
                completions.addAll(Arrays.asList("1", "2", "3", "4", "5"));
            }
            // Argumento 5: Solo si es un VILLAGER y es un LIBRARIAN, sugerir todos los Encantamientos
            else if (args.length == 5 && args[1].equalsIgnoreCase("villager") && args[2].equalsIgnoreCase("librarian")) {
                String input = args[4].toLowerCase();
                for (org.bukkit.enchantments.Enchantment enchant : org.bukkit.enchantments.Enchantment.values()) {
                    String enchantName = enchant.getKey().getKey();
                    if (enchantName.startsWith(input)) {
                        completions.add(enchantName);
                    }
                }
            }
            // Argumento 6: Sugerir niveles comunes para el encantamiento (1 al 5)
            else if (args.length == 6 && args[1].equalsIgnoreCase("villager") && args[2].equalsIgnoreCase("librarian")) {
                completions.addAll(Arrays.asList("1", "2", "3", "4", "5"));
            }
        }*/

        // =====================================================
        // SUBCOMANDO: STREAMER
        // =====================================================
        else if (args[0].equalsIgnoreCase("streamer")) {
            if (args.length == 2) {
                completions.add("addvote");
                completions.add("resetvotes");
                completions.add("votes");
            }
        }

        // =====================================================
        // SUBCOMANDO: ELEVATOR
        // =====================================================
        else if (args[0].equalsIgnoreCase("elevator")) {
            if (args.length == 2) {
                completions.add("give");
                completions.add("list");
                completions.add("set");
                completions.add("unset");
                completions.add("blocks");
            }
            else if (args.length == 3 && args[1].equalsIgnoreCase("give")) {
                completions.addAll(plugin.getElevatorManager().getGiveIds());
            }
            else if (args.length == 4 && args[1].equalsIgnoreCase("give")) {
                Bukkit.getOnlinePlayers().forEach(p -> completions.add(p.getName()));
            }
            else if (args.length == 3 && args[1].equalsIgnoreCase("unset")) {
                plugin.getElevatorManager().getRegisteredBlocks()
                        .forEach(d -> completions.add(d.id()));
            }
        }

        // =====================================================
        // SUBCOMANDO: DISCORD
        // =====================================================
        else if (args[0].equalsIgnoreCase("discord")) {
            if (args.length == 2) {
                completions.add("announce");
                completions.add("broadcast");
            }
            else if (args.length == 3 && args[1].equalsIgnoreCase("broadcast")) {
                if (plugin.getConfig().isConfigurationSection("discord.broadcasts")) {
                    completions.addAll(
                            plugin.getConfig()
                                    .getConfigurationSection("discord.broadcasts")
                                    .getKeys(false)
                    );
                }
            }
        }

        // =====================================================
        // SUBCOMANDO: ITEM
        // =====================================================
        else if (args[0].equalsIgnoreCase("item")) {
            if (args.length == 2) {
                completions.addAll(plugin.getItemManager().getCategories());
            }
            else if (args.length == 3) {
                String category = args[1].toLowerCase();
                if (plugin.getItemManager().existsCategory(category)) {
                    completions.addAll(plugin.getItemManager().getItems(category));
                    completions.add("all");
                }
            }
        }

        // =====================================================
        // SUBCOMANDOS: DEBUGKILL / DEBUGCOUNT
        // =====================================================
        else if (args[0].equalsIgnoreCase("debugkill") || args[0].equalsIgnoreCase("debugcount")) {
            // Sugerir radios comunes
            if (args.length == 2) {
                completions.addAll(Arrays.asList("5", "10", "20", "50"));
            }
            // Tercer argumento (Solo debugkill): Sugerir EntityTypes
            else if (args.length == 3 && args[0].equalsIgnoreCase("debugkill")) {
                String currentInput = args[2].toUpperCase();
                for (org.bukkit.entity.EntityType type : org.bukkit.entity.EntityType.values()) {
                    if (type.name().startsWith(currentInput) && type != org.bukkit.entity.EntityType.UNKNOWN && type != org.bukkit.entity.EntityType.PLAYER) {
                        completions.add(type.name().toLowerCase());
                    }
                }
            }
        }

        // =====================================================
        // SUBCOMANDO: GIVE
        // =====================================================
        else if (args[0].equalsIgnoreCase("give")) {
            if (args.length == 2) {
                Bukkit.getOnlinePlayers().forEach(p -> completions.add(p.getName()));
            }
            else if (args.length == 3) {
                completions.addAll(plugin.getItemManager().getCategories());
            }
            else if (args.length == 4) {
                String category = args[2];
                if (plugin.getItemManager().existsCategory(category)) {
                    completions.addAll(plugin.getItemManager().getItems(category));
                }
            }
            else if (args.length == 5) {
                completions.addAll(Arrays.asList("1", "5", "16", "32", "64"));
            }
        }

        // =====================================================
        // SUBCOMANDO: SCHEDULER
        // =====================================================
        else if (args[0].equalsIgnoreCase("scheduler")) {
            if (args.length == 2) {
                completions.add("reset");
                completions.add("run");
                completions.add("stop");
            }
            else if (args.length == 3 && (args[1].equalsIgnoreCase("reset") || args[1].equalsIgnoreCase("run") || args[1].equalsIgnoreCase("stop"))) {
                if (plugin.getConfig().isConfigurationSection("scheduler.tasks")) {
                    completions.addAll(
                            plugin.getConfig()
                                    .getConfigurationSection("scheduler.tasks")
                                    .getKeys(false)
                    );
                }
            }
        }

        // =====================================================
        // SUBCOMANDO: RELOAD
        // =====================================================
        else if (args[0].equalsIgnoreCase("reload")) {
            if (args.length == 2) {
                completions.add("config");
                completions.add("items");
                completions.add("scheduler");
                completions.add("all");
            }
        }

        // =====================================================
        // SUBCOMANDOS: ITEM STORAGE
        // =====================================================
        else if (args[0].equalsIgnoreCase("getitem") || args[0].equalsIgnoreCase("replaceitem") || args[0].equalsIgnoreCase("saveitem")) {
            if (args.length == 2) {
                completions.addAll(plugin.getItemStorageManager().getItems());
            }
        }

        // =====================================================
        // FILTRADO Y RETORNO FINAL (¡Ahora se aplica a todo!)
        // =====================================================
        return completions.stream()
                .filter(s -> s.toLowerCase().startsWith(args[args.length - 1].toLowerCase()))
                .distinct()
                .toList();
    }

    private String applyCountdownPlaceholders(String line) {

        if (line == null || line.isEmpty()) {
            return "";
        }

        String prefix = "%qsutils_countdown_";

        int start;

        while ((start = line.indexOf(prefix)) != -1) {

            int end = line.indexOf("%", start + prefix.length());

            if (end == -1) {
                break;
            }

            String key = line.substring(start + prefix.length(), end);

            String value = plugin.getScheduler()
                    .getCountdownFormatted(key);

            if (value == null) {
                value = "0s";
            }

            String placeholder = line.substring(start, end + 1);

            line = line.replace(placeholder, value);
        }

        return line;
    }
}