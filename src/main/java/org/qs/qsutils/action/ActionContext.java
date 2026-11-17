package org.qs.qsutils.action;

import me.clip.placeholderapi.PlaceholderAPI;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.qs.qsutils.Qsutils;

import java.util.HashMap;
import java.util.Map;

public class ActionContext {

    private final Qsutils plugin;
    private final Player player;
    private final Player target;

    // CUSTOM PLACEHOLDERS
    private final Map<String, String> placeholders =
            new HashMap<>();

    public ActionContext(
            Qsutils plugin,
            Player player,
            Player target
    ) {

        this.plugin = plugin;
        this.player = player;
        this.target = target;
    }

    public Qsutils getPlugin() {
        return plugin;
    }

    public Player getPlayer() {
        return player;
    }

    public Player getTarget() {
        return target;
    }

    // =========================================================
    // CUSTOM PLACEHOLDERS
    // =========================================================

    public void addPlaceholder(String key, String value) {

        placeholders.put(key, value);
    }

    // =========================================================
    // PLACEHOLDERS
    // =========================================================

    public String parsePlaceholders(String text) {

        if (text == null || text.isEmpty()) {
            return "";
        }

        // =========================================================
        // CUSTOM PLACEHOLDERS
        // =========================================================

        for (Map.Entry<String, String> entry
                : placeholders.entrySet()) {

            text = text.replace(
                    entry.getKey(),
                    entry.getValue()
            );
        }

        String prefix = "%qsutils_countdown_";

        int start;

        // =========================================================
        // COUNTDOWN PLACEHOLDERS
        // =========================================================

        while ((start = text.indexOf(prefix)) != -1) {

            int end = text.indexOf(
                    "%",
                    start + prefix.length()
            );

            if (end == -1) {
                break;
            }

            String key =
                    text.substring(
                            start + prefix.length(),
                            end
                    );

            String value =
                    plugin.getSchedulerManager()
                            .getCountdownFormatted(key);

            if (value == null) {
                value = "0s";
            }

            String placeholder =
                    text.substring(start, end + 1);

            text = text.replace(
                    placeholder,
                    value
            );
        }

        // =========================================================
        // PLAYER PLACEHOLDERS
        // =========================================================

        Player p = (target != null)
                ? target
                : player;

        if (p != null) {

            text = text.replace(
                    "%player_name%",
                    p.getName()
            );

            text = text.replace(
                    "%player%",
                    p.getName()
            );
        }

        // =========================================================
        // PLACEHOLDERAPI
        // =========================================================

        if (p != null &&
                Bukkit.getPluginManager()
                        .isPluginEnabled("PlaceholderAPI")) {

            text = PlaceholderAPI
                    .setPlaceholders(p, text);
        }

        return text;
    }
}