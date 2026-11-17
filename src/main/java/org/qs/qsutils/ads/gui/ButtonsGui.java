package org.qs.qsutils.ads.gui;

import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;
import org.qs.qsutils.Qsutils;
import org.qs.qsutils.ads.AdDisplay;

public class ButtonsGui {

    public static void open(
            Qsutils plugin,
            Player player,
            AdDisplay display
    ) {

        Inventory inv = Bukkit.createInventory(
                null,
                54,
                "BUTTONS: " + display.getId()
        );

        int slot = 0;

        for (String button : display.getButtons().keySet()) {

            inv.setItem(slot++,
                    GuiItem.of(
                            Material.STONE_BUTTON,
                            "§e" + button,
                            "§7Click para editar"
                    ));
        }

        inv.setItem(49,
                GuiItem.of(
                        Material.EMERALD_BLOCK,
                        "§aAdd Button",
                        "§7Crear nuevo botón"
                ));

        inv.setItem(53,
                GuiItem.of(
                        Material.BARRIER,
                        "§cClose"
                ));

        player.openInventory(inv);
    }
}