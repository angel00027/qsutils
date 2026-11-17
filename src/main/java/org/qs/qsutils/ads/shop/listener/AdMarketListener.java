package org.qs.qsutils.ads.shop.listener;

import org.bukkit.Material;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.qs.qsutils.Qsutils;
import org.qs.qsutils.ads.AdDisplay;
import org.qs.qsutils.ads.shop.AdBuyGui;
import org.qs.qsutils.ads.shop.AdMarketGui;
import org.qs.qsutils.ads.shop.AdMarketHolder;

public class AdMarketListener implements Listener {

    private final Qsutils plugin;

    public AdMarketListener(Qsutils plugin) {
        this.plugin = plugin;
    }

    @EventHandler
    public void onClick(InventoryClickEvent e) {

        if (!(e.getWhoClicked() instanceof Player player)) return;

        if (!(e.getInventory().getHolder() instanceof AdMarketHolder holder)) return;

        e.setCancelled(true);

        ItemStack item = e.getCurrentItem();
        if (item == null || item.getType() == Material.AIR) return;

        ItemMeta meta = item.getItemMeta();
        if (meta == null || !meta.hasDisplayName()) return;

        String name = meta.getDisplayName();


        if (item.getType() == Material.BARRIER &&
                meta.hasDisplayName() &&
                meta.getDisplayName().equals("§cCerrar menú")) {

            player.closeInventory();
            return;
        }

        // NAVIGATION
        if (name.contains("Siguiente")) {
            AdMarketGui.open(plugin, player, holder.getCategory(), holder.getPage() + 1);
            return;
        }

        if (name.contains("Anterior")) {
            AdMarketGui.open(plugin, player, holder.getCategory(), holder.getPage() - 1);
            return;
        }

        // BUY ITEM
        String displayId = name.replace("§e", "");

        AdDisplay display = plugin.getAdManager().getDisplay(displayId);
        if (display == null) return;

        player.closeInventory();
        AdBuyGui.open(plugin, player, display);
    }
}