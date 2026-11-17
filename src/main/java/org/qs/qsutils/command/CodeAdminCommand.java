package org.qs.qsutils.command;

import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.qs.qsutils.Qsutils;
import org.qs.qsutils.codes.EventCodeData;
import org.qs.qsutils.codes.EventCodeManager;

public class CodeAdminCommand implements CommandExecutor {

    private final Qsutils plugin;

    public CodeAdminCommand(Qsutils plugin) {
        this.plugin = plugin;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {

        if (!sender.hasPermission("qsutils.code.admin")) {
            sender.sendMessage("§cNo tienes permisos para esto.");
            return true;
        }

        if (args.length == 0) {
            sendHelp(sender);
            return true;
        }

        EventCodeManager manager = plugin.getEventCodeManager();

        switch (args[0].toLowerCase()) {

            case "menu", "gui" -> {
                if (!(sender instanceof Player player)) {
                    sender.sendMessage("§cSolo jugadores pueden usar este comando.");
                    return true;
                }
                plugin.getCodeAdminGUI().open(player);
                return true;
            }

            case "list" -> {
                if (manager.getEvents().isEmpty()) {
                    sender.sendMessage("§cNo hay eventos configurados.");
                    return true;
                }
                sender.sendMessage("§6§l===== EVENTOS =====");
                for (EventCodeData event : manager.getEvents()) {
                    String type = event.isReusable() ? "§aReutilizable" : "§cPrivado";
                    String maxUses = event.getMaxUses() < 0 ? "Ilimitado" : String.valueOf(event.getMaxUses());
                    String estado = event.isEnabled() ? "§aHabilitado" : "§cDeshabilitado";
                    sender.sendMessage("§e" + event.getEventName()
                            + " §7| " + estado
                            + " §7| " + type
                            + " §7| Usos: §f" + maxUses
                            + " §7| Peso: §f" + event.getWeight()
                            + " §7| Codigos: §f" + event.getCodes().size()
                            + " §7| Acciones: §f" + event.getActions().size());
                }
                sender.sendMessage("§6§l====================");
                return true;
            }

            case "create" -> {
                if (args.length < 2) {
                    sender.sendMessage("§cUso: /codeadmin create <nombre>");
                    return true;
                }
                String eventName = args[1];
                if (manager.getEvent(eventName) != null) {
                    sender.sendMessage("§cYa existe un evento con ese nombre.");
                    return true;
                }
                manager.createEvent(eventName);
                sender.sendMessage("§aEvento §e" + eventName + " §acreado.");
                return true;
            }

            case "delete" -> {
                if (args.length < 2) {
                    sender.sendMessage("§cUso: /codeadmin delete <nombre>");
                    return true;
                }
                String eventName = args[1];
                if (manager.getEvent(eventName) == null) {
                    sender.sendMessage("§cEl evento no existe.");
                    return true;
                }
                manager.removeEvent(eventName);
                sender.sendMessage("§aEvento §e" + eventName + " §aeliminado.");
                return true;
            }

            case "setreusable" -> {
                if (args.length < 3) {
                    sender.sendMessage("§cUso: /codeadmin setreusable <evento> <true|false>");
                    return true;
                }
                String eventName = args[1];
                if (manager.getEvent(eventName) == null) {
                    sender.sendMessage("§cEl evento no existe.");
                    return true;
                }
                boolean value = Boolean.parseBoolean(args[2]);
                manager.setEventReusable(eventName, value);
                sender.sendMessage("§aReutilizable de §e" + eventName + " §aseteado a §f" + value);
                return true;
            }

            case "setmaxuses" -> {
                if (args.length < 3) {
                    sender.sendMessage("§cUso: /codeadmin setmaxuses <evento> <cantidad|-1>");
                    return true;
                }
                String eventName = args[1];
                if (manager.getEvent(eventName) == null) {
                    sender.sendMessage("§cEl evento no existe.");
                    return true;
                }
                int maxUses;
                try {
                    maxUses = Integer.parseInt(args[2]);
                } catch (NumberFormatException e) {
                    sender.sendMessage("§cDebes escribir un numero valido.");
                    return true;
                }
                manager.setEventMaxUses(eventName, maxUses);
                String display = maxUses < 0 ? "Ilimitado" : String.valueOf(maxUses);
                sender.sendMessage("§aUsos maximos de §e" + eventName + " §aseteados a §f" + display);
                return true;
            }

            case "setweight" -> {
                if (args.length < 3) {
                    sender.sendMessage("§cUso: /codeadmin setweight <evento> <peso>");
                    return true;
                }
                String eventName = args[1];
                if (manager.getEvent(eventName) == null) {
                    sender.sendMessage("§cEl evento no existe.");
                    return true;
                }
                int weight;
                try {
                    weight = Integer.parseInt(args[2]);
                } catch (NumberFormatException e) {
                    sender.sendMessage("§cDebes escribir un numero valido.");
                    return true;
                }
                if (weight < 1) {
                    sender.sendMessage("§cEl peso minimo es 1.");
                    return true;
                }
                manager.setEventWeight(eventName, weight);
                sender.sendMessage("§aPeso de §e" + eventName + " §aseteado a §f" + weight);
                return true;
            }

            case "setincludeinall" -> {
                if (args.length < 3) {
                    sender.sendMessage("§cUso: /codeadmin setincludeinall <evento> <true|false>");
                    return true;
                }
                String eventName = args[1];
                if (manager.getEvent(eventName) == null) {
                    sender.sendMessage("§cEl evento no existe.");
                    return true;
                }
                boolean value = Boolean.parseBoolean(args[2]);
                manager.setEventIncludeInAll(eventName, value);
                sender.sendMessage("§aInclude-in-all de §e" + eventName + " §aseteado a §f" + value);
                return true;
            }

            case "addaction" -> {
                if (args.length < 3) {
                    sender.sendMessage("§cUso: /codeadmin addaction <evento> <[TIPO] contenido>");
                    return true;
                }
                String eventName = args[1];
                if (manager.getEvent(eventName) == null) {
                    sender.sendMessage("§cEl evento no existe.");
                    return true;
                }
                String action = String.join(" ", java.util.Arrays.copyOfRange(args, 2, args.length));
                if (!action.startsWith("[")) {
                    sender.sendMessage("§cLa accion debe empezar con [TIPO]. Ejemplo: [MESSAGE] Hola");
                    return true;
                }
                manager.addAction(eventName, action);
                sender.sendMessage("§aAccion agregada a §e" + eventName + "§a: §f" + action);
                return true;
            }

            case "addcode" -> {
                if (args.length < 3) {
                    sender.sendMessage("§cUso: /codeadmin addcode <evento> <codigo>");
                    return true;
                }
                String eventName = args[1];
                EventCodeData event = manager.getEvent(eventName);
                if (event == null) {
                    sender.sendMessage("§cEl evento no existe.");
                    return true;
                }
                String code = args[2].toUpperCase();
                event.getCodes().add(code);
                manager.saveEvent(eventName);
                sender.sendMessage("§aCodigo §f" + code + " §aagregado a §e" + eventName);
                return true;
            }

            case "resetplayer" -> {
                if (args.length < 2) {
                    sender.sendMessage("§cUso: /codeadmin resetplayer <jugador> [evento]");
                    return true;
                }
                String targetName = args[1];
                if (args.length >= 3) {
                    String eventName = args[2];
                    if (manager.getEvent(eventName) == null) {
                        sender.sendMessage("§cEl evento no existe.");
                        return true;
                    }
                    manager.adminRemovePlayerCodesByEvent(targetName, eventName);
                    sender.sendMessage("§aLos codigos de §e" + targetName + " §7en evento §f" + eventName + " §ahan sido eliminados.");
                } else {
                    manager.adminRemoveAllPlayerCodes(targetName);
                    sender.sendMessage("§aTodos los codigos de §e" + targetName + " §ahan sido eliminados.");
                }
                return true;
            }

            case "resetevent" -> {
                if (args.length < 2) {
                    sender.sendMessage("§cUso: /codeadmin resetevent <evento>");
                    return true;
                }
                String eventName = args[1];
                if (manager.getEvent(eventName) == null) {
                    sender.sendMessage("§cEl evento no existe.");
                    return true;
                }
                manager.adminRemoveCodesByEvent(eventName);
                sender.sendMessage("§aTodos los codigos del evento §e" + eventName + " §ahan sido eliminados.");
                return true;
            }

            case "resetall" -> {
                sender.sendMessage("§eEliminando todos los codigos del servidor...");
                manager.adminRemoveAllServerCodes();
                sender.sendMessage("§aTodos los codigos del servidor han sido eliminados.");
                return true;
            }

            case "setenabled" -> {
                if (args.length < 3) {
                    sender.sendMessage("§cUso: /admincode setenabled <evento> <true|false>");
                    return true;
                }
                String eventName = args[1];
                if (manager.getEvent(eventName) == null) {
                    sender.sendMessage("§cEl evento no existe.");
                    return true;
                }
                boolean value = Boolean.parseBoolean(args[2]);
                manager.setEventEnabled(eventName, value);
                sender.sendMessage("§aEvento §e" + eventName + " §a" + (value ? "HABILITADO" : "DESHABILITADO"));
                return true;
            }

            case "reload" -> {
                manager.reload();
                sender.sendMessage("§aEventos recargados correctamente.");
                return true;
            }
        }

        sendHelp(sender);
        return true;
    }

    private void sendHelp(CommandSender sender) {
        sender.sendMessage(" ");
        sender.sendMessage("§6§lCode Admin §7- Panel de administracion de codigos");
        sender.sendMessage(" ");
        sender.sendMessage("§e/admincode menu §7→ Abrir menu visual");
        sender.sendMessage("§e/admincode list §7→ Ver todos los eventos");
        sender.sendMessage("§e/admincode create <nombre> §7→ Crear evento");
        sender.sendMessage("§e/admincode delete <nombre> §7→ Eliminar evento");
        sender.sendMessage("§e/admincode setreusable <evento> <true|false>");
        sender.sendMessage("§e/admincode setmaxuses <evento> <cantidad|-1>");
        sender.sendMessage("§e/admincode setweight <evento> <peso>");
        sender.sendMessage("§e/admincode setincludeinall <evento> <true|false>");
        sender.sendMessage("§e/admincode setenabled <evento> <true|false> §7→ Habilitar/deshabilitar evento");
        sender.sendMessage("§e/admincode addaction <evento> <[TIPO] contenido>");
        sender.sendMessage("§e/admincode addcode <evento> <codigo>");
        sender.sendMessage(" ");
        sender.sendMessage("§c┌───────── RESET CODIGOS ─────────");
        sender.sendMessage("§c│ §f/admincode resetplayer <jugador> §7→ Borrar todos los codigos de un jugador");
        sender.sendMessage("§c│ §f/admincode resetplayer <jugador> <evento> §7→ Borrar los codigos de un jugador en un evento");
        sender.sendMessage("§c│ §f/admincode resetevent <evento> §7→ Borrar todos los codigos de un evento");
        sender.sendMessage("§c│ §f/admincode resetall §7→ Borrar TODOS los codigos del servidor");
        sender.sendMessage("§c└─────────────────────────────────");
        sender.sendMessage("§e/admincode reload §7→ Recargar eventos");
        sender.sendMessage(" ");
    }
}
