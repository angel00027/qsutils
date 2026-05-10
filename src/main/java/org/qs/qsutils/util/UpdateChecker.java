package org.qs.qsutils.util;

import org.bukkit.Bukkit;
import org.bukkit.ChatColor;
import org.bukkit.Sound;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.plugin.java.JavaPlugin;

import java.io.IOException;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.Scanner;
import java.util.function.Consumer;

public class UpdateChecker implements Listener {

    private final JavaPlugin plugin;
    private final int resourceId;

    public UpdateChecker(JavaPlugin plugin, int resourceId) {
        this.plugin = plugin;
        this.resourceId = resourceId;
    }

    public void checkForUpdates() {
        getLatestVersion(latest -> {
            String current = plugin.getDescription().getVersion();

            if (isNewerVersion(latest, current)) {
                plugin.getLogger().warning("⚠ Hay una nueva versión disponible de " + plugin.getName() + "!");
                plugin.getLogger().warning("➡ Versión actual: " + current);
                plugin.getLogger().warning("➡ Última versión: " + latest);
                plugin.getLogger().warning("🔗 Descarga la actualización en:");
                plugin.getLogger().warning("https://www.spigotmc.org/resources/" + resourceId);
            } else {
                plugin.getLogger().info("✅ Estás usando la última versión de " + plugin.getName() + " (" + current + ")");
            }
        });
    }

    public void getLatestVersion(Consumer<String> consumer) {
        Bukkit.getScheduler().runTaskAsynchronously(plugin, () -> {
            try {
                HttpURLConnection connection = (HttpURLConnection)
                        new URL("https://api.spigotmc.org/legacy/update.php?resource=" + resourceId).openConnection();
                connection.setRequestMethod("GET");
                connection.setConnectTimeout(5000);
                connection.setReadTimeout(5000);

                try (Scanner scanner = new Scanner(connection.getInputStream())) {
                    if (scanner.hasNext()) {
                        consumer.accept(scanner.nextLine().trim());
                    }
                }
            } catch (IOException e) {
                plugin.getLogger().warning("No se pudo verificar actualizaciones en Spigot.");
            }
        });
    }

    @EventHandler
    public void onJoin(PlayerJoinEvent event) {
        Player player = event.getPlayer();
        plugin.getLogger().info("👋 Evento PlayerJoinEvent detectado para " + player.getName());

        Bukkit.getScheduler().runTaskLater(plugin, () -> {
            if (!player.isOnline()) return;
            if (!player.hasPermission("qscrates.admin")) return; // Solo admins reciben avisos

            getLatestVersion(latest -> {
                String current = plugin.getDescription().getVersion();

                if (isNewerVersion(latest, current)) {
                    // ⚠️ Hay una nueva versión disponible
                    player.sendMessage(ChatColor.YELLOW + "⚠ Hay una nueva versión de " + plugin.getName() + " disponible!");
                    player.sendMessage(ChatColor.GRAY + "Actual: " + current + " → Nueva: " + latest);
                    player.sendMessage(ChatColor.AQUA + "Descarga: https://www.spigotmc.org/resources/" + resourceId + "/");

                    player.sendTitle(
                            ChatColor.GOLD + "⚠ Nueva versión disponible!",
                            ChatColor.GRAY + "Actual: " + current + " → Nueva: " + latest,
                            10, 60, 10
                    );
                    player.playSound(player.getLocation(), Sound.BLOCK_NOTE_BLOCK_PLING, 1f, 1.5f);
                } else {
                    // ✅ Está actualizado
                    player.sendMessage(ChatColor.GREEN + "✅ Estás usando la última versión de " + plugin.getName() + " (" + current + ")");
                    player.playSound(player.getLocation(), Sound.ENTITY_EXPERIENCE_ORB_PICKUP, 1f, 1.2f);
                }
            });
        }, 100L); // ⏳ 5 segundos después de entrar
    }

    private boolean isNewerVersion(String latest, String current) {
        try {
            String[] latestParts = latest.replaceAll("[^0-9.]", "").split("\\.");
            String[] currentParts = current.replaceAll("[^0-9.]", "").split("\\.");

            for (int i = 0; i < Math.max(latestParts.length, currentParts.length); i++) {
                int latestNum = i < latestParts.length ? Integer.parseInt(latestParts[i]) : 0;
                int currentNum = i < currentParts.length ? Integer.parseInt(currentParts[i]) : 0;

                if (latestNum > currentNum) return true;
                if (latestNum < currentNum) return false;
            }
        } catch (Exception e) {
            plugin.getLogger().warning("No se pudo comparar versiones correctamente (" + current + " vs " + latest + ")");
        }
        return false;
    }
}
