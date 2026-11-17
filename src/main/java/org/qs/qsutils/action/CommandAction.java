package org.qs.qsutils.action;

import org.bukkit.Bukkit;
import org.bukkit.entity.Player;

public class CommandAction {

    public static void execute(ActionContext context, String command) {

        // =====================================================
        // 1. EXECUTOR CONTEXT (si existe player original)
        // =====================================================

        Player executor = context.getPlayer();

        if (executor != null) {

            String parsed = context.parsePlaceholders(command);

            executor.performCommand(parsed);
            return;
        }

        // =====================================================
        // 2. GLOBAL EXECUTION (cada jugador como target)
        // =====================================================

        for (Player target : Bukkit.getOnlinePlayers()) {

            ActionContext targetContext = new ActionContext(
                    context.getPlugin(),
                    null,      // executor = none
                    target     // target real
            );

            String parsed = targetContext.parsePlaceholders(command);

            target.performCommand(parsed);
        }
    }
}