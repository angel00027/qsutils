package org.qs.qsutils.streamer.listener;

import org.bukkit.Bukkit;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.AsyncPlayerChatEvent;
import org.qs.qsutils.Qsutils;
import org.qs.qsutils.streamer.SetupStep;
import org.qs.qsutils.streamer.StreamerSetupSession;

import java.net.URI;

public class StreamerSetupListener implements Listener {

    private final Qsutils plugin;

    public StreamerSetupListener(Qsutils plugin) {
        this.plugin = plugin;
    }

    @EventHandler
    public void onChat(AsyncPlayerChatEvent event) {

        var player = event.getPlayer();

        if (!plugin.getStreamerSetupManager()
                .hasSession(player.getUniqueId())) {
            return;
        }

        event.setCancelled(true);

        StreamerSetupSession session =
                plugin.getStreamerSetupManager()
                        .getSession(player.getUniqueId());

        String message = event.getMessage().trim();

        // =====================================================
        // CANCEL
        // =====================================================
        if (message.equalsIgnoreCase("cancel")) {

            plugin.getStreamerSetupManager()
                    .removeSession(player.getUniqueId());

            player.sendMessage("§cConfiguración cancelada.");
            return;
        }

        // =====================================================
        // USER
        // =====================================================
        if (session.getStep() == SetupStep.USER) {

            if (message.length() < 3 || message.length() > 32 || message.contains(" ")) {
                player.sendMessage("§cUsername inválido.");
                return;
            }

            session.setUser(message);
            session.setStep(SetupStep.URL);

            player.sendMessage("§aAhora escribe la URL de tu stream.");
            player.sendMessage("§7Escribe §ccancel §7para cancelar.");
            return;
        }

        // =====================================================
        // URL
        // =====================================================
        if (session.getStep() == SetupStep.URL) {

            if (!isValidUrl(message)) {
                player.sendMessage("§cURL inválida.");
                return;
            }

            session.setUrl(message); // 👈 IMPORTANTE (necesitas este campo)

            session.setStep(SetupStep.IMAGE);

            player.sendMessage("§aAhora envía una imagen (opcional).");
            player.sendMessage("§7Escribe §eskip §7para omitir.");
            return;
        }

        // =====================================================
        // IMAGE (NUEVO)
        // =====================================================
        if (session.getStep() == SetupStep.IMAGE) {

            String image = "";

            if (!message.equalsIgnoreCase("skip")) {

                if (!isValidUrl(message)) {
                    player.sendMessage("§cURL de imagen inválida.");
                    return;
                }

                image = message;
            }

            String id = player.getName().toLowerCase()
                    + "_" + session.getPlatform().toLowerCase();

            String finalImage = image;

            Bukkit.getScheduler().runTask(plugin, () -> {

                plugin.getStreamerManager().addStreamer(
                        id,
                        player.getName(),
                        session.getUser(),
                        session.getPlatform(),
                        session.getUrl(),
                        finalImage
                );

                player.sendMessage("§aStreamer registrado correctamente.");
            });

            plugin.getStreamerSetupManager()
                    .removeSession(player.getUniqueId());

            return;
        }


            // =====================================================
            // EDIT IMAGE
            // =====================================================
        if (session.getStep() == SetupStep.EDIT_IMAGE) {

            if (message.equalsIgnoreCase("skip")) {

                Bukkit.getScheduler().runTask(plugin, () -> {

                    plugin.getStreamerManager().updateImage(
                            player.getName(),
                            session.getPlatform(),
                            ""
                    );

                    player.sendMessage("§aImagen eliminada.");
                });

            } else {

                if (!isValidUrl(message)) {
                    player.sendMessage("§cURL inválida.");
                    return;
                }

                Bukkit.getScheduler().runTask(plugin, () -> {

                    plugin.getStreamerManager().updateImage(
                            player.getName(),
                            session.getPlatform(),
                            message
                    );

                    player.sendMessage("§aImagen actualizada.");
                });
            }

            plugin.getStreamerSetupManager()
                    .removeSession(player.getUniqueId());

            return;
        }

        // =====================================================
        // EDIT USER
        // =====================================================
        if (session.getStep() == SetupStep.EDIT_USER) {

            if (message.length() < 3 || message.length() > 32 || message.contains(" ")) {
                player.sendMessage("§cUsername inválido.");
                return;
            }

            Bukkit.getScheduler().runTask(plugin, () -> {

                plugin.getStreamerManager().updateUser(
                        player.getName(),
                        session.getPlatform(),
                        message
                );

                player.sendMessage("§aUsername actualizado.");
            });

            plugin.getStreamerSetupManager()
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

                plugin.getStreamerManager().updateUrl(
                        player.getName(),
                        session.getPlatform(),
                        message
                );

                player.sendMessage("§aURL actualizada.");
            });

            plugin.getStreamerSetupManager()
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
                    && (url.startsWith("http://") || url.startsWith("https://"));

        } catch (Exception e) {
            return false;
        }
    }


}