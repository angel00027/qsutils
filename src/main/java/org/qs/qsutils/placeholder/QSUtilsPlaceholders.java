package org.qs.qsutils.placeholder;

import me.clip.placeholderapi.PlaceholderAPI;
import me.clip.placeholderapi.expansion.PlaceholderExpansion;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import org.qs.qsutils.Qsutils;
import org.qs.qsutils.streamer.StreamerData;
import org.qs.qsutils.streamer.StreamerManager;
import org.qs.qsutils.util.ColorUtil;

import java.util.List;
import java.util.Map;

public class QSUtilsPlaceholders extends PlaceholderExpansion {


    private final Qsutils plugin;

    public QSUtilsPlaceholders(Qsutils plugin) {
        this.plugin = plugin;
    }

    @Override
    public @NotNull String getIdentifier() {
        return "qsutils";
    }

    @Override
    public @NotNull String getAuthor() {
        return "QS";
    }

    @Override
    public @NotNull String getVersion() {
        return "3.2";
    }

    @Override
    public boolean persist() {
        return true;
    }

    @Override
    public boolean canRegister() {
        return true;
    }

    @Override
    public @Nullable String onPlaceholderRequest(Player player, @NotNull String params) {

        if (params.isEmpty()) {
            return "";
        }

        StreamerManager manager = plugin.getStreamerManager();

        // =====================================================
        // TRANSLATE PLACEHOLDERS
        // =====================================================
        if (params.startsWith("upper_")
                || params.startsWith("lower_")
                || params.startsWith("color_")
                || params.startsWith("legacy_")
                || params.startsWith("strip_")
                || params.startsWith("plain_")
                || params.startsWith("raw_")
                || params.startsWith("clean_")
                || params.startsWith("parse_")) {

            String[] parts = params.split("_", 2);

            if (parts.length < 2) {
                return "";
            }

            String mode = parts[0].toLowerCase();
            String target = parts[1];

            String originalPlaceholder = "%" + target + "%";

            String value = PlaceholderAPI.setPlaceholders(player, originalPlaceholder);

            if (value == null
                    || value.isEmpty()
                    || value.equals(originalPlaceholder)) {
                return "";
            }

            switch (mode) {

                case "color":
                case "legacy":
                    return ColorUtil.toLegacy(value);

                case "strip":
                case "plain":
                    return ColorUtil.strip(value);

                case "upper":
                    return value.toUpperCase();

                case "lower":
                    return value.toLowerCase();

                case "raw":
                    return value;

                case "clean":
                    return ColorUtil.toLegacy(ColorUtil.strip(value));

                case "parse":
                    // Parse inicial
                    value = PlaceholderAPI.setPlaceholders(player, value);

                    // Segundo parse por si hay placeholders anidados
                    value = PlaceholderAPI.setPlaceholders(player, value);

                    return value;


                default:
                    return value;
            }
        }

        // =====================================================
        // TOP VOTES
        // =====================================================
        if (params.startsWith("top_votes_")) {

            int pos;

            try {
                pos = Integer.parseInt(params.replace("top_votes_", ""));
            } catch (Exception e) {
                return "0";
            }

            List<Map.Entry<String, Integer>> top = manager.getTopOwners();

            if (pos <= 0 || pos > top.size()) {
                return "N/A";
            }

            Map.Entry<String, Integer> entry = top.get(pos - 1);

            return entry.getKey() + " (" + entry.getValue() + ")";
        }

        // =====================================================
        // TOP OWNER
        // =====================================================
        if (params.startsWith("top_owner_")) {

            int pos;

            try {
                pos = Integer.parseInt(params.replace("top_owner_", ""));
            } catch (Exception e) {
                return "N/A";
            }

            List<Map.Entry<String, Integer>> top = manager.getTopOwners();

            if (pos <= 0 || pos > top.size()) {
                return "N/A";
            }

            return top.get(pos - 1).getKey();
        }

        // =====================================================
        // VOTES OWNER
        // =====================================================
        if (params.startsWith("votes_")) {

            String owner = params.replace("votes_", "");

            return String.valueOf(manager.getTotalVotes(owner));
        }

        // =====================================================
        // STREAM URL
        // =====================================================
        if (params.startsWith("stream_url_")) {

            String owner = params.replace("stream_url_", "");

            StreamerData data = getFirstStreamer(manager, owner);

            return data != null ? data.url() : "N/A";
        }

        // =====================================================
        // STREAM USER
        // =====================================================
        if (params.startsWith("stream_user_")) {

            if (player == null) {
                return "N/A";
            }

            String platform = params.replace("stream_user_", "").toLowerCase();

            List<StreamerData> list =
                    manager.getStreamersByOwner(player.getName());

            for (StreamerData data : list) {

                if (data.platform().equalsIgnoreCase(platform)) {
                    return data.user();
                }
            }

            return "N/A";
        }

        // =====================================================
        // MY VOTES
        // =====================================================
        if (params.equalsIgnoreCase("my_votes")) {

            if (player == null) {
                return "0";
            }

            return String.valueOf(manager.getTotalVotes(player.getName()));
        }

        return null;
    }

    // =====================================================
// SAFE GET STREAMER
// =====================================================
    private StreamerData getFirstStreamer(StreamerManager manager, String owner) {

        for (StreamerData data : manager.getStreamers()) {

            if (data.owner().equalsIgnoreCase(owner)) {
                return data;
            }
        }

        return null;
    }


}
