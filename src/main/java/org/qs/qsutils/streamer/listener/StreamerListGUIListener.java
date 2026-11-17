package org.qs.qsutils.streamer.listener;

import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.persistence.PersistentDataType;
import org.qs.qsutils.Qsutils;
import org.qs.qsutils.streamer.holder.StreamerListHolder;

public class StreamerListGUIListener implements Listener {

    private final Qsutils plugin;

    public StreamerListGUIListener(Qsutils plugin) {
        this.plugin = plugin;
    }

    @EventHandler
    public void onClick(InventoryClickEvent event) {

        if (!(event.getWhoClicked() instanceof Player player)) return;

        if (!(event.getView().getTopInventory().getHolder()
                instanceof StreamerListHolder)) return;

        event.setCancelled(true);

        ItemStack item = event.getCurrentItem();
        if (item == null || item.getType().isAir()) return;

        // =====================================================
        // BACK
        // =====================================================
        if (item.getType() == Material.ARROW &&
                item.getItemMeta().getDisplayName().contains("Regresar")) {

            player.closeInventory();
            player.playSound(player.getLocation(),
                    org.bukkit.Sound.UI_BUTTON_CLICK, 1f, 1f);

            return;
        }

        // =====================================================
        // NEXT PAGE
        // =====================================================
        if (item.getType() == Material.ARROW &&
                item.getItemMeta().getDisplayName().contains("Siguiente")) {

            // aquí podrías guardar página en metadata o session
            plugin.getStreamerListGUI().open(player, 1);
            return;
        }

        // =====================================================
        // OPEN PROFILE
        // =====================================================
        if (item.getType() != Material.PLAYER_HEAD) return;
        if (!item.hasItemMeta()) return;

        NamespacedKey key =
                new NamespacedKey(plugin, "streamer_owner");

        String owner = item.getItemMeta()
                .getPersistentDataContainer()
                .get(key, PersistentDataType.STRING);

        if (owner == null) return;

        player.closeInventory();

        plugin.getStreamerProfileGUI().open(player, owner);
    }
}