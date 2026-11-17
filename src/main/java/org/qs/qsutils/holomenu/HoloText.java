package org.qs.qsutils.holomenu;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.minimessage.MiniMessage;
import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;

import java.util.regex.Pattern;

/**
 * Texto para los menús 3D. Acepta a la vez:
 *  - códigos legacy (&a, &l, §c, &#FFAA00)
 *  - MiniMessage (<gradient:#FFD27A:#FF8A1F>, <b>, <#FF8800>, <rainbow>...)
 *  - placeholders de PlaceholderAPI (%player_name%, %vault_eco_balance%...)
 *  - glifos de QSTexturs (:icono:, <glyph:id>, <shift:N>) si está instalado
 */
public final class HoloText {

    private static final MiniMessage MINI = MiniMessage.miniMessage();
    private static final Pattern HEX_AMP = Pattern.compile("[&§]#([A-Fa-f0-9]{6})");

    private HoloText() {
    }

    public static Component parse(String text, Player player) {
        if (text == null || text.isEmpty()) return Component.empty();
        text = placeholders(text, player);
        text = org.qs.qsutils.util.QsTexturs.mini(text);

        if (!text.contains("<")) {
            // Solo legacy: más rápido y 100% fiel
            text = HEX_AMP.matcher(text).replaceAll("&#$1");
            return LegacyComponentSerializer.builder()
                    .character('&')
                    .hexColors()
                    .build()
                    .deserialize(text.replace('§', '&'));
        }

        text = legacyToMini(text);
        try {
            return MINI.deserialize(text);
        } catch (Exception e) {
            return Component.text(text);
        }
    }

    /** Convierte &a, &l, &#RRGGBB... en etiquetas MiniMessage. */
    public static String legacyToMini(String text) {
        if (text == null) return "";
        text = HEX_AMP.matcher(text).replaceAll("<#$1>");
        return text.replace('§', '&')
                .replace("&0", "<black>").replace("&1", "<dark_blue>")
                .replace("&2", "<dark_green>").replace("&3", "<dark_aqua>")
                .replace("&4", "<dark_red>").replace("&5", "<dark_purple>")
                .replace("&6", "<gold>").replace("&7", "<gray>")
                .replace("&8", "<dark_gray>").replace("&9", "<blue>")
                .replace("&a", "<green>").replace("&b", "<aqua>")
                .replace("&c", "<red>").replace("&d", "<light_purple>")
                .replace("&e", "<yellow>").replace("&f", "<white>")
                .replace("&l", "<bold>").replace("&o", "<italic>")
                .replace("&n", "<underlined>").replace("&m", "<strikethrough>")
                .replace("&k", "<obfuscated>").replace("&r", "<reset>");
    }

    public static String plain(String text, Player player) {
        return PlainTextComponentSerializer.plainText().serialize(parse(text, player));
    }

    public static String placeholders(String text, Player player) {
        if (text == null) return "";
        if (player != null) {
            text = text.replace("%player%", player.getName());
            if (Bukkit.getPluginManager().isPluginEnabled("PlaceholderAPI")) {
                try {
                    text = me.clip.placeholderapi.PlaceholderAPI.setPlaceholders(player, text);
                } catch (Throwable ignored) {
                }
            }
        }
        return text;
    }

    /** Ancho aproximado (en bloques) de un texto con escala 1 dentro de un TextDisplay. */
    public static double estimateWidth(String plain, boolean bold) {
        if (plain == null) return 0;
        int longest = 0;
        for (String line : plain.split("\n")) {
            int px = 0;
            for (char c : line.toCharArray()) {
                px += charWidth(c) + (bold ? 1 : 0);
            }
            longest = Math.max(longest, px);
        }
        return longest * 0.025;
    }

    public static int charWidth(char c) {
        // Anchos (incluido el espacio de 1px) de la fuente por defecto de Minecraft
        return switch (c) {
            case 'i', '!', '.', ',', ':', ';', '|', '\'' -> 2;
            case 'l', '`' -> 3;
            case 'I', 't', '[', ']', ' ' -> 4;
            case 'f', 'k', '<', '>', '(', ')', '{', '}', '"', '*' -> 5;
            case '@', '~' -> 7;
            default -> 6;
        };
    }
}
