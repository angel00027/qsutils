package org.qs.qsutils.listener;

import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.inventory.ItemStack;
import org.qs.qsutils.Qsutils;

public class ItemStorageGUIListener implements Listener {

    private final Qsutils plugin;

    public ItemStorageGUIListener(Qsutils plugin) {
        this.plugin = plugin;
    }

    @EventHandler
    public void onClick(InventoryClickEvent event) {

        if (!event.getView().getTitle().startsWith("§6Item Storage")) return;

        event.setCancelled(true);

        if (!(event.getWhoClicked() instanceof Player player)) return;

        ItemStack clicked = event.getCurrentItem();

        if (clicked == null || clicked.getType().isAir()) return;

        // =====================================================
        // PAGE
        // =====================================================

        String title = event.getView().getTitle();

        int page = 0;

        try {

            String raw = title
                    .replace("§6Item Storage §7(Page ", "")
                    .replace(")", "");

            page = Integer.parseInt(raw) - 1;

        } catch (Exception ignored) {
        }

        // =====================================================
        // CLOSE
        // =====================================================

        if (clicked.getType() == Material.BARRIER) {
            player.closeInventory();
            return;
        }

        // =====================================================
        // NEXT PAGE
        // =====================================================

        if (clicked.getType() == Material.ARROW) {

            String name = clicked.getItemMeta().getDisplayName();

            if (name.equals("§aSiguiente página")) {
                plugin.getItemStorageGUI().open(player, page + 1);
            }

            if (name.equals("§ePágina anterior")) {
                plugin.getItemStorageGUI().open(player, page - 1);
            }

            return;
        }

        // =====================================================
        // ITEM
        // =====================================================

        if (clicked.getItemMeta() == null) return;

        String displayName = clicked.getItemMeta().getDisplayName();

        if (displayName == null || !displayName.startsWith("§e")) return;

        String id = displayName.replace("§e", "");

        ItemStack item = plugin.getItemStorageManager().getItem(id);

        if (item == null) return;

        ClickType click = event.getClick();

        // =====================================================
        // LEFT CLICK → GIVE
        // =====================================================

        if (click.isLeftClick()) {

            player.getInventory().addItem(item.clone());

            player.sendMessage("§aItem dado: §e" + id);
        }

        // =====================================================
        // RIGHT CLICK → DELETE
        // =====================================================

        if (click.isRightClick()) {

            plugin.getItemStorageManager().removeItem(id);

            player.sendMessage("§cItem eliminado: §e" + id);

            plugin.getItemStorageGUI().open(player, page);
        }
    }
}