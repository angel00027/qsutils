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
public class AdMarketGui {

    private static final int ITEMS_PER_PAGE = 45;

    public static void open(Qsutils plugin, Player player, String category, int page) {

        List<AdDisplay> filtered = plugin.getAdManager().getDisplays().stream()
                .filter(d -> d.getCategory().equalsIgnoreCase(category))
                .filter(AdDisplay::isBuyable)
                .toList();

        int totalPages = (int) Math.ceil(filtered.size() / (double) ITEMS_PER_PAGE);
        page = Math.max(0, Math.min(page, totalPages - 1));

        int start = page * ITEMS_PER_PAGE;
        int end = Math.min(start + ITEMS_PER_PAGE, filtered.size());

        List<AdDisplay> pageItems = filtered.subList(start, end);

        Inventory inv = Bukkit.createInventory(
                new AdMarketHolder(category, page, pageItems),
                54,
                "§6Ad Market - " + category + " §7(" + (page + 1) + "/" + totalPages + ")"
        );

        // ITEMS
        for (AdDisplay display : pageItems) {

            ItemStack item = new ItemStack(Material.MAP);
            ItemMeta meta = item.getItemMeta();

            meta.setDisplayName("§e" + display.getId());

            meta.setLore(List.of(
                    "§7Category: §f" + display.getCategory(),
                    "§7Precio/min: §a" + display.getPricePerMinute(),
                    "",
                    "§eClick para comprar"
            ));

            item.setItemMeta(meta);
            inv.addItem(item);
        }

        // BOTONES
        if (page > 0) {
            inv.setItem(45, createNavItem("§a← Anterior"));
        }

        if (page < totalPages - 1) {
            inv.setItem(53, createNavItem("§aSiguiente →"));
        }

        inv.setItem(49, createCloseItem());

        player.openInventory(inv);
    }

    private static ItemStack createNavItem(String name) {
        ItemStack item = new ItemStack(Material.ARROW);
        ItemMeta meta = item.getItemMeta();
        meta.setDisplayName(name);
        item.setItemMeta(meta);
        return item;
    }

    private static ItemStack createCloseItem() {
        ItemStack item = new ItemStack(Material.BARRIER);
        ItemMeta meta = item.getItemMeta();

        meta.setDisplayName("§cCerrar menú");
        meta.setLore(List.of("§7Click para cerrar"));

        item.setItemMeta(meta);
        return item;
    }
}