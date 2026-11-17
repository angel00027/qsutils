package org.qs.qsutils.codes.admin;

import org.bukkit.Bukkit;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.AsyncPlayerChatEvent;
import org.qs.qsutils.Qsutils;
import org.qs.qsutils.codes.EventCodeData;
import org.qs.qsutils.codes.EventCodeManager;

import java.util.ArrayList;
import java.util.List;

public class CodeAdminChatListener implements Listener {

    private final Qsutils plugin;

    public CodeAdminChatListener(Qsutils plugin) {
        this.plugin = plugin;
    }

    @EventHandler
    public void onChat(AsyncPlayerChatEvent event) {
        var player = event.getPlayer();

        if (!plugin.getCodeAdminSessionManager().hasSession(player.getUniqueId())) return;

        event.setCancelled(true);

        CodeAdminSession session = plugin.getCodeAdminSessionManager().getSession(player.getUniqueId());
        String message = event.getMessage().trim();

        if (message.equalsIgnoreCase("cancel")) {
            plugin.getCodeAdminSessionManager().removeSession(player.getUniqueId());
            player.sendMessage("§cEdicion cancelada.");
            return;
        }

        EventCodeManager manager = plugin.getEventCodeManager();

        switch (session.getField()) {

            case NEW_EVENT_NAME -> {
                if (message.isEmpty() || message.length() < 2) {
                    player.sendMessage("§cEl nombre debe tener al menos 2 caracteres.");
                    return;
                }

                if (manager.getEvent(message) != null) {
                    player.sendMessage("§cYa existe un evento con ese nombre.");
                    return;
                }

                String finalName = message;
                Bukkit.getScheduler().runTask(plugin, () -> {
                    manager.createEvent(finalName);
                    plugin.getCodeAdminEditGUI().open(player, finalName);
                    player.sendMessage("§aEvento §e" + finalName + " §acreado correctamente.");
                });

                plugin.getCodeAdminSessionManager().removeSession(player.getUniqueId());
            }

            case EVENT_NAME -> {
                if (message.isEmpty() || message.length() < 2) {
                    player.sendMessage("§cEl nombre debe tener al menos 2 caracteres.");
                    return;
                }

                if (manager.getEvent(message) != null) {
                    player.sendMessage("§cYa existe un evento con ese nombre.");
                    return;
                }

                String oldName = session.getEventName();
                String newName = message;
                Bukkit.getScheduler().runTask(plugin, () -> {
                    manager.renameEvent(oldName, newName);
                    plugin.getCodeAdminEditGUI().open(player, newName);
                    player.sendMessage("§aEvento renombrado de §e" + oldName + " §a→ §f" + newName);
                });

                plugin.getCodeAdminSessionManager().removeSession(player.getUniqueId());
            }

            case ACTION_CHOOSE_TYPE -> {
                String type = org.qs.qsutils.util.ActionTypeHelper.resolve(message);
                if (type == null) {
                    player.sendMessage("§cTipo invalido. Escribe el numero o el nombre de un tipo.");
                    return;
                }
                String eventName = session.getEventName();
                plugin.getCodeAdminSessionManager().setSession(
                        player.getUniqueId(),
                        CodeAdminSession.wizard(eventName, type)
                );
                player.sendMessage("§eEscribe el contenido de la accion §f" + type + "§e:");
                player.sendMessage("§7" + org.qs.qsutils.util.ActionTypeHelper.contentHint(type));
                player.sendMessage("§7Escribe §ccancel §7para cancelar.");
            }

            case ACTION_CONTENT -> {
                String eventName = session.getEventName();
                String type = session.getPendingType();
                String finalAction = org.qs.qsutils.util.ActionTypeHelper.format(type, message);
                Bukkit.getScheduler().runTask(plugin, () -> {
                    manager.addAction(eventName, finalAction);
                    plugin.getCodeAdminEditGUI().open(player, eventName);
                    player.sendMessage("§aAccion agregada: §f" + finalAction);
                });

                plugin.getCodeAdminSessionManager().removeSession(player.getUniqueId());
            }

            case ACTIONS_REMOVE -> {
                int index;
                try {
                    index = Integer.parseInt(message);
                } catch (NumberFormatException e) {
                    player.sendMessage("§cDebes escribir un numero valido.");
                    return;
                }

                String eventName = session.getEventName();
                EventCodeData evtData = manager.getEvent(eventName);
                if (evtData == null) return;

                if (index < 1 || index > evtData.getActions().size()) {
                    player.sendMessage("§cNumero fuera de rango. Rango valido: 1-" + evtData.getActions().size());
                    return;
                }

                int finalIndex = index;
                Bukkit.getScheduler().runTask(plugin, () -> {
                    manager.removeAction(eventName, finalIndex - 1);
                    plugin.getCodeAdminEditGUI().open(player, eventName);
                    player.sendMessage("§aAccion #" + finalIndex + " eliminada.");
                });

                plugin.getCodeAdminSessionManager().removeSession(player.getUniqueId());
            }

            case MAX_USES -> {
                int maxUses;
                try {
                    maxUses = Integer.parseInt(message);
                } catch (NumberFormatException e) {
                    player.sendMessage("§cDebes escribir un numero valido.");
                    return;
                }

                if (maxUses < -1) {
                    player.sendMessage("§cEl valor minimo es -1 (ilimitado).");
                    return;
                }

                String eventName = session.getEventName();
                Bukkit.getScheduler().runTask(plugin, () -> {
                    manager.setEventMaxUses(eventName, maxUses);
                    plugin.getCodeAdminEditGUI().open(player, eventName);
                    String display = maxUses < 0 ? "Ilimitado" : String.valueOf(maxUses);
                    player.sendMessage("§aUsos maximos actualizados: §f" + display);
                });

                plugin.getCodeAdminSessionManager().removeSession(player.getUniqueId());
            }

            case WEIGHT -> {
                int weight;
                try {
                    weight = Integer.parseInt(message);
                } catch (NumberFormatException e) {
                    player.sendMessage("§cDebes escribir un numero valido.");
                    return;
                }

                if (weight < 1) {
                    player.sendMessage("§cEl peso minimo es 1.");
                    return;
                }

                String eventName = session.getEventName();
                Bukkit.getScheduler().runTask(plugin, () -> {
                    manager.setEventWeight(eventName, weight);
                    plugin.getCodeAdminEditGUI().open(player, eventName);
                    player.sendMessage("§aPeso actualizado: §f" + weight);
                });

                plugin.getCodeAdminSessionManager().removeSession(player.getUniqueId());
            }

            case ADD_CODE -> {
                String eventName = session.getEventName();
                String code = message.toUpperCase();

                Bukkit.getScheduler().runTask(plugin, () -> {
                    boolean added = manager.adminAddCode(eventName, code);
                    if (!added) {
                        player.sendMessage("§cEl codigo §f" + code + " §cya existe en este evento.");
                        return;
                    }
                    plugin.getCodeAdminEditGUI().open(player, eventName);
                    player.sendMessage("§aCodigo agregado: §f" + code);
                });

                plugin.getCodeAdminSessionManager().removeSession(player.getUniqueId());
            }

            case REMOVE_CODE -> {
                int index;
                try {
                    index = Integer.parseInt(message);
                } catch (NumberFormatException e) {
                    player.sendMessage("§cDebes escribir un numero valido.");
                    return;
                }

                String eventName = session.getEventName();
                EventCodeData evtRemove = manager.getEvent(eventName);
                if (evtRemove == null) return;

                if (index < 1 || index > evtRemove.getCodes().size()) {
                    player.sendMessage("§cNumero fuera de rango. Rango valido: 1-" + evtRemove.getCodes().size());
                    return;
                }

                int finalIndex = index;
                Bukkit.getScheduler().runTask(plugin, () -> {
                    EventCodeData evt = manager.getEvent(eventName);
                    if (evt != null && finalIndex - 1 < evt.getCodes().size()) {
                        String removed = evt.getCodes().get(finalIndex - 1);
                        boolean ok = manager.adminRemoveSingleCode(eventName, removed);
                        plugin.getCodeAdminEditGUI().open(player, eventName);
                        if (ok) {
                            player.sendMessage("§aCodigo eliminado (con su historial): §f" + removed);
                        }
                    }
                });

                plugin.getCodeAdminSessionManager().removeSession(player.getUniqueId());
            }

            case CODE_MAX_USES -> {
                int value;
                try {
                    value = Integer.parseInt(message);
                } catch (NumberFormatException e) {
                    player.sendMessage("§cDebes escribir un numero valido.");
                    return;
                }

                if (value < -1) {
                    player.sendMessage("§cEl valor minimo es -1 (ilimitado).");
                    return;
                }

                String eventName = session.getEventName();
                String code = session.getPendingCode();
                EventCodeData evt = manager.getEvent(eventName);
                if (evt == null || code == null) return;

                int uses = manager.getReusableCodeUses(code);
                if (value >= 0 && value < uses) {
                    player.sendMessage("§cEl nuevo maximo (§f" + value
                            + "§c) no puede ser menor que los usos actuales (§f" + uses + "§c).");
                    player.sendMessage("§7Escribe §f" + uses + "§7, un numero mayor, o §f-1§7 para ilimitado.");
                    return;
                }

                Bukkit.getScheduler().runTask(plugin, () -> {
                    manager.setCodeMaxUses(code, value);
                    plugin.getCodeCodeListGUI().open(player, eventName, 0);
                    String display = value < 0 ? "Ilimitado" : String.valueOf(value);
                    int remaining = value < 0 ? -1 : Math.max(0, value - uses);
                    player.sendMessage("§aCapacidad del codigo §f" + code + " §aestablecida a: §f" + display);
                    player.sendMessage("§7Ya canjearon: §f" + uses
                            + " §7| Disponibles para canjear: §f" + (remaining < 0 ? "∞" : remaining));
                });

                plugin.getCodeAdminSessionManager().removeSession(player.getUniqueId());
            }

            case DELETE_EVENT_CONFIRM -> {
                if (!isConfirmation(player, message)) return;

                String eventName = session.getEventName();
                Bukkit.getScheduler().runTask(plugin, () -> {
                    manager.removeEvent(eventName);
                    plugin.getCodeAdminGUI().open(player);
                    player.sendMessage("§aEvento eliminado correctamente.");
                });

                plugin.getCodeAdminSessionManager().removeSession(player.getUniqueId());
            }

            case RESET_ALL_CONFIRM -> {
                if (!isConfirmation(player, message)) return;

                Bukkit.getScheduler().runTask(plugin, () -> {
                    manager.adminRemoveAllServerCodes();
                    plugin.getCodeAdminGUI().open(player);
                    player.sendMessage("§aTodos los codigos del servidor han sido eliminados.");
                });

                plugin.getCodeAdminSessionManager().removeSession(player.getUniqueId());
            }

            case RESET_EVENT_CONFIRM -> {
                if (!isConfirmation(player, message)) return;

                String eventName = session.getEventName();
                Bukkit.getScheduler().runTask(plugin, () -> {
                    manager.adminRemoveCodesByEvent(eventName);
                    plugin.getCodeAdminEditGUI().open(player, eventName);
                    player.sendMessage("§aTodos los codigos del evento §e" + eventName + " §ahan sido eliminados.");
                });

                plugin.getCodeAdminSessionManager().removeSession(player.getUniqueId());
            }
        }
    }

    private boolean isConfirmation(org.bukkit.entity.Player player, String message) {
        if (message.equalsIgnoreCase("confirmar")
                || message.equalsIgnoreCase("confirm")
                || message.equalsIgnoreCase("si")
                || message.equalsIgnoreCase("yes")) {
            return true;
        }
        player.sendMessage("§cOperacion cancelada. Debes escribir §fconfirmar §cpara proceder.");
        return false;
    }
}
