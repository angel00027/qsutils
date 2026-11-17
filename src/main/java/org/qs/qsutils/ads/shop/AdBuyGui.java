package org.qs.qsutils.ads.shop;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.qs.qsutils.Qsutils;
import org.qs.qsutils.ads.AdDisplay;

import java.util.List;

public class AdBuyGui {

    public static void open(Qsutils plugin, Player player, AdDisplay display) {

        Inventory inv = Bukkit.createInventory(null, 27,
                "§6Buy Ad - " + display.getId());

        // =========================
        // 10 min
        inv.setItem(11, item(Material.CLOCK, "§a10 minutes",
                "§7Price: §e" + (display.getPricePerMinute() * 10)));

        // 30 min
        inv.setItem(13, item(Material.CLOCK, "§e30 minutes",
                "§7Price: §e" + (display.getPricePerMinute() * 30)));

        // 60 min
        inv.setItem(15, item(Material.CLOCK, "§c60 minutes",
                "§7Price: §e" + (display.getPricePerMinute() * 60)));

        inv.setItem(22, item(Material.CLOCK, "§bCustom time",
                "§7Click to set custom minutes"));

        player.openInventory(inv);
    }

    private static ItemStack item(Material mat, String name, String lore) {

        ItemStack item = new ItemStack(mat);
        ItemMeta meta = item.getItemMeta();

        meta.setDisplayName(name);
        meta.setLore(List.of(lore));

        item.setItemMeta(meta);
        return item;
    }
}