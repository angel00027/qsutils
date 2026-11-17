package org.qs.qsutils.discord;

import org.bukkit.Bukkit;
import org.bukkit.scheduler.BukkitRunnable;
import org.qs.qsutils.Qsutils;

import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;

public class DiscordWebhook {

    private final String webhookUrl;

    public DiscordWebhook(String webhookUrl) {
        this.webhookUrl = webhookUrl;
    }

    public void sendMessage(String content) {
        sendJson("{\"content\":\"" + escape(content) + "\"}");
    }

    public void sendEmbed(String title, String description, int color, String footer,
                          String imageUrl, String thumbnailUrl, String authorName) {

        StringBuilder json = new StringBuilder();
        json.append("{\"embeds\":[{");

        boolean first = true;

        first = append(json, first, "title", title);
        first = append(json, first, "description", description);

        json.append(first ? "" : ",")
                .append("\"color\":").append(color);

        first = false;

        if (authorName != null && !authorName.isBlank()) {
            json.append(",\"author\":{\"name\":\"")
                    .append(escape(authorName))
                    .append("\"}");
        }

        if (footer != null && !footer.isBlank()) {
            json.append(",\"footer\":{\"text\":\"")
                    .append(escape(footer))
                    .append("\"}");
        }

        if (imageUrl != null && !imageUrl.isBlank()) {
            json.append(",\"image\":{\"url\":\"")
                    .append(escape(imageUrl))
                    .append("\"}");
        }

        if (thumbnailUrl != null && !thumbnailUrl.isBlank()) {
            json.append(",\"thumbnail\":{\"url\":\"")
                    .append(escape(thumbnailUrl))
                    .append("\"}");
        }

        json.append("}]}");

        sendJson(json.toString());
    }

    // ✔ SAFE APPENDER (evita comas rotas y campos vacíos)
    private boolean append(StringBuilder json, boolean first, String key, String value) {
        if (value == null || value.isBlank()) return first;

        if (!first) json.append(",");

        json.append("\"")
                .append(key)
                .append("\":\"")
                .append(escape(value))
                .append("\"");

        return false;
    }

    private void sendJson(String jsonPayload) {
        new BukkitRunnable() {
            @Override
            public void run() {
                try {
                    URL url = new URL(webhookUrl);
                    HttpURLConnection connection = (HttpURLConnection) url.openConnection();

                    connection.setRequestMethod("POST");
                    connection.setDoOutput(true);
                    connection.setRequestProperty("Content-Type", "application/json");

                    try (OutputStream os = connection.getOutputStream()) {
                        os.write(jsonPayload.getBytes());
                        os.flush();
                    }

                    connection.getInputStream().close();

                } catch (Exception e) {
                    Bukkit.getLogger().warning("[QSUtils] Error enviando webhook: " + e.getMessage());
                }
            }
        }.runTaskAsynchronously(Qsutils.getPlugin(Qsutils.class));
    }

    private String escape(String text) {
        if (text == null) return "";
        return text
                .replace("\\", "\\\\")
                .replace("\"", "\\\"")
                .replace("\n", "\\n");
    }
}