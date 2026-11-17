package org.qs.qsutils.ads.shop.listener;

import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.inventory.ItemStack;
import org.qs.qsutils.Qsutils;
import org.qs.qsutils.ads.AdDisplay;
import org.qs.qsutils.ads.shop.data.AdImageChatSession;
import org.qs.qsutils.ads.shop.data.AdTimeSession;

public class AdBuyListener implements Listener {

    private final Qsutils plugin;

    public AdBuyListener(Qsutils plugin) {
        this.plugin = plugin;
    }

    @EventHandler
    public void onClick(InventoryClickEvent e) {

        if (!(e.getWhoClicked() instanceof Player player)) return;

        String title = e.getView().getTitle();

        if (!title.startsWith("§6Buy Ad")) return;

        e.setCancelled(true);

        ItemStack item = e.getCurrentItem();
        if (item == null || item.getType() == Material.AIR) return;
        if (!item.hasItemMeta() || !item.getItemMeta().hasDisplayName()) return;

        String name = item.getItemMeta().getDisplayName();

        AdDisplay display = plugin.getAdManager().getDisplay(
                title.replace("§6Buy Ad - ", "")
        );

        if (display == null) return;

        // =========================
        // CUSTOM TIME
        // =========================
        if (name.contains("Custom")) {

            player.closeInventory();
            player.sendMessage("§eEscribe los minutos (ej: 15)");

            AdTimeSession.waiting.put(player.getUniqueId(), display.getId());
            return;
        }

        int minutes;

        // =========================
        // PRESETS
        // =========================
        if (name.contains("10")) minutes = 10;
        else if (name.contains("30")) minutes = 30;
        else if (name.contains("60")) minutes = 60;
        else return;

        double price = display.getPricePerMinute() * minutes;

        // =========================
        // SESSION NORMAL
        // =========================
        AdImageChatSession.waiting.put(
                player.getUniqueId(),
                new AdImageChatSession.Session(
                        display.getId(),
                        minutes,
                        price,
                        false // 👈 NO es custom
                )
        );

        player.closeInventory();
        player.sendMessage("§eEscribe la URL o nombre de la imagen:");
        player.sendMessage("§8Escribe 'cancel' para cancelar.");
    }
}