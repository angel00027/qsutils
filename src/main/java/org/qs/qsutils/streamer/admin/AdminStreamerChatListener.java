package org.qs.qsutils.streamer.admin;

import org.bukkit.Bukkit;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.AsyncPlayerChatEvent;
import org.qs.qsutils.Qsutils;
import org.qs.qsutils.streamer.SetupStep;
import org.qs.qsutils.streamer.admin.AdminStreamerSession;

import java.net.URI;

public class AdminStreamerChatListener implements Listener {

    private final Qsutils plugin;

    public AdminStreamerChatListener(Qsutils plugin) {
        this.plugin = plugin;
    }

    @EventHandler
    public void onChat(AsyncPlayerChatEvent event) {

        var player = event.getPlayer();

        // =====================================================
        // HAS SESSION
        // =====================================================
        if (!plugin.getAdminStreamerSessionManager()
                .hasSession(player.getUniqueId())) {
            return;
        }

        event.setCancelled(true);

        AdminStreamerSession session =
                plugin.getAdminStreamerSessionManager()
                        .getSession(player.getUniqueId());

        String message = event.getMessage().trim();

        // =====================================================
        // CANCEL
        // =====================================================
        if (message.equalsIgnoreCase("cancel")) {

            plugin.getAdminStreamerSessionManager()
                    .removeSession(player.getUniqueId());

            player.sendMessage("§cEdición cancelada.");
            return;
        }

        // =====================================================
        // EDIT IMAGE
        // =====================================================
        if (session.getStep() == SetupStep.EDIT_IMAGE) {

            if (!message.equalsIgnoreCase("skip")) {

                if (!isValidUrl(message)) {
                    player.sendMessage("§cURL inválida.");
                    return;
                }
            }

            String finalImage =
                    message.equalsIgnoreCase("skip")
                            ? ""
                            : message;

            Bukkit.getScheduler().runTask(plugin, () -> {

                plugin.getStreamerManager()
                        .updateImageById(
                                session.getStreamerId(),
                                finalImage
                        );

                player.sendMessage("§aImagen actualizada.");
            });

            plugin.getAdminStreamerSessionManager()
                    .removeSession(player.getUniqueId());

            return;
        }

        // =====================================================
        // EDIT USER
        // =====================================================
        if (session.getStep() == SetupStep.EDIT_USER) {

            if (message.length() < 3
                    || message.length() > 32
                    || message.contains(" ")) {

                player.sendMessage("§cUsername inválido.");
                return;
            }

            Bukkit.getScheduler().runTask(plugin, () -> {

                plugin.getStreamerManager()
                        .updateUserById(
                                session.getStreamerId(),
                                message
                        );

                player.sendMessage("§aUsername actualizado.");
            });

            plugin.getAdminStreamerSessionManager()
                    .removeSession(player.getUniqueId());

            return;
        }

        // =====================================================
        // EDIT URL
        // =====================================================
        if (session.getStep() == SetupStep.EDIT_URL) {

            if (!isValidUrl(message)) {

                player.sendMessage("§cURL inválida.");
                return;
            }

            Bukkit.getScheduler().runTask(plugin, () -> {

                plugin.getStreamerManager()
                        .updateUrlById(
                                session.getStreamerId(),
                                message
                        );

                player.sendMessage("§aURL actualizada.");
            });

            plugin.getAdminStreamerSessionManager()
                    .removeSession(player.getUniqueId());
        }
    }

    // =====================================================
    // URL VALIDATION
    // =====================================================
    private boolean isValidUrl(String url) {

        try {

            URI uri = new URI(url);

            return uri.getScheme() != null
                    && uri.getHost() != null
                    && (
                    url.startsWith("http://")
                            || url.startsWith("https://")
            );

        } catch (Exception e) {

            return false;
        }
    }
}