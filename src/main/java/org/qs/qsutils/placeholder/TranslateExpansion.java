package org.qs.qsutils.placeholder;

import me.clip.placeholderapi.PlaceholderAPI;
import me.clip.placeholderapi.expansion.PlaceholderExpansion;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import org.qs.qsutils.util.ColorUtil;

public class TranslateExpansion extends PlaceholderExpansion {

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
        return "1.1";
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

        if (params.isEmpty()) return "";

        String[] parts = params.split("_", 2);
        if (parts.length < 2) return "";

        String mode = parts[0].toLowerCase();
        String target = parts[1];

        String originalPlaceholder = "%" + target + "%";

        String value = PlaceholderAPI.setPlaceholders(player, originalPlaceholder);

        if (value == null || value.isEmpty()) {
            return "";
        }

        switch (mode) {

            // HEX / MiniMessage -> Legacy
            case "color":
            case "legacy":
                return ColorUtil.toLegacy(value);

            // quitar colores
            case "strip":
            case "plain":
                return ColorUtil.strip(value);

            // mayúsculas
            case "upper":
                return value.toUpperCase();

            // minúsculas
            case "lower":
                return value.toLowerCase();

            // devuelve tal cual
            case "raw":
                return value;

            // limpia + legacy
            case "clean":
                return ColorUtil.toLegacy(ColorUtil.strip(value));

            default:
                return value;
        }
    }
}