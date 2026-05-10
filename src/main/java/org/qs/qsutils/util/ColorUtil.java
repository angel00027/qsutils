package org.qs.qsutils.util;

import net.md_5.bungee.api.ChatColor;

import java.awt.Color;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class ColorUtil {

    // Detecta formato HEX de Minecraft: §x§R§R§G§G§B§B
    private static final Pattern HEX_PATTERN = Pattern.compile("§x(§[0-9A-Fa-f]){6}");

    /**
     * Convierte colores HEX a colores legacy compatibles
     */
    public static String toLegacy(String text) {
        if (text == null || text.isEmpty()) return "";

        Matcher matcher = HEX_PATTERN.matcher(text);
        StringBuffer buffer = new StringBuffer();

        while (matcher.find()) {
            String hexFull = matcher.group();

            // Extraer FFAA00 desde §x§F§F§A§A§0§0
            StringBuilder hex = new StringBuilder();
            for (int i = 2; i < hexFull.length(); i += 2) {
                hex.append(hexFull.charAt(i + 1));
            }

            Color color = Color.decode("#" + hex.toString());
            ChatColor closest = getClosestColor(color);

            matcher.appendReplacement(buffer, closest.toString());
        }

        matcher.appendTail(buffer);

        return buffer.toString();
    }

    /**
     * Quita todos los colores
     */
    public static String strip(String text) {
        if (text == null) return "";
        return ChatColor.stripColor(text);
    }

    /**
     * Busca el color legacy más cercano
     */
    private static ChatColor getClosestColor(Color color) {

        ChatColor[] colors = {
                ChatColor.BLACK,
                ChatColor.DARK_BLUE,
                ChatColor.DARK_GREEN,
                ChatColor.DARK_AQUA,
                ChatColor.DARK_RED,
                ChatColor.DARK_PURPLE,
                ChatColor.GOLD,
                ChatColor.GRAY,
                ChatColor.DARK_GRAY,
                ChatColor.BLUE,
                ChatColor.GREEN,
                ChatColor.AQUA,
                ChatColor.RED,
                ChatColor.LIGHT_PURPLE,
                ChatColor.YELLOW,
                ChatColor.WHITE
        };

        ChatColor closest = ChatColor.WHITE;
        double minDistance = Double.MAX_VALUE;

        for (ChatColor chatColor : colors) {

            Color c = chatColor.getColor();
            if (c == null) continue;

            double distance = Math.pow(color.getRed() - c.getRed(), 2)
                    + Math.pow(color.getGreen() - c.getGreen(), 2)
                    + Math.pow(color.getBlue() - c.getBlue(), 2);

            if (distance < minDistance) {
                minDistance = distance;
                closest = chatColor;
            }
        }

        return closest;
    }
}