package org.qs.qsutils.ads.gui;

import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;
import org.qs.qsutils.Qsutils;
import org.qs.qsutils.ads.AdDisplay;

public class ImagesGui {

    public static void open(
            Qsutils plugin,
            Player player,
            AdDisplay display
    ) {

        Inventory inv = Bukkit.createInventory(
                null,
                54,
                "IMAGES: " + display.getId()
        );

        int slot = 0;

        for (String image : display.getImages()) {

            inv.setItem(slot++,
                    GuiItem.of(
                            Material.PAINTING,
                            "§e" + image,
                            "§aLEFT CLICK §7→ render",
                            "§cRIGHT CLICK §7→ remove"
                    ));
        }

        inv.setItem(49,
                GuiItem.of(
                        Material.EMERALD_BLOCK,
                        "§aAdd Image",
                        "§7Agregar nueva imagen"
                ));

        inv.setItem(53,
                GuiItem.of(
                        Material.BARRIER,
                        "§cClose"
                ));

        player.openInventory(inv);
    }
}