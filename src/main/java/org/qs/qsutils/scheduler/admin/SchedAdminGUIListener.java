package org.qs.qsutils.scheduler.admin;

import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.configuration.ConfigurationSection;
import org.qs.qsutils.Qsutils;

import java.util.ArrayList;
import java.util.List;

public class SchedAdminGUIListener implements Listener {

    private final Qsutils plugin;

    public SchedAdminGUIListener(Qsutils plugin) {
        this.plugin = plugin;
    }

    @EventHandler
    public void onClick(InventoryClickEvent e) {
        if (!(e.getView().getTopInventory().getHolder() instanceof SchedAdminHolder holder)) return;

        e.setCancelled(true);

        if (!(e.getWhoClicked() instanceof Player player)) return;

        ItemStack item = e.getCurrentItem();
        if (item == null || item.getType() == Material.AIR) return;

        int slot = e.getRawSlot();

        if (slot == 49) {
            player.closeInventory();
            return;
        }

        if (slot == 45 && holder.getPage() > 0) {
            plugin.getSchedAdminGUI().open(player, holder.getPage() - 1);
            return;
        }

        if (slot == 53) {
            plugin.getSchedAdminGUI().open(player, holder.getPage() + 1);
            return;
        }

        if (slot == 50) {
            plugin.getSchedAdminSessionManager().setSession(
                    player.getUniqueId(),
                    new SchedAdminSession(null, SchedAdminSession.EditField.NEW_TASK_NAME)
            );
            player.closeInventory();
            player.sendMessage("§eEscribe el nombre de la nueva tarea en el chat:");
            player.sendMessage("§7Escribe §ccancel §7para cancelar.");
            return;
        }

        if (slot >= 0 && slot < 45) {
            List<String> taskKeys = getTaskKeys();
            int start = holder.getPage() * 45;
            int index = start + slot;

            if (index < taskKeys.size()) {
                plugin.getSchedAdminEditGUI().open(player, taskKeys.get(index));
            }
        }
    }

    private List<String> getTaskKeys() {
        ConfigurationSection section = plugin.getConfig().getConfigurationSection("scheduler.tasks");
        if (section == null) return new ArrayList<>();
        return new ArrayList<>(section.getKeys(false));
    }
}
