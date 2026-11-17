package org.qs.qsutils.shop;

import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.inventory.ItemStack;
import org.qs.qsutils.Qsutils;

public class ShopListener implements Listener {

    private final Qsutils plugin;

    public ShopListener(Qsutils plugin) {
        this.plugin = plugin;
    }

    @EventHandler
    public void onClick(InventoryClickEvent e) {

        if (!(e.getView().getTopInventory().getHolder() instanceof ShopHolder)) return;

        e.setCancelled(true);

        if (!(e.getWhoClicked() instanceof Player player)) return;

        ItemStack item = e.getCurrentItem();
        if (item == null || item.getType() == Material.AIR) return;

        int slot = e.getRawSlot();

        var manager = plugin.getEventCodeManager();

        // =========================
        // CLOSE BUTTON (FROM MANAGER)
        // =========================
        if (slot == manager.getCloseSlot()) {
            player.closeInventory();
            return;
        }

        // =========================
        // BUY ITEM
        // =========================
        ShopItem shopItem = manager.getShopItemBySlot(slot);

        if (shopItem == null) return;

        boolean success = manager.buyItem(player, shopItem.getId());

        if (!success) {
            player.sendMessage("§cNo tienes puntos suficientes o item inválido.");
            return;
        }

        player.sendMessage("§aCompra realizada!");
        player.closeInventory();
    }
}