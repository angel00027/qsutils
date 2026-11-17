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

    private String latestVersion = null;
    private boolean isUpdatedChecked = false;

    public UpdateChecker(JavaPlugin plugin, int resourceId) {
        this.plugin = plugin;
        this.resourceId = resourceId;
    }

    public void checkForUpdates() {

        if (!plugin.getConfig().getBoolean("update-checker.enabled", true)) {
            plugin.getLogger().info("UpdateChecker desactivado en config.");
            return;
        }

        fetchLatestVersionFromWeb(latest -> {
            this.latestVersion = latest;
            this.isUpdatedChecked = true;

            String current = plugin.getDescription().getVersion();

            if (isNewerVersion(latest, current)) {
                plugin.getLogger().warning("⚠ Hay una nueva versión disponible de " + plugin.getName() + "!");
                plugin.getLogger().warning("➡ Versión actual: " + current);
                plugin.getLogger().warning("➡ Última versión: " + latest);
                plugin.getLogger().warning("🔗 https://www.spigotmc.org/resources/" + resourceId);
            } else {
                plugin.getLogger().info("✅ Estás usando la última versión de " + plugin.getName());
            }
        });
    }

    private void fetchLatestVersionFromWeb(Consumer<String> consumer) {
        Bukkit.getScheduler().runTaskAsynchronously(plugin, () -> {
            try {
                HttpURLConnection connection = (HttpURLConnection)
                        new URL("https://api.spigotmc.org/legacy/update.php?resource=" + resourceId).openConnection();

                connection.setRequestMethod("GET");
                connection.setConnectTimeout(4000);
                connection.setReadTimeout(4000);

                try (Scanner scanner = new Scanner(connection.getInputStream())) {
                    if (scanner.hasNext()) {
                        String version = scanner.nextLine().trim();

                        Bukkit.getScheduler().runTask(plugin, () -> consumer.accept(version));
                    }
                }

            } catch (IOException e) {
                Bukkit.getScheduler().runTask(plugin, () ->
                        plugin.getLogger().warning("No se pudo verificar actualizaciones en Spigot.")
                );
            }
        });
    }

    @EventHandler
    public void onJoin(PlayerJoinEvent event) {

        if (!plugin.getConfig().getBoolean("update-checker.notify-on-join", true)) {
            return;
        }

        Player player = event.getPlayer();

        if (!player.hasPermission("qsutils.admin")) return;

        Bukkit.getScheduler().runTaskLater(plugin, () -> {

            if (!player.isOnline()) return;
            if (!isUpdatedChecked || latestVersion == null) return;

            String current = plugin.getDescription().getVersion();

            if (isNewerVersion(latestVersion, current)) {

                player.sendMessage(ChatColor.YELLOW + "⚠ Nueva versión disponible de " + plugin.getName());
                player.sendMessage(ChatColor.GRAY + "Actual: " + current + " → Nueva: " + latestVersion);
                player.sendMessage(ChatColor.AQUA + "https://www.spigotmc.org/resources/" + resourceId);

                player.sendTitle(
                        ChatColor.GOLD + "⚠ Update disponible!",
                        ChatColor.GRAY + current + " → " + latestVersion,
                        10, 60, 10
                );

                player.playSound(player.getLocation(),
                        Sound.BLOCK_NOTE_BLOCK_PLING, 1f, 1.5f);

            } else {

                player.sendMessage(ChatColor.GREEN + "✔ Plugin actualizado (" + current + ")");
                player.playSound(player.getLocation(),
                        Sound.ENTITY_EXPERIENCE_ORB_PICKUP, 1f, 1.2f);
            }

        }, 100L);
    }

    private boolean isNewerVersion(String latest, String current) {
        if (latest == null || current == null) return false;

        try {
            String[] l = latest.replaceAll("[^0-9.]", "").split("\\.");
            String[] c = current.replaceAll("[^0-9.]", "").split("\\.");

            for (int i = 0; i < Math.max(l.length, c.length); i++) {

                int ln = i < l.length ? Integer.parseInt(l[i]) : 0;
                int cn = i < c.length ? Integer.parseInt(c[i]) : 0;

                if (ln > cn) return true;
                if (ln < cn) return false;
            }

        } catch (Exception e) {
            plugin.getLogger().warning("Error comparando versiones.");
        }

        return false;
    }
}