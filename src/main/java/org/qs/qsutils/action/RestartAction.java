package org.qs.qsutils.action;

import com.google.common.io.ByteArrayDataOutput;
import com.google.common.io.ByteStreams;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.qs.qsutils.Qsutils;

public class RestartAction {

    public static void execute(
            ActionContext context,
            String serverName
    ) {

        Qsutils plugin = context.getPlugin();

        Player player = Bukkit.getOnlinePlayers()
                .stream()
                .findFirst()
                .orElse(null);

        if (player == null) {
            return;
        }

        ByteArrayDataOutput out =
                ByteStreams.newDataOutput();

        out.writeUTF("restart");
        out.writeUTF(serverName);

        player.sendPluginMessage(
                plugin,
                "qsutils:main",
                out.toByteArray()
        );
    }
}