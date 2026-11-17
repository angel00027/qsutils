package org.qs.qsutils.ads.gui;

import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.qs.qsutils.Qsutils;
import org.qs.qsutils.ads.AdDisplay;
import org.qs.qsutils.ads.AdManager;

import java.util.HashMap;
import java.util.Map;

public class ButtonEditListener implements Listener {

    private final Qsutils plugin;

    public static final Map<Player, String> CHAT_MODE = new HashMap<>();

    public ButtonEditListener(Qsutils plugin) {
        this.plugin = plugin;
    }

    @EventHandler
    public void onClick(InventoryClickEvent event) {
        if (!(event.getWhoClicked() instanceof Player player)) {
            return;
        }

        if (!(event.getInventory().getHolder() instanceof ButtonEditHolder holder)) {
            return;
        }

        event.setCancelled(true);
        ItemStack item = event.getCurrentItem();

        if (item == null || item.getType() == Material.AIR) {
            return;
        }

        ItemMeta meta = item.getItemMeta();
        if (meta == null || !meta.hasDisplayName()) {
            return;
        }

        String name = meta.getDisplayName();

        // ACCIÓN RÁPIDA: CERRAR MENÚ (Evita procesar lógicas de configuración pesadas)
        if (name.contains("Close")) {
            player.closeInventory();
            return;
        }

        String displayId = holder.getDisplayId();
        String buttonName = holder.getButtonName();

        AdDisplay display = plugin.getAdManager().getDisplay(displayId);
        if (display == null) return;

        AdManager.ButtonConfig btn = display.getButtons().get(buttonName);
        if (btn == null) return;

        // MATERIAL
        if (name.contains("Material")) {
            CHAT_MODE.put(player, "material:" + displayId + ":" + buttonName);
            player.closeInventory();
            player.sendMessage("§eEscribe el material:");
            return;
        }

        // MODEL
        if (name.contains("Model")) {
            CHAT_MODE.put(player, "model:" + displayId + ":" + buttonName);
            player.closeInventory();
            player.sendMessage("§eEscribe el model:");
            return;
        }

        // DELETE
        if (name.contains("Delete")) {
            display.getButtons().remove(buttonName);
            plugin.getAdManager().queueSave();
            plugin.getAdManager().refreshButtons(display);

            player.sendMessage("§cBotón eliminado.");
            player.closeInventory();
            return;
        }

        // OFFSETS (Agrupados con un return temprano para evitar picos de ejecución)
        boolean changed = false;

        if (name.contains("Offset X")) {
            btn.ox += event.isRightClick() ? 0.4 : -0.4;
            changed = true;
        } else if (name.contains("Offset Y")) {
            btn.oy += event.isRightClick() ? 0.4 : -0.4;
            changed = true;
        } else if (name.contains("Offset Z")) {
            btn.oz += event.isRightClick() ? 0.4 : -0.4;
            changed = true;
        }

        if (changed) {
            plugin.getAdManager().queueSave();
            plugin.getAdManager().refreshButtons(display);

            // Reabrir el menú de forma segura al final del tick actual
            Bukkit.getScheduler().runTask(plugin, () -> {
                if (player.getOpenInventory().getTopInventory().getHolder() instanceof ButtonEditHolder) {
                    ButtonEditGui.open(plugin, player, display, buttonName);
                }
            });
        }
    }
}