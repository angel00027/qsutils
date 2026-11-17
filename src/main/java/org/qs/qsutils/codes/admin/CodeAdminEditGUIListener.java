package org.qs.qsutils.codes.admin;

import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.inventory.ItemStack;
import org.qs.qsutils.Qsutils;
import org.qs.qsutils.codes.EventCodeData;
import org.qs.qsutils.codes.EventCodeManager;

import java.util.List;

public class CodeAdminEditGUIListener implements Listener {

    private final Qsutils plugin;

    public CodeAdminEditGUIListener(Qsutils plugin) {
        this.plugin = plugin;
    }

    @EventHandler
    public void onClick(InventoryClickEvent e) {
        if (!(e.getView().getTopInventory().getHolder() instanceof CodeAdminEditHolder holder)) return;

        e.setCancelled(true);

        if (!(e.getWhoClicked() instanceof Player player)) return;

        ItemStack item = e.getCurrentItem();
        if (item == null || item.getType() == Material.AIR) return;

        int slot = e.getRawSlot();
        String eventName = holder.getEventName();
        EventCodeManager manager = plugin.getEventCodeManager();
        EventCodeData event = manager.getEvent(eventName);
        if (event == null) return;

        // ============ NAVEGACION ============
        if (slot == 1) {
            plugin.getCodeAdminGUI().open(player);
            return;
        }

        // ============ CONFIGURACION ============
        if (slot == 10) {
            manager.setEventEnabled(eventName, !event.isEnabled());
            plugin.getCodeAdminEditGUI().open(player, eventName);
            return;
        }

        if (slot == 11) {
            manager.setEventReusable(eventName, !event.isReusable());
            plugin.getCodeAdminEditGUI().open(player, eventName);
            return;
        }

        if (slot == 12) {
            manager.setEventIncludeInAll(eventName, !event.isIncludeInAll());
            plugin.getCodeAdminEditGUI().open(player, eventName);
            return;
        }

        if (slot == 13) {
            player.closeInventory();
            plugin.getCodeAdminSessionManager().setSession(
                    player.getUniqueId(),
                    new CodeAdminSession(eventName, CodeAdminSession.EditField.WEIGHT)
            );
            player.sendMessage("§eEscribe el peso (probabilidad) para §f" + eventName + "§e:");
            player.sendMessage("§7Actual: §f" + event.getWeight() + " §7(Valor minimo: 1)");
            player.sendMessage("§7Escribe §ccancel §7para cancelar.");
            return;
        }

        if (slot == 14) {
            player.closeInventory();
            plugin.getCodeAdminSessionManager().setSession(
                    player.getUniqueId(),
                    new CodeAdminSession(eventName, CodeAdminSession.EditField.MAX_USES)
            );
            player.sendMessage("§eEscribe los usos maximos por codigo para §f" + eventName + "§e:");
            player.sendMessage("§7Actual: §f"
                    + (event.getMaxUses() < 0 ? "Ilimitado" : event.getMaxUses()));
            player.sendMessage("§7Usa §f-1 §7para ilimitado.");
            player.sendMessage("§7Tambien puedes ampliar solo un codigo en §bGestionar codigos§7.");
            player.sendMessage("§7Escribe §ccancel §7para cancelar.");
            return;
        }

        if (slot == 15) {
            player.closeInventory();
            plugin.getCodeAdminSessionManager().setSession(
                    player.getUniqueId(),
                    new CodeAdminSession(eventName, CodeAdminSession.EditField.EVENT_NAME)
            );
            player.sendMessage("§eEscribe el nuevo nombre para el evento §f" + eventName + "§e:");
            player.sendMessage("§7Escribe §ccancel §7para cancelar.");
            return;
        }

        // ============ RECOMPENSAS ============
        if (slot == 20) {
            player.closeInventory();
            plugin.getCodeAdminSessionManager().setSession(
                    player.getUniqueId(),
                    CodeAdminSession.wizard(eventName, null)
            );
            org.qs.qsutils.util.ActionTypeHelper.sendMenu(player);
            return;
        }

        if (slot == 21) {
            List<String> actions = event.getActions();
            if (actions.isEmpty()) {
                player.sendMessage("§cEste evento no tiene acciones.");
                return;
            }
            player.closeInventory();
            player.sendMessage("§eAcciones de §f" + eventName + "§e:");
            for (int i = 0; i < actions.size(); i++) {
                String shortAction = actions.get(i).length() > 60
                        ? actions.get(i).substring(0, 60) + "..."
                        : actions.get(i);
                player.sendMessage("§7" + (i + 1) + ". §f" + shortAction);
            }
            plugin.getCodeAdminSessionManager().setSession(
                    player.getUniqueId(),
                    new CodeAdminSession(eventName, CodeAdminSession.EditField.ACTIONS_REMOVE)
            );
            player.sendMessage("§eEscribe el numero de la accion a eliminar:");
            player.sendMessage("§7Escribe §ccancel §7para cancelar.");
            return;
        }

        if (slot == 22) {
            List<String> actions = event.getActions();
            if (actions.isEmpty()) {
                player.sendMessage("§cEste evento no tiene acciones.");
                return;
            }
            player.sendMessage("§eAcciones de §f" + eventName + "§e:");
            for (int i = 0; i < actions.size(); i++) {
                String shortAction = actions.get(i).length() > 60
                        ? actions.get(i).substring(0, 60) + "..."
                        : actions.get(i);
                player.sendMessage("§7" + (i + 1) + ". §f" + shortAction);
            }
            player.sendMessage("§7Total: §f" + actions.size() + " §7acciones.");
            return;
        }

        // ============ CODIGOS ============
        if (slot == 29) {
            plugin.getCodeCodeListGUI().open(player, eventName, 0);
            return;
        }

        if (slot == 30) {
            player.closeInventory();
            plugin.getCodeAdminSessionManager().setSession(
                    player.getUniqueId(),
                    new CodeAdminSession(eventName, CodeAdminSession.EditField.ADD_CODE)
            );
            player.sendMessage("§eEscribe el codigo a agregar para §f" + eventName + "§e:");
            player.sendMessage("§7El codigo se guardara en mayusculas automaticamente.");
            player.sendMessage("§7Escribe §ccancel §7para cancelar.");
            return;
        }

        if (slot == 31) {
            List<String> codes = event.getCodes();
            if (codes.isEmpty()) {
                player.sendMessage("§cEste evento no tiene codigos.");
                return;
            }
            player.closeInventory();
            player.sendMessage("§eCodigos de §f" + eventName + "§e:");
            for (int i = 0; i < codes.size(); i++) {
                String suffix = manager.isCodeDisabled(codes.get(i)) ? " §8| §cDESHABILITADO" : "";
                player.sendMessage("§7" + (i + 1) + ". §f" + codes.get(i) + suffix);
            }
            plugin.getCodeAdminSessionManager().setSession(
                    player.getUniqueId(),
                    new CodeAdminSession(eventName, CodeAdminSession.EditField.REMOVE_CODE)
            );
            player.sendMessage("§eEscribe el numero del codigo a eliminar:");
            player.sendMessage("§7Se borrara tambien su historial de usos y asignaciones.");
            player.sendMessage("§7Escribe §ccancel §7para cancelar.");
            return;
        }

        if (slot == 33) {
            plugin.getCodeAdminSessionManager().setSession(
                    player.getUniqueId(),
                    new CodeAdminSession(eventName, CodeAdminSession.EditField.RESET_EVENT_CONFIRM)
            );
            player.closeInventory();
            player.sendMessage("§4§l¡ADVERTENCIA! §cVas a borrar TODOS los codigos del evento §e" + eventName + "§c.");
            player.sendMessage("§cTambien se borraran sus usos, capacidades y asignaciones.");
            player.sendMessage("§cEscribe §fconfirmar §cpara proceder o §fcancel §cpara cancelar.");
            return;
        }

        if (slot == 35) {
            plugin.getCodeAdminSessionManager().setSession(
                    player.getUniqueId(),
                    new CodeAdminSession(eventName, CodeAdminSession.EditField.DELETE_EVENT_CONFIRM)
            );
            player.closeInventory();
            player.sendMessage("§4§l¡ADVERTENCIA! §cVas a eliminar el evento §e" + eventName
                    + " §cjunto con TODOS sus codigos, acciones y usos.");
            player.sendMessage("§cEscribe §fconfirmar §cpara proceder o §fcancel §cpara cancelar.");
            return;
        }
    }
}