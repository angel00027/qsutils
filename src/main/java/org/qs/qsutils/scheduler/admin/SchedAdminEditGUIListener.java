package org.qs.qsutils.scheduler.admin;

import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.inventory.ItemStack;
import org.qs.qsutils.Qsutils;
import org.qs.qsutils.util.SchedulerManager;

import java.util.List;

public class SchedAdminEditGUIListener implements Listener {

    private final Qsutils plugin;

    public SchedAdminEditGUIListener(Qsutils plugin) {
        this.plugin = plugin;
    }

    @EventHandler
    public void onClick(InventoryClickEvent e) {
        if (!(e.getView().getTopInventory().getHolder() instanceof SchedAdminEditHolder holder)) return;

        e.setCancelled(true);

        if (!(e.getWhoClicked() instanceof Player player)) return;

        ItemStack item = e.getCurrentItem();
        if (item == null || item.getType() == Material.AIR) return;

        int slot = e.getRawSlot();
        String taskKey = holder.getTaskKey();
        String path = "scheduler.tasks." + taskKey;
        SchedulerManager sched = plugin.getScheduler();

        if (slot == 36) {
            plugin.getSchedAdminGUI().open(player);
            return;
        }

        if (slot == 10) {
            sched.toggleTaskEnabled(taskKey);
            plugin.getSchedAdminEditGUI().open(player, taskKey);
            return;
        }

        if (slot == 11) {
            player.closeInventory();
            plugin.getSchedAdminSessionManager().setSession(
                    player.getUniqueId(),
                    new SchedAdminSession(taskKey, SchedAdminSession.EditField.TASK_TYPE)
            );
            player.sendMessage("§eEscribe el tipo de tarea para §f" + taskKey + "§e:");
            player.sendMessage("§7Tipos: §fONCE, DAILY, WEEKLY, MONTHLY, INTERVAL, COUNTDOWN");
            player.sendMessage("§7Escribe §ccancel §7para cancelar.");
            return;
        }

        if (slot == 12) {
            String type = plugin.getConfig().getString(path + ".type", "");
            if (type.equalsIgnoreCase("ONCE") || type.equalsIgnoreCase("WEEKLY") || type.equalsIgnoreCase("MONTHLY")) {
                player.closeInventory();
                plugin.getSchedAdminSessionManager().setSession(
                        player.getUniqueId(),
                        new SchedAdminSession(taskKey, SchedAdminSession.EditField.TASK_DAY)
                );
                if (type.equalsIgnoreCase("ONCE")) {
                    player.sendMessage("§eEscribe la fecha (YYYY-MM-DD) para §f" + taskKey + "§e:");
                } else if (type.equalsIgnoreCase("WEEKLY")) {
                    player.sendMessage("§eEscribe el dia de la semana para §f" + taskKey + "§e:");
                    player.sendMessage("§7Opciones: MONDAY, TUESDAY, WEDNESDAY, THURSDAY, FRIDAY, SATURDAY, SUNDAY");
                } else {
                    player.sendMessage("§eEscribe el dia del mes (1-31) para §f" + taskKey + "§e:");
                }
                player.sendMessage("§7Escribe §ccancel §7para cancelar.");
            } else if (type.equalsIgnoreCase("INTERVAL")) {
                player.closeInventory();
                plugin.getSchedAdminSessionManager().setSession(
                        player.getUniqueId(),
                        new SchedAdminSession(taskKey, SchedAdminSession.EditField.TASK_EVERY)
                );
                player.sendMessage("§eEscribe el intervalo para §f" + taskKey + "§e:");
                player.sendMessage("§7Formato: §f30s, 5m, 2h, 1d");
                player.sendMessage("§7Escribe §ccancel §7para cancelar.");
            } else if (type.equalsIgnoreCase("COUNTDOWN")) {
                player.closeInventory();
                plugin.getSchedAdminSessionManager().setSession(
                        player.getUniqueId(),
                        new SchedAdminSession(taskKey, SchedAdminSession.EditField.TASK_DURATION)
                );
                player.sendMessage("§eEscribe la duracion del countdown para §f" + taskKey + "§e:");
                player.sendMessage("§7Formato: §f10m, 1h, 2h, 3h");
                player.sendMessage("§7Escribe §ccancel §7para cancelar.");
            }
            return;
        }

        if (slot == 13) {
            player.closeInventory();
            plugin.getSchedAdminSessionManager().setSession(
                    player.getUniqueId(),
                    new SchedAdminSession(taskKey, SchedAdminSession.EditField.TASK_TIME)
            );
            player.sendMessage("§eEscribe la hora (HH:mm:ss) para §f" + taskKey + "§e:");
            player.sendMessage("§7Ejemplo: §f18:00:00");
            player.sendMessage("§7Escribe §ccancel §7para cancelar.");
            return;
        }

        if (slot == 14) {
            player.closeInventory();
            plugin.getSchedAdminSessionManager().setSession(
                    player.getUniqueId(),
                    new SchedAdminSession(taskKey, SchedAdminSession.EditField.ANNOUNCE_AT_ADD)
            );
            player.sendMessage("§eEscribe un tiempo de anuncio para §f" + taskKey + "§e:");
            player.sendMessage("§7Formato: §f4m, 3m, 2m, 1m");
            player.sendMessage("§7Escribe §ccancel §7para cancelar.");
            return;
        }

        if (slot == 19) {
            String type = plugin.getConfig().getString(path + ".type", "");
            String actionsPath = type.equalsIgnoreCase("COUNTDOWN") ? path + ".start-actions" : path + ".actions";

            List<String> actions = plugin.getConfig().getStringList(actionsPath);
            if (actions.isEmpty()) {
                player.sendMessage("§cNo hay acciones configuradas.");
                return;
            }
            player.closeInventory();
            player.sendMessage("§eAcciones de §f" + taskKey + "§e:");
            for (int i = 0; i < actions.size(); i++) {
                String shortAction = actions.get(i).length() > 60
                        ? actions.get(i).substring(0, 60) + "..." : actions.get(i);
                player.sendMessage("§7" + (i + 1) + ". §f" + shortAction);
            }
            plugin.getSchedAdminSessionManager().setSession(
                    player.getUniqueId(),
                    new SchedAdminSession(taskKey, SchedAdminSession.EditField.ACTIONS_REMOVE)
            );
            player.sendMessage("§eEscribe el numero de la accion a eliminar:");
            player.sendMessage("§7Escribe §ccancel §7para cancelar.");
            return;
        }

        if (slot == 18) {
            player.closeInventory();
            String type = plugin.getConfig().getString(path + ".type", "");
            String listKey = type.equalsIgnoreCase("COUNTDOWN") ? "start-actions" : "actions";
            plugin.getSchedAdminSessionManager().setSession(
                    player.getUniqueId(),
                    SchedAdminSession.wizard(taskKey, listKey)
            );
            org.qs.qsutils.util.ActionTypeHelper.sendMenu(player);
            return;
        }

        if (slot == 20) {
            player.closeInventory();
            plugin.getSchedAdminSessionManager().setSession(
                    player.getUniqueId(),
                    SchedAdminSession.wizard(taskKey, "start-actions")
            );
            org.qs.qsutils.util.ActionTypeHelper.sendMenu(player);
            return;
        }

        if (slot == 21) {
            player.closeInventory();
            plugin.getSchedAdminSessionManager().setSession(
                    player.getUniqueId(),
                    SchedAdminSession.wizard(taskKey, "announce-actions")
            );
            org.qs.qsutils.util.ActionTypeHelper.sendMenu(player);
            return;
        }

        if (slot == 22) {
            player.closeInventory();
            plugin.getSchedAdminSessionManager().setSession(
                    player.getUniqueId(),
                    SchedAdminSession.wizard(taskKey, "end-actions")
            );
            org.qs.qsutils.util.ActionTypeHelper.sendMenu(player);
            return;
        }

        if (slot == 27) {
            sched.runTaskNow(taskKey);
            player.sendMessage("§aTarea §e" + taskKey + " §aejecutada manualmente.");
            return;
        }

        if (slot == 28) {
            sched.reload();
            plugin.getSchedAdminEditGUI().open(player, taskKey);
            player.sendMessage("§aScheduler recargado.");
            return;
        }

        if (slot == 29) {
            sched.resetTask(taskKey);
            plugin.getSchedAdminEditGUI().open(player, taskKey);
            player.sendMessage("§eDatos de §f" + taskKey + " §ereseteados.");
            return;
        }

        if (slot == 44) {
            sched.deleteTask(taskKey);
            plugin.getSchedAdminGUI().open(player);
            player.sendMessage("§aTarea §e" + taskKey + " §aeliminada.");
        }
    }
}
