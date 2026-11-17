package org.qs.qsutils.action;

import org.bukkit.Bukkit;
import org.bukkit.entity.Player;

 public class ConsoleAction {

    public static void execute(ActionContext context, String command) {

        String parsed = command;

        // =====================================================
        // 1. CUSTOM PLACEHOLDERS
        // =====================================================
        parsed = context.parsePlaceholders(parsed);

        // =====================================================
        // 2. PLACEHOLDERAPI (si hay player)
        // =====================================================
        Player player = context.getPlayer();

        if (player != null &&
                Bukkit.getPluginManager().isPluginEnabled("PlaceholderAPI")) {

            parsed = me.clip.placeholderapi.PlaceholderAPI.setPlaceholders(player, parsed);
        }

        // =====================================================
        // 3. EXECUTE COMMAND
        // =====================================================
        Bukkit.dispatchCommand(
                Bukkit.getConsoleSender(),
                parsed
        );
    }
}