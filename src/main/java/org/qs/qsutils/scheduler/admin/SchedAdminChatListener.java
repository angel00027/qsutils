package org.qs.qsutils.scheduler.admin;

import org.bukkit.Bukkit;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.AsyncPlayerChatEvent;
import org.qs.qsutils.Qsutils;
import org.qs.qsutils.util.ActionTypeHelper;

import java.util.List;

public class SchedAdminChatListener implements Listener {

    private static final List<String> TASK_TYPES =
            List.of("ONCE", "DAILY", "WEEKLY", "MONTHLY", "INTERVAL", "COUNTDOWN");

    private static final List<String> DAY_NAMES =
            List.of("MONDAY", "TUESDAY", "WEDNESDAY", "THURSDAY", "FRIDAY", "SATURDAY", "SUNDAY");

    private final Qsutils plugin;

    public SchedAdminChatListener(Qsutils plugin) {
        this.plugin = plugin;
    }

    @EventHandler
    public void onChat(AsyncPlayerChatEvent event) {
        var player = event.getPlayer();

        if (!plugin.getSchedAdminSessionManager().hasSession(player.getUniqueId())) return;

        event.setCancelled(true);

        SchedAdminSession session = plugin.getSchedAdminSessionManager().getSession(player.getUniqueId());
        String message = event.getMessage().trim();

        if (message.equalsIgnoreCase("cancel")) {
            plugin.getSchedAdminSessionManager().removeSession(player.getUniqueId());
            player.sendMessage("§cEdicion cancelada.");
            return;
        }

        switch (session.getField()) {

            case NEW_TASK_NAME -> {
                if (message.isEmpty() || message.length() < 2) {
                    player.sendMessage("§cEl nombre debe tener al menos 2 caracteres.");
                    return;
                }
                if (plugin.getConfig().isConfigurationSection("scheduler.tasks." + message)) {
                    player.sendMessage("§cYa existe una tarea con ese nombre.");
                    return;
                }
                String taskName = message;
                plugin.getSchedAdminSessionManager().setSession(
                        player.getUniqueId(),
                        new SchedAdminSession(taskName, SchedAdminSession.EditField.NEW_TASK_TYPE)
                );
                player.sendMessage("§eAhora escribe el tipo de tarea para §f" + taskName + "§e:");
                player.sendMessage("§7Tipos: §fONCE, DAILY, WEEKLY, MONTHLY, INTERVAL, COUNTDOWN");
            }

            case NEW_TASK_TYPE -> {
                String taskKey = session.getTaskKey();
                String type = message.toUpperCase();
                if (!TASK_TYPES.contains(type)) {
                    player.sendMessage("§cTipo invalido. Usa: ONCE, DAILY, WEEKLY, MONTHLY, INTERVAL, COUNTDOWN");
                    return;
                }
                String finalType = type;
                Bukkit.getScheduler().runTask(plugin, () -> {
                    plugin.getScheduler().createTask(taskKey, finalType);
                    plugin.getSchedAdminEditGUI().open(player, taskKey);
                    player.sendMessage("§aTarea §e" + taskKey + " §acreada (tipo: §f" + finalType + "§a).");
                });
                plugin.getSchedAdminSessionManager().removeSession(player.getUniqueId());
            }

            case TASK_TYPE -> {
                String taskKey = session.getTaskKey();
                String type = message.toUpperCase();
                if (!TASK_TYPES.contains(type)) {
                    player.sendMessage("§cTipo invalido. Usa: ONCE, DAILY, WEEKLY, MONTHLY, INTERVAL, COUNTDOWN");
                    return;
                }
                String finalType = type;
                Bukkit.getScheduler().runTask(plugin, () -> {
                    plugin.getScheduler().setTaskType(taskKey, finalType);
                    plugin.getSchedAdminEditGUI().open(player, taskKey);
                    player.sendMessage("§aTipo de §f" + taskKey + " §acambiado a §f" + finalType);
                });
                plugin.getSchedAdminSessionManager().removeSession(player.getUniqueId());
            }

            case TASK_TIME -> {
                String taskKey = session.getTaskKey();
                String finalTime = message;
                Bukkit.getScheduler().runTask(plugin, () -> {
                    if (!plugin.getScheduler().setTaskField(taskKey, "time", finalTime)) {
                        player.sendMessage("§cHora invalida. Usa HH:mm o HH:mm:ss (ej: 18:00)");
                        return;
                    }
                    plugin.getSchedAdminEditGUI().open(player, taskKey);
                    player.sendMessage("§aHora de §f" + taskKey + " §acambiada a §f" + finalTime);
                });
                plugin.getSchedAdminSessionManager().removeSession(player.getUniqueId());
            }

            case TASK_DAY -> {
                String taskKey = session.getTaskKey();
                String type = plugin.getConfig().getString("scheduler.tasks." + taskKey + ".type", "");
                String finalValue = message;
                String field = type.equalsIgnoreCase("ONCE") ? "date" : "day";
                Bukkit.getScheduler().runTask(plugin, () -> {
                    if (!plugin.getScheduler().setTaskField(taskKey, field, finalValue)) {
                        if (field.equals("date")) {
                            player.sendMessage("§cFecha invalida. Usa YYYY-MM-DD (ej: 2026-12-31)");
                        } else if (type.equalsIgnoreCase("MONTHLY")) {
                            player.sendMessage("§cDia invalido. Debe ser un numero entre 1 y 31.");
                        } else {
                            player.sendMessage("§cDia invalido. Usa: MONDAY, TUESDAY, WEDNESDAY, THURSDAY, FRIDAY, SATURDAY, SUNDAY");
                        }
                        return;
                    }
                    plugin.getSchedAdminEditGUI().open(player, taskKey);
                    player.sendMessage("§aDia de §f" + taskKey + " §acambiado a §f" + finalValue);
                });
                plugin.getSchedAdminSessionManager().removeSession(player.getUniqueId());
            }

            case TASK_DATE -> {
                String taskKey = session.getTaskKey();
                String finalDate = message;
                Bukkit.getScheduler().runTask(plugin, () -> {
                    if (!plugin.getScheduler().setTaskField(taskKey, "date", finalDate)) {
                        player.sendMessage("§cFecha invalida. Usa YYYY-MM-DD (ej: 2026-12-31)");
                        return;
                    }
                    plugin.getSchedAdminEditGUI().open(player, taskKey);
                    player.sendMessage("§aFecha de §f" + taskKey + " §acambiada a §f" + finalDate);
                });
                plugin.getSchedAdminSessionManager().removeSession(player.getUniqueId());
            }

            case TASK_DURATION -> {
                String taskKey = session.getTaskKey();
                String finalDuration = message;
                Bukkit.getScheduler().runTask(plugin, () -> {
                    if (!plugin.getScheduler().setTaskField(taskKey, "duration", finalDuration)) {
                        player.sendMessage("§cDuracion invalida. Usa: 30s, 10m, 1h, 2d");
                        return;
                    }
                    plugin.getSchedAdminEditGUI().open(player, taskKey);
                    player.sendMessage("§aDuracion de §f" + taskKey + " §acambiada a §f" + finalDuration);
                });
                plugin.getSchedAdminSessionManager().removeSession(player.getUniqueId());
            }

            case TASK_EVERY -> {
                String taskKey = session.getTaskKey();
                String finalEvery = message;
                Bukkit.getScheduler().runTask(plugin, () -> {
                    if (!plugin.getScheduler().setTaskField(taskKey, "every", finalEvery)) {
                        player.sendMessage("§cIntervalo invalido. Usa: 30s, 5m, 2h, 1d");
                        return;
                    }
                    plugin.getSchedAdminEditGUI().open(player, taskKey);
                    player.sendMessage("§aIntervalo de §f" + taskKey + " §acambiado a §f" + finalEvery);
                });
                plugin.getSchedAdminSessionManager().removeSession(player.getUniqueId());
            }

            case TASK_RUN_ON_START -> {
                String taskKey = session.getTaskKey();
                String value = message.toLowerCase();
                if (!value.equals("true") && !value.equals("false")) {
                    player.sendMessage("§cEscribe true o false.");
                    return;
                }
                boolean bool = Boolean.parseBoolean(value);
                Bukkit.getScheduler().runTask(plugin, () -> {
                    plugin.getScheduler().setTaskField(taskKey, "run-on-start", String.valueOf(bool));
                    plugin.getSchedAdminEditGUI().open(player, taskKey);
                    player.sendMessage("§aRun-on-start de §f" + taskKey + " §acambiado a §f" + bool);
                });
                plugin.getSchedAdminSessionManager().removeSession(player.getUniqueId());
            }

            case ACTION_CHOOSE_TYPE -> {
                String type = ActionTypeHelper.resolve(message);
                if (type == null) {
                    player.sendMessage("§cTipo invalido. Escribe el numero o el nombre de un tipo.");
                    return;
                }
                String taskKey = session.getTaskKey();
                String listKey = session.getActionListKey();
                plugin.getSchedAdminSessionManager().setSession(
                        player.getUniqueId(),
                        SchedAdminSession.actionContent(taskKey, listKey, type)
                );
                player.sendMessage("§eEscribe el contenido de la accion §f" + type + "§e:");
                player.sendMessage("§7" + ActionTypeHelper.contentHint(type));
                player.sendMessage("§7Escribe §ccancel §7para cancelar.");
            }

            case ACTION_CONTENT -> {
                String taskKey = session.getTaskKey();
                String listKey = session.getActionListKey();
                String type = session.getPendingType();
                String finalAction = ActionTypeHelper.format(type, message);
                Bukkit.getScheduler().runTask(plugin, () -> {
                    plugin.getScheduler().addAction(taskKey, listKey, finalAction);
                    plugin.getSchedAdminEditGUI().open(player, taskKey);
                    player.sendMessage("§aAccion agregada: §f" + finalAction);
                });
                plugin.getSchedAdminSessionManager().removeSession(player.getUniqueId());
            }

            case ACTIONS_REMOVE -> {
                int index;
                try {
                    index = Integer.parseInt(message);
                } catch (NumberFormatException e) {
                    player.sendMessage("§cDebes escribir un numero valido.");
                    return;
                }
                String taskKey = session.getTaskKey();
                String type = plugin.getConfig().getString("scheduler.tasks." + taskKey + ".type", "");
                String actionsKey = type.equalsIgnoreCase("COUNTDOWN") ? "start-actions" : "actions";
                List<String> actions = plugin.getConfig().getStringList("scheduler.tasks." + taskKey + "." + actionsKey);
                if (index < 1 || index > actions.size()) {
                    player.sendMessage("§cNumero fuera de rango. Rango: 1-" + actions.size());
                    return;
                }
                int finalIndex = index;
                Bukkit.getScheduler().runTask(plugin, () -> {
                    plugin.getScheduler().removeAction(taskKey, actionsKey, finalIndex - 1);
                    plugin.getSchedAdminEditGUI().open(player, taskKey);
                    player.sendMessage("§aAccion #" + finalIndex + " eliminada.");
                });
                plugin.getSchedAdminSessionManager().removeSession(player.getUniqueId());
            }

            case START_ACTIONS_REMOVE -> {
                String taskKey = session.getTaskKey();
                removeByIndex(player, taskKey, "start-actions", message);
            }

            case ANNOUNCE_ACTIONS_REMOVE -> {
                String taskKey = session.getTaskKey();
                removeByIndex(player, taskKey, "announce-actions", message);
            }

            case END_ACTIONS_REMOVE -> {
                String taskKey = session.getTaskKey();
                removeByIndex(player, taskKey, "end-actions", message);
            }

            case ANNOUNCE_AT_ADD -> {
                String taskKey = session.getTaskKey();
                String finalValue = message;
                Bukkit.getScheduler().runTask(plugin, () -> {
                    if (plugin.getScheduler().parseTimeToSeconds(finalValue) <= 0) {
                        player.sendMessage("§cTiempo invalido. Usa: 30s, 5m, 1h");
                        return;
                    }
                    plugin.getScheduler().addAnnounceAt(taskKey, finalValue);
                    plugin.getSchedAdminEditGUI().open(player, taskKey);
                    player.sendMessage("§aTiempo de anuncio agregado: §f" + finalValue);
                });
                plugin.getSchedAdminSessionManager().removeSession(player.getUniqueId());
            }

            case ANNOUNCE_AT_REMOVE -> {
                int index;
                try {
                    index = Integer.parseInt(message);
                } catch (NumberFormatException e) {
                    player.sendMessage("§cDebes escribir un numero valido.");
                    return;
                }
                String taskKey = session.getTaskKey();
                List<String> times = plugin.getConfig().getStringList("scheduler.tasks." + taskKey + ".announce-at");
                if (index < 1 || index > times.size()) {
                    player.sendMessage("§cNumero fuera de rango. Rango: 1-" + times.size());
                    return;
                }
                int finalIndex = index;
                Bukkit.getScheduler().runTask(plugin, () -> {
                    plugin.getScheduler().removeAnnounceAt(taskKey, finalIndex - 1);
                    plugin.getSchedAdminEditGUI().open(player, taskKey);
                    player.sendMessage("§aTiempo de anuncio #" + finalIndex + " eliminado.");
                });
                plugin.getSchedAdminSessionManager().removeSession(player.getUniqueId());
            }
        }
    }

    private void removeByIndex(org.bukkit.entity.Player player, String taskKey, String listKey, String message) {
        int index;
        try {
            index = Integer.parseInt(message);
        } catch (NumberFormatException e) {
            player.sendMessage("§cDebes escribir un numero valido.");
            return;
        }
        String taskKey2 = taskKey;
        String listKey2 = listKey;
        List<String> actions = plugin.getConfig().getStringList("scheduler.tasks." + taskKey + "." + listKey);
        if (index < 1 || index > actions.size()) {
            player.sendMessage("§cNumero fuera de rango. Rango: 1-" + actions.size());
            return;
        }
        int finalIndex = index;
        Bukkit.getScheduler().runTask(plugin, () -> {
            plugin.getScheduler().removeAction(taskKey2, listKey2, finalIndex - 1);
            plugin.getSchedAdminEditGUI().open(player, taskKey2);
            player.sendMessage("§aAccion #" + finalIndex + " eliminada.");
        });
        plugin.getSchedAdminSessionManager().removeSession(player.getUniqueId());
    }
}