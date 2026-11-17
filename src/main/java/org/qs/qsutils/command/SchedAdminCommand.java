package org.qs.qsutils.command;

import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.entity.Player;
import org.qs.qsutils.Qsutils;
import org.qs.qsutils.util.SchedulerManager;

import java.util.List;

public class SchedAdminCommand implements CommandExecutor {

    private final Qsutils plugin;

    public SchedAdminCommand(Qsutils plugin) {
        this.plugin = plugin;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {

        if (!sender.hasPermission("qsutils.scheduler")) {
            sender.sendMessage("§cNo tienes permisos para esto.");
            return true;
        }

        if (args.length == 0) {
            sendHelp(sender);
            return true;
        }

        SchedulerManager sched = plugin.getScheduler();

        switch (args[0].toLowerCase()) {

            case "menu", "gui" -> {
                if (!(sender instanceof Player player)) {
                    sender.sendMessage("§cSolo jugadores pueden usar este comando.");
                    return true;
                }
                plugin.getSchedAdminGUI().open(player);
                return true;
            }

            case "list" -> {
                ConfigurationSection section = plugin.getConfig().getConfigurationSection("scheduler.tasks");
                if (section == null || section.getKeys(false).isEmpty()) {
                    sender.sendMessage("§cNo hay tareas configuradas.");
                    return true;
                }
                sender.sendMessage("§6§l===== SCHEDULER TASKS =====");
                for (String key : section.getKeys(false)) {
                    String path = "scheduler.tasks." + key;
                    String type = plugin.getConfig().getString(path + ".type", "?");
                    boolean enabled = plugin.getConfig().getBoolean(path + ".enabled", false);
                    String status = enabled ? "§aON" : "§cOFF";
                    sender.sendMessage("§e" + key + " §7| §f" + type + " §7| " + status);
                }
                sender.sendMessage("§6§l==========================");
                return true;
            }

            case "create" -> {
                if (args.length < 3) {
                    sender.sendMessage("§cUso: /schedadmin create <nombre> <tipo>");
                    sender.sendMessage("§7Tipos: ONCE, DAILY, WEEKLY, MONTHLY, INTERVAL, COUNTDOWN");
                    return true;
                }
                String name = args[1];
                String type = args[2].toUpperCase();
                if (!List.of("ONCE", "DAILY", "WEEKLY", "MONTHLY", "INTERVAL", "COUNTDOWN").contains(type)) {
                    sender.sendMessage("§cTipo invalido.");
                    return true;
                }
                sched.createTask(name, type);
                sender.sendMessage("§aTarea §e" + name + " §acreada (tipo: §f" + type + "§a).");
                return true;
            }

            case "delete" -> {
                if (args.length < 2) {
                    sender.sendMessage("§cUso: /schedadmin delete <nombre>");
                    return true;
                }
                sched.deleteTask(args[1]);
                sender.sendMessage("§aTarea §e" + args[1] + " §aeliminada.");
                return true;
            }

            case "toggle" -> {
                if (args.length < 2) {
                    sender.sendMessage("§cUso: /schedadmin toggle <nombre>");
                    return true;
                }
                sched.toggleTaskEnabled(args[1]);
                boolean enabled = plugin.getConfig().getBoolean("scheduler.tasks." + args[1] + ".enabled", false);
                sender.sendMessage("§aTarea §e" + args[1] + " §a" + (enabled ? "§aactivada" : "§cdesactivada") + "§a.");
                return true;
            }

            case "run" -> {
                if (args.length < 2) {
                    sender.sendMessage("§cUso: /schedadmin run <nombre>");
                    return true;
                }
                boolean success = sched.runTaskNow(args[1]);
                if (success) {
                    sender.sendMessage("§aTarea §e" + args[1] + " §aejecutada.");
                } else {
                    sender.sendMessage("§cLa tarea no existe.");
                }
                return true;
            }

            case "stop" -> {
                if (args.length < 2) {
                    sender.sendMessage("§cUso: /schedadmin stop <nombre>");
                    return true;
                }
                boolean success = sched.stopTask(args[1]);
                if (success) {
                    sender.sendMessage("§eTarea §f" + args[1] + " §edetenida.");
                } else {
                    sender.sendMessage("§cLa tarea no existe.");
                }
                return true;
            }

            case "reset" -> {
                if (args.length < 2) {
                    sender.sendMessage("§cUso: /schedadmin reset <nombre>");
                    return true;
                }
                sched.resetTask(args[1]);
                sender.sendMessage("§eDatos de §f" + args[1] + " §ereseteados.");
                return true;
            }

            case "reload" -> {
                sched.reload();
                sender.sendMessage("§aScheduler recargado correctamente.");
                return true;
            }
        }

        sendHelp(sender);
        return true;
    }

    private void sendHelp(CommandSender sender) {
        sender.sendMessage(" ");
        sender.sendMessage("§6§lScheduler Admin §7- Panel de administracion de tareas");
        sender.sendMessage(" ");
        sender.sendMessage("§e/schedadmin menu §7→ Abrir menu visual");
        sender.sendMessage("§e/schedadmin list §7→ Ver todas las tareas");
        sender.sendMessage("§e/schedadmin create <nombre> <tipo> §7→ Crear tarea");
        sender.sendMessage("§e/schedadmin delete <nombre> §7→ Eliminar tarea");
        sender.sendMessage("§e/schedadmin toggle <nombre> §7→ Activar/desactivar");
        sender.sendMessage("§e/schedadmin run <nombre> §7→ Ejecutar ahora");
        sender.sendMessage("§e/schedadmin stop <nombre> §7→ Detener tarea");
        sender.sendMessage("§e/schedadmin reset <nombre> §7→ Resetear datos");
        sender.sendMessage("§e/schedadmin reload §7→ Recargar scheduler");
        sender.sendMessage(" ");
    }
}
