package org.qs.qsutils.command;

import org.bukkit.command.*;
import org.bukkit.entity.Player;
import org.qs.qsutils.Qsutils;

public class StreamerListCommand implements CommandExecutor {

    private final Qsutils plugin;

    public StreamerListCommand(Qsutils plugin) {
        this.plugin = plugin;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {

        if (!(sender instanceof Player player)) {
            sender.sendMessage("§cSolo jugadores.");
            return true;
        }

        if (!player.hasPermission("qsutils.streamer.view")) {
            player.sendMessage("§cNo tienes permiso.");
            return true;
        }

        plugin.getStreamerListGUI().open(player, 1);

        return true;
    }
}