package org.qs.qsutils.streamer.admin;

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
import org.qs.qsutils.streamer.admin.AdminStreamerSession;
import org.qs.qsutils.streamer.admin.holder.AdminStreamerEditHolder;

public class AdminStreamerEditGUIListener implements Listener {

    private final Qsutils plugin;

    public AdminStreamerEditGUIListener(Qsutils plugin) {
        this.plugin = plugin;
    }

    @EventHandler
    public void onClick(InventoryClickEvent event) {

        if (!(event.getInventory().getHolder()
                instanceof AdminStreamerEditHolder holder)) {
            return;
        }

        if (!(event.getWhoClicked() instanceof Player player)) {
            return;
        }

        event.setCancelled(true);

        ItemStack item = event.getCurrentItem();

        if (item == null || !item.hasItemMeta()) {
            return;
        }

        StreamerData streamer = holder.getStreamer();

        if (streamer == null) {
            return;
        }

        // =====================================================
        // EDIT USER
        // =====================================================

        if (item.getType() == Material.NAME_TAG) {

            AdminStreamerSession session =
                    new AdminStreamerSession(streamer.id());

            session.setStep(SetupStep.EDIT_USER);

            plugin.getAdminStreamerSessionManager()
                    .createSession(
                            player.getUniqueId(),
                            session
                    );

            player.closeInventory();

            player.sendMessage("§aEscribe el nuevo username.");

            sound(player);

            return;
        }

        // =====================================================
        // EDIT URL
        // =====================================================

        if (item.getType() == Material.LIME_WOOL) {

            AdminStreamerSession session =
                    new AdminStreamerSession(streamer.id());

            session.setStep(SetupStep.EDIT_URL);

            plugin.getAdminStreamerSessionManager()
                    .createSession(
                            player.getUniqueId(),
                            session
                    );

            player.closeInventory();

            player.sendMessage("§aEscribe la nueva URL.");

            sound(player);

            return;
        }

        // =====================================================
        // EDIT IMAGE
        // =====================================================

        if (item.getType() == Material.PAINTING) {

            AdminStreamerSession session =
                    new AdminStreamerSession(streamer.id());

            session.setStep(SetupStep.EDIT_IMAGE);

            plugin.getAdminStreamerSessionManager()
                    .createSession(
                            player.getUniqueId(),
                            session
                    );

            player.closeInventory();

            player.sendMessage("§aEscribe la nueva imagen.");

            sound(player);

            return;
        }

        // =====================================================
        // DELETE
        // =====================================================

        if (item.getType() == Material.BARRIER) {

            plugin.getStreamerManager()
                    .removeStreamer(streamer.id());

            player.closeInventory();

            player.sendMessage("§cStreamer eliminado.");

            player.playSound(
                    player.getLocation(),
                    Sound.ENTITY_ITEM_BREAK,
                    1f,
                    1f
            );

            return;
        }
    }

    private void sound(Player player) {

        player.playSound(
                player.getLocation(),
                Sound.UI_BUTTON_CLICK,
                1f,
                1f
        );
    }
}