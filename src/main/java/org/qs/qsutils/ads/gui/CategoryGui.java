package org.qs.qsutils.ads.gui;

import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;
import org.qs.qsutils.Qsutils;
import org.qs.qsutils.ads.AdDisplay;

public class CategoryGui {
    public static void open(Qsutils plugin, Player player, AdDisplay display) {

        Inventory inv = Bukkit.createInventory(
                null,
                27,
                "CATEGORY: " + display.getId()
        );

        int slot = 0;

        for (String category : plugin.getAdManager().getCategories()) {

            Material material =
                    category.equalsIgnoreCase(display.getCategory())
                            ? Material.LIME_WOOL
                            : Material.CHEST;

            inv.setItem(slot++,
                    GuiItem.of(
                            material,
                            "§e" + category,
                            "§7Click para seleccionar"
                    ));
        }

        // =========================
        // ADD CATEGORY BUTTON
        // =========================
        inv.setItem(22,
                GuiItem.of(
                        Material.EMERALD_BLOCK,
                        "§aAñadir categoría",
                        "§7Click para escribir una nueva"
                ));

        // CLOSE
        inv.setItem(26,
                GuiItem.of(
                        Material.BARRIER,
                        "§cClose"
                ));

        player.openInventory(inv);
    }
}