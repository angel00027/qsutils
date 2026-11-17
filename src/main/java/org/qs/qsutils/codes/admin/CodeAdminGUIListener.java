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
import java.util.Collection;

public class CodeAdminGUIListener implements Listener {

    private final Qsutils plugin;

    public CodeAdminGUIListener(Qsutils plugin) {
        this.plugin = plugin;
    }

    @EventHandler
    public void onClick(InventoryClickEvent e) {
        if (!(e.getView().getTopInventory().getHolder() instanceof CodeAdminHolder holder)) return;

        e.setCancelled(true);

        if (!(e.getWhoClicked() instanceof Player player)) return;

        ItemStack item = e.getCurrentItem();
        if (item == null || item.getType() == Material.AIR) return;

        int slot = e.getRawSlot();
        EventCodeManager manager = plugin.getEventCodeManager();

        if (slot == 49) {
            player.closeInventory();
            return;
        }

        if (slot == 45 && holder.getPage() > 0) {
            plugin.getCodeAdminGUI().open(player, holder.getPage() - 1);
            return;
        }

        if (slot == 53) {
            plugin.getCodeAdminGUI().open(player, holder.getPage() + 1);
            return;
        }

        if (slot == 52) {
            plugin.getCodeAdminGUI().open(player, holder.getPage());
            return;
        }

        if (slot == 50) {
            plugin.getCodeAdminSessionManager().setSession(
                    player.getUniqueId(),
                    new CodeAdminSession(null, CodeAdminSession.EditField.NEW_EVENT_NAME)
            );
            player.closeInventory();
            player.sendMessage("§eEscribe el nombre del nuevo evento en el chat:");
            player.sendMessage("§7Escribe §ccancel §7para cancelar.");
            return;
        }

        if (slot == 47) {
            plugin.getCodeAdminSessionManager().setSession(
                    player.getUniqueId(),
                    new CodeAdminSession(null, CodeAdminSession.EditField.RESET_ALL_CONFIRM)
            );
            player.closeInventory();
            player.sendMessage("§4§l¡ADVERTENCIA! §cVas a borrar TODOS los codigos del servidor.");
            player.sendMessage("§cEscribe §fconfirmar §cpara proceder o §fcancel §cpara cancelar.");
            return;
        }

        if (slot >= 0 && slot < 45) {
            Collection<EventCodeData> events = manager.getEvents();
            ArrayList<EventCodeData> eventList = new ArrayList<>(events);

            int start = holder.getPage() * 45;
            int index = start + slot;

            if (index < eventList.size()) {
                EventCodeData event = eventList.get(index);
                plugin.getCodeAdminEditGUI().open(player, event.getEventName());
            }
        }
    }
}
