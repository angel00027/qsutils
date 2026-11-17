package org.qs.qsutils.action;

import net.kyori.adventure.title.Title;
import org.bukkit.entity.Player;
import org.qs.qsutils.util.ColorUtil2;

public class TitleAction {

    public static void execute(
            ActionContext context,
            String data
    ) {

        Player player = context.getPlayer();

        if (player == null) {
            return;
        }

        String[] split = data.split(";");

        String title = split.length > 0 ? split[0] : "";
        String subtitle = split.length > 1 ? split[1] : "";

        player.showTitle(
                Title.title(
                        ColorUtil2.parse(title),
                        ColorUtil2.parse(subtitle)
                )
        );
    }
}