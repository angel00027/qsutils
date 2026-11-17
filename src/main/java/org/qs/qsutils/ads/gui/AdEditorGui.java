package org.qs.qsutils.ads.gui;

import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.qs.qsutils.Qsutils;
import org.qs.qsutils.ads.AdDisplay;

import java.util.ArrayList;
import java.util.List;

public class AdEditorGui {

    public static final String TITLE = "ADS EDITOR";

    public static void open(Qsutils plugin, Player player) {

        Inventory inv = Bukkit.createInventory(null, 54, TITLE);

        int slot = 0;

        for (AdDisplay display : plugin.getAdManager().getDisplays()) {

            ItemStack item = new ItemStack(Material.PAINTING);

            ItemMeta meta = item.getItemMeta();

            meta.setDisplayName("§e" + display.getId());

            List<String> lore = new ArrayList<>();

            lore.add("§7Category: §f" + display.getCategory());
            lore.add("§7Images: §f" + display.getImages().size());
            lore.add("§7Interval: §f" + display.getInterval());
            lore.add("");
            lore.add("§aCLICK TO EDIT");

            meta.setLore(lore);

            item.setItemMeta(meta);

            inv.setItem(slot++, item);
        }

        // CREATE
        ItemStack create = new ItemStack(Material.EMERALD_BLOCK);

        ItemMeta createMeta = create.getItemMeta();
        createMeta.setDisplayName("§aCreate Display");
        create.setItemMeta(createMeta);

        inv.setItem(45, create);

        // CLOSE
        ItemStack close = new ItemStack(Material.BARRIER);

        ItemMeta closeMeta = close.getItemMeta();
        closeMeta.setDisplayName("§cClose");
        close.setItemMeta(closeMeta);

        inv.setItem(53, close);

        player.openInventory(inv);
    }
}