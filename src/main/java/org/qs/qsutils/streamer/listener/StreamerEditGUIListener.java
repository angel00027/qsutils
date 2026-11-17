package org.qs.qsutils.streamer.listener;

import org.bukkit.Material;
import org.bukkit.Sound;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.inventory.ItemStack;
import org.qs.qsutils.Qsutils;
import org.qs.qsutils.streamer.SetupStep;
import org.qs.qsutils.streamer.StreamerData;
import org.qs.qsutils.streamer.StreamerSetupSession;
import org.qs.qsutils.streamer.holder.StreamerEditHolder;

public class StreamerEditGUIListener implements Listener {

    private final Qsutils plugin;

    public StreamerEditGUIListener(Qsutils plugin) {
        this.plugin = plugin;
    }

    @EventHandler
    public void onClick(InventoryClickEvent event) {

        // =====================================================
        // HOLDER CHECK
        // =====================================================

        if (!(event.getInventory().getHolder() instanceof StreamerEditHolder holder)) {
            return;
        }

        // =====================================================
        // PLAYER CHECK
        // =====================================================

        if (!(event.getWhoClicked() instanceof Player player)) {
            return;
        }

        event.setCancelled(true);

        ItemStack item = event.getCurrentItem();

        if (item == null || !item.hasItemMeta()) {
            return;
        }

        // =====================================================
        // STREAMER
        // =====================================================

        StreamerData streamer = holder.getStreamer();

        if (streamer == null) {

            player.closeInventory();

            player.sendMessage("§cStreamer no encontrado.");

            return;
        }

        String platform = streamer.platform().toLowerCase();

        // =====================================================
        // EDIT USERNAME
        // =====================================================

        if (item.getType() == Material.NAME_TAG) {

            plugin.getStreamerSetupManager().createSession(
                    player.getUniqueId(),
                    new StreamerSetupSession(
                            platform,
                            SetupStep.EDIT_USER
                    )
            );

            player.closeInventory();

            player.sendMessage("§aEscribe el nuevo username.");

            player.playSound(
                    player.getLocation(),
                    Sound.UI_BUTTON_CLICK,
                    1f,
                    1f
            );

            return;
        }

        // =====================================================
        // BACK
        // =====================================================

        if (item.getType() == Material.ARROW) {

            plugin.getStreamerGUI().open(player);

            player.playSound(
                    player.getLocation(),
                    Sound.UI_BUTTON_CLICK,
                    1f,
                    1f
            );

            return;
        }

        // =====================================================
        // EDIT URL
        // =====================================================

        if (item.getType() == Material.LIME_WOOL) {

            plugin.getStreamerSetupManager().createSession(
                    player.getUniqueId(),
                    new StreamerSetupSession(
                            platform,
                            SetupStep.EDIT_URL
                    )
            );

            player.closeInventory();

            player.sendMessage("§aEscribe la nueva URL.");

            player.playSound(
                    player.getLocation(),
                    Sound.UI_BUTTON_CLICK,
                    1f,
                    1f
            );

            return;
        }

        if (item.getType() == Material.PAINTING) {

            StreamerData data = holder.getStreamer();

            plugin.getStreamerSetupManager().createSession(
                    player.getUniqueId(),
                    new StreamerSetupSession(
                            data.platform(),
                            SetupStep.EDIT_IMAGE
                    )
            );

            player.closeInventory();

            player.sendMessage("§aEscribe la nueva URL de imagen o 'skip'.");

            player.playSound(
                    player.getLocation(),
                    Sound.UI_BUTTON_CLICK,
                    1f,
                    1f
            );

            return;
        }

        // =====================================================
        // DELETE STREAMER
        // =====================================================

        if (item.getType() == Material.BARRIER) {

            plugin.getStreamerManager().removeStreamer(
                    streamer.id()
            );

            player.closeInventory();

            player.sendMessage("§cStreamer eliminado.");

            player.playSound(
                    player.getLocation(),
                    Sound.ENTITY_ITEM_BREAK,
                    1f,
                    1f
            );
        }
    }
}