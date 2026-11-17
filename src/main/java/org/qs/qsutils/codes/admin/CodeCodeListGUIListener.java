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

import java.util.ArrayList;
import java.util.List;

public class CodeCodeListGUIListener implements Listener {

    private final Qsutils plugin;

    public CodeCodeListGUIListener(Qsutils plugin) {
        this.plugin = plugin;
    }

    @EventHandler
    public void onClick(InventoryClickEvent e) {
        if (!(e.getView().getTopInventory().getHolder() instanceof CodeCodeListHolder holder)) return;

        e.setCancelled(true);

        if (!(e.getWhoClicked() instanceof Player player)) return;

        ItemStack item = e.getCurrentItem();
        if (item == null || item.getType() == Material.AIR) return;

        int slot = e.getRawSlot();
        String eventName = holder.getEventName();
        EventCodeManager manager = plugin.getEventCodeManager();
        EventCodeData event = manager.getEvent(eventName);
        if (event == null) return;

        if (slot == 45 && holder.getPage() > 0) {
            plugin.getCodeCodeListGUI().open(player, eventName, holder.getPage() - 1);
            return;
        }

        if (slot == 49) {
            plugin.getCodeAdminEditGUI().open(player, eventName);
            return;
        }

        if (slot == 53) {
            plugin.getCodeCodeListGUI().open(player, eventName, holder.getPage() + 1);
            return;
        }

        if (slot >= 0 && slot < 45) {
            List<String> codes = new ArrayList<>(event.getCodes());
            int start = holder.getPage() * 45;
            int index = start + slot;
            if (index >= codes.size()) return;

            String code = codes.get(index);

            // Derecho: habilitar/deshabilitar codigo
            if (e.isRightClick()) {
                boolean disabled = manager.isCodeDisabled(code);
                manager.setCodeDisabled(code, !disabled);
                manager.notifyAdmins(
                        (!disabled ? "&cCodigo deshabilitado" : "&aCodigo habilitado")
                                + " &7del evento &f" + eventName + "&7: &e" + code
                );
                plugin.getCodeCodeListGUI().open(player, eventName, holder.getPage());
                player.sendMessage(
                        (!disabled ? "§cCodigo deshabilitado: §f" : "§aCodigo habilitado: §f") + code
                );
                return;
            }

            // Izquierdo: cambiar capacidad (solo reutilizables)
            if (e.isLeftClick()) {
                if (!event.isReusable()) {
                    player.sendMessage("§cLos codigos privados no tienen capacidad global.");
                    player.sendMessage("§7Puedes habilitar/deshabilitar el codigo con §eclick derecho§7.");
                    return;
                }

                player.closeInventory();
                plugin.getCodeAdminSessionManager().setSession(
                        player.getUniqueId(),
                        new CodeAdminSession(eventName, CodeAdminSession.EditField.CODE_MAX_USES, -1, null, code)
                );

                int uses = manager.getReusableCodeUses(code);
                int cap = manager.getCodeCapacity(event, code);
                player.sendMessage("§eEscribe la nueva capacidad (usos maximos) del codigo §f" + code + "§e:");
                player.sendMessage("§7Ya lo canjearon: §f" + uses
                        + " §7| Capacidad actual: §f" + (cap < 0 ? "Ilimitado" : cap));
                player.sendMessage("§7Ejemplo: si era para §f3§7 y quieres que §f3 mas§7 lo puedan canjear, escribe §f6§7.");
                player.sendMessage("§7Usa §f-1§7 para ilimitado. No puede ser menor que los usos actuales.");
                player.sendMessage("§7Escribe §ccancel §7para cancelar.");
                return;
            }
        }
    }
}