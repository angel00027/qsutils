package org.qs.qsutils.ads.shop.listener;

import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.AsyncPlayerChatEvent;
import org.qs.qsutils.Qsutils;
import org.qs.qsutils.ads.AdDisplay;
import org.qs.qsutils.ads.shop.data.AdImageChatSession;

import java.io.File;
import java.util.UUID;

public class AdImageChatListener implements Listener {

    private final Qsutils plugin;

    public AdImageChatListener(Qsutils plugin) {
        this.plugin = plugin;
    }

    @EventHandler
    public void onChat(AsyncPlayerChatEvent e) {

        Player player = e.getPlayer();
        UUID uuid = player.getUniqueId();

        AdImageChatSession.Session session =
                AdImageChatSession.waiting.get(uuid);

        if (session == null) return;

        e.setCancelled(true);

        String input = e.getMessage();

        // =========================
        // CANCEL
        // =========================
        if (input.equalsIgnoreCase("cancel")) {
            AdImageChatSession.waiting.remove(uuid);
            player.sendMessage("§cCompra cancelada.");
            return;
        }

        Bukkit.getScheduler().runTask(plugin, () -> {

            try {
                String finalImage;

                File folder = new File(plugin.getDataFolder(), "images");
                if (!folder.exists()) folder.mkdirs();

                // =========================
                // URL IMAGE → DOWNLOAD
                // =========================
                if (input.startsWith("http://") || input.startsWith("https://")) {

                    finalImage = "ad_" + UUID.randomUUID() + ".png";

                    java.net.URL url = new java.net.URL(input);

                    try (java.io.InputStream in = url.openStream()) {
                        java.nio.file.Files.copy(
                                in,
                                new File(folder, finalImage).toPath(),
                                java.nio.file.StandardCopyOption.REPLACE_EXISTING
                        );
                    }

                } else {

                    File file = new File(folder, input);

                    if (!file.exists()) {
                        player.sendMessage("§cLa imagen no existe.");
                        return;
                    }

                    finalImage = input;
                }

                // =========================
                // CHECK DISPLAY
                // =========================
                AdDisplay display =
                        plugin.getAdManager().getDisplay(session.displayId);

                if (display == null) {
                    player.sendMessage("§cDisplay no encontrado.");
                    return;
                }

                // =========================
                // 💰 COBRAR AQUÍ (IMPORTANTE)
                // =========================
                double price = session.price;

                if (plugin.getEconomy() != null) {
                    if (!plugin.getEconomy().withdrawPlayer(player, price).transactionSuccess()) {
                        player.sendMessage("§cNo tienes suficiente dinero.");
                        return;
                    }
                }

                // =========================
                // APPLY IMAGE
                // =========================
                display.getImages().add(finalImage);

                // 🔥 CREAR COMPRA (ESTO FALTABA)
                plugin.getAdShopManager().buyAd(
                        player.getName(),
                        display,
                        finalImage,
                        session.minutes,
                        price
                );


                plugin.getAdManager().saveDisplays();
                plugin.getAdShopManager().save(); // 🔥 ESTE TE FALTABA
                plugin.getAdManager().clearFrames(display);
                plugin.getAdManager().renderDisplay(display);

                AdImageChatSession.waiting.remove(uuid);

                player.sendMessage("§aImagen añadida correctamente al anuncio!");
                player.sendMessage("§7Pagaste: §a$" + price);

            } catch (Exception ex) {
                player.sendMessage("§cError al cargar imagen.");
                ex.printStackTrace();
            }
        });
    }
}