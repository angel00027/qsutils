package org.qs.qsutils.shop;

import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.inventory.*;
import org.bukkit.inventory.meta.ItemMeta;
import org.qs.qsutils.Qsutils;
import org.qs.qsutils.util.ColorUtil2;

import java.util.List;

public class ShopGUI {

    private final Qsutils plugin;

    public ShopGUI(Qsutils plugin) {
        this.plugin = plugin;
    }

    public void open(Player player) {

        var manager = plugin.getEventCodeManager();

        // =========================
        // INVENTORY
        // =========================
        String title = manager.getShopTitle();
        int size = manager.getShopSize();

        Inventory inv = Bukkit.createInventory(
                new ShopHolder(),
                size,
                ColorUtil2.parseLegacy(title)
        );

        int points = manager.getPoints(player.getName());

        // =========================
        // ITEMS SHOP
        // =========================
        for (ShopItem item : manager.getShopItems()) {

            ItemStack it = new ItemStack(item.getMaterial());
            ItemMeta meta = it.getItemMeta();

            meta.displayName(ColorUtil2.parseLegacy(item.getName()));

            List<Component> lore = item.getLore().stream()
                    .map(l -> l
                            .replace("%price%", String.valueOf(item.getPrice()))
                            .replace("%points%", String.valueOf(points))
                    )
                    .map(ColorUtil2::parseLegacy)
                    .toList();

            meta.lore(lore);

            it.setItemMeta(meta);

            inv.setItem(item.getSlot(), it);
        }

        // =========================
        // CLOSE BUTTON
        // =========================
        if (manager.getCloseMaterial() != null) {

            ItemStack close = new ItemStack(manager.getCloseMaterial());
            ItemMeta meta = close.getItemMeta();

            meta.displayName(ColorUtil2.parseLegacy(manager.getCloseName()));

            List<Component> lore = manager.getCloseLore().stream()
                    .map(ColorUtil2::parseLegacy)
                    .toList();

            meta.lore(lore);

            close.setItemMeta(meta);

            inv.setItem(manager.getCloseSlot(), close);
        }

        player.openInventory(inv);
    }
}