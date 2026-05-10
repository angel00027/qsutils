package org.qs.qsutils.util;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer;
import net.kyori.adventure.text.minimessage.MiniMessage;

import java.util.regex.Pattern;

public class ColorUtil2 {

    private static final MiniMessage MINI = MiniMessage.miniMessage();
    private static final LegacyComponentSerializer LEGACY =
            LegacyComponentSerializer.legacyAmpersand();

    private static final Pattern HEX_AMPERSAND =
            Pattern.compile("&#([A-Fa-f0-9]{6})");

    // =========================================
    // 🔹 PARSE SEGURO
    // =========================================
    public static Component parse(String text) {
        if (text == null || text.isEmpty()) return Component.empty();

        text = HEX_AMPERSAND.matcher(text).replaceAll("<#$1>");

        boolean looksMini =
                text.contains("<#") ||
                        text.contains("<gradient") ||
                        text.contains("<rainbow>");

        if (looksMini) {
            try {
                return MINI.deserialize(text);
            } catch (Exception ignored) {
                // fallback
            }
        }

        return LEGACY.deserialize(text);
    }


    public static Component parseLegacy(String text) {
        if (text == null) return Component.empty();

        text = HEX_AMPERSAND.matcher(text).replaceAll("<#$1>");

        boolean looksMini =
                text.contains("<#") ||
                        text.contains("<gradient") ||
                        text.contains("<rainbow>");

        if (looksMini) {
            try {
                return MINI.deserialize(text);
            } catch (Exception ignored) {
                // fallback
            }
        }

        return LEGACY.deserialize(text);
    }

    public static String toLegacy(String text) {
        if (text == null) return "";

        text = HEX_AMPERSAND.matcher(text).replaceAll("");
        text = text.replaceAll("&[0-9a-fk-orA-FK-OR]", "");

        return text;
    }

    // =========================================
    // 🔹 DISCORD CLEAN (MEJORADO)
    // =========================================
    public static String toDiscord(String text) {
        if (text == null) return "";

        text = HEX_AMPERSAND.matcher(text).replaceAll("");
        text = text.replaceAll("&[0-9a-fk-orA-FK-OR]", "");
        text = text.replaceAll("<#([A-Fa-f0-9]{6})>", "");

        return text.trim();
    }

    // =========================================
    // 🔹 STRIP (MEJORADO)
    // =========================================
    public static String strip(String text) {
        if (text == null) return "";

        text = HEX_AMPERSAND.matcher(text).replaceAll("");
        text = text.replaceAll("&[0-9a-fk-orA-FK-OR]", "");
        text = text.replaceAll("<[^>]+>", "");

        return text.trim();
    }
}