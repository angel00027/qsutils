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

    // 🔹 MENSAJE SIMPLE
    public void sendMessage(String content) {
        sendJson("{"
                + "\"content\":\"" + escape(content) + "\""
                + "}");
    }

    // 🔹 EMBED COMPLETO
    public void sendEmbed(String title, String description, int color, String footer,
                          String imageUrl, String thumbnailUrl, String authorName) {

        StringBuilder json = new StringBuilder();
        json.append("{\"embeds\":[{");

        // title
        if (title != null && !title.isEmpty()) {
            json.append("\"title\":\"").append(escape(title)).append("\",");
        }

        // description
        if (description != null && !description.isEmpty()) {
            json.append("\"description\":\"").append(escape(description)).append("\",");
        }

        // color
        json.append("\"color\":").append(color).append(",");

        // author
        if (authorName != null && !authorName.isEmpty()) {
            json.append("\"author\":{")
                    .append("\"name\":\"").append(escape(authorName)).append("\"")
                    .append("},");
        }

        // footer
        if (footer != null && !footer.isEmpty()) {
            json.append("\"footer\":{")
                    .append("\"text\":\"").append(escape(footer)).append("\"")
                    .append("},");
        }

        // image
        if (imageUrl != null && !imageUrl.isEmpty()) {
            json.append("\"image\":{")
                    .append("\"url\":\"").append(escape(imageUrl)).append("\"")
                    .append("},");
        }

        // thumbnail
        if (thumbnailUrl != null && !thumbnailUrl.isEmpty()) {
            json.append("\"thumbnail\":{")
                    .append("\"url\":\"").append(escape(thumbnailUrl)).append("\"")
                    .append("},");
        }

        // quitar última coma si existe
        if (json.charAt(json.length() - 1) == ',') {
            json.deleteCharAt(json.length() - 1);
        }

        json.append("}]}");

        sendJson(json.toString());
    }

    // 🔹 CORE REQUEST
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

    // 🔹 ESCAPE JSON
    private String escape(String text) {
        if (text == null) return "";
        return text
                .replace("\\", "\\\\")
                .replace("\"", "\\\"")
                .replace("\n", "\\n");
    }
}