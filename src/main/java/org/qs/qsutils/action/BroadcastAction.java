package org.qs.qsutils.action;

import org.bukkit.Bukkit;
import org.qs.qsutils.util.ColorUtil2;

public class BroadcastAction {

    public static void execute(
            ActionContext context,
            String message
    ) {

        Bukkit.broadcast(
                ColorUtil2.parse(message)
        );
    }
}