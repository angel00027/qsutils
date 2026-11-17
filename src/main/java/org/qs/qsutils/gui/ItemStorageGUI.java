package org.qs.qsutils.gui;

import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemFlag;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.qs.qsutils.Qsutils;

import java.util.ArrayList;
import java.util.List;

public class ItemStorageGUI {

    private final Qsutils plugin;

    private static final int ITEMS_PER_PAGE = 45;

    public ItemStorageGUI(Qsutils plugin) {
        this.plugin = plugin;
    }

    public void open(Player player) {
        open(player, 0);
    }

    public void open(Player player, int page) {

        List<String> ids = new ArrayList<>(
                plugin.getItemStorageManager().getItems()
        );

        int maxPage = Math.max(0,
                (int) Math.ceil((double) ids.size() / ITEMS_PER_PAGE) - 1
        );

        if (page > maxPage) {
            page = maxPage;
        }

        if (page < 0) {
            page = 0;
        }

        Inventory inv = Bukkit.createInventory(
                null,
                54,
                "§6Item Storage §7(Page " + (page + 1) + ")"
        );

        // =====================================================
        // ITEMS
        // =====================================================

        int start = page * ITEMS_PER_PAGE;
        int end = Math.min(start + ITEMS_PER_PAGE, ids.size());

        int slot = 0;

        for (int i = start; i < end; i++) {

            String id = ids.get(i);

            ItemStack item = plugin.getItemStorageManager().getItem(id);
            if (item == null) continue;

            ItemStack display = item.clone();

            ItemMeta meta = display.getItemMeta();

            if (meta != null) {

                meta.setDisplayName("§e" + id);

                List<String> lore = meta.getLore();
                if (lore == null) lore = new ArrayList<>();

                lore.add(" ");
                lore.add("§7▶ §aClick izquierdo §7→ Obtener item");
                lore.add("§7▶ §cClick derecho §7→ Eliminar item");
                lore.add(" ");

                meta.setLore(lore);

                meta.addItemFlags(
                        org.bukkit.inventory.ItemFlag.HIDE_ATTRIBUTES,
                        org.bukkit.inventory.ItemFlag.HIDE_ENCHANTS
                );

                display.setItemMeta(meta);
            }

            inv.setItem(slot++, display);
        }
        // =====================================================
        // PREVIOUS PAGE
        // =====================================================

        if (page > 0) {

            ItemStack previous = new ItemStack(Material.ARROW);

            ItemMeta meta = previous.getItemMeta();

            if (meta != null) {
                meta.setDisplayName("§ePágina anterior");
                previous.setItemMeta(meta);
            }

            inv.setItem(45, previous);
        }

        // =====================================================
        // CLOSE BUTTON
        // =====================================================

        ItemStack close = new ItemStack(Material.BARRIER);

        ItemMeta closeMeta = close.getItemMeta();

        if (closeMeta != null) {
            closeMeta.setDisplayName("§cCerrar");
            close.setItemMeta(closeMeta);
        }

        inv.setItem(49, close);

        // =====================================================
        // NEXT PAGE
        // =====================================================

        if (page < maxPage) {

            ItemStack next = new ItemStack(Material.ARROW);

            ItemMeta meta = next.getItemMeta();

            if (meta != null) {
                meta.setDisplayName("§aSiguiente página");
                next.setItemMeta(meta);
            }

            inv.setItem(53, next);
        }

        player.openInventory(inv);
    }
}