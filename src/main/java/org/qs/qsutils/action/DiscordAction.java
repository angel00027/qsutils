package org.qs.qsutils.action;

import org.bukkit.Bukkit;

public class DiscordAction {

    public static void execute(
            ActionContext context,
            String broadcast
    ) {

        Bukkit.dispatchCommand(
                Bukkit.getConsoleSender(),
                "qsutils discord broadcast " + broadcast
        );
    }
}