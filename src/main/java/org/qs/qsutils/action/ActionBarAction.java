package org.qs.qsutils.action;

import org.bukkit.entity.Player;
import org.qs.qsutils.util.ColorUtil2;

public class ActionBarAction {

    public static void execute(
            ActionContext context,
            String message
    ) {

        Player player = context.getPlayer();

        if (player == null) {
            return;
        }

        player.sendActionBar(
                ColorUtil2.parse(context.parsePlaceholders(message))
        );
    }
}