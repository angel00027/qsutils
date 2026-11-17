package org.qs.qsutils.action;

import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.qs.qsutils.util.ColorUtil2;

public class MessageAction {

    public static void execute(
            ActionContext context,
            String message
    ) {

        Component parsed = ColorUtil2.parse(
                context.parsePlaceholders(message)
        );

        Player target = context.getTarget();

        if (target != null) {
            target.sendMessage(parsed);
            return;
        }

        Player executor = context.getPlayer();

        if (executor != null) {
            executor.sendMessage(parsed);
            return;
        }

        for (Player online : Bukkit.getOnlinePlayers()) {
            online.sendMessage(parsed);
        }
    }
}