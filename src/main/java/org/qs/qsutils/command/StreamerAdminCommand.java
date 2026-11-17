package org.qs.qsutils.command;

import org.bukkit.command.*;
import org.bukkit.entity.Player;
import org.qs.qsutils.Qsutils;

public class StreamerAdminCommand implements CommandExecutor {

    private final Qsutils plugin;

    public StreamerAdminCommand(Qsutils plugin) {
        this.plugin = plugin;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {

        if (!(sender instanceof Player player)) {
            sender.sendMessage("§cSolo jugadores.");
            return true;
        }

        if (!player.hasPermission("qsutils.streamer.user")) {
            player.sendMessage("§cNo tienes permiso.");
            return true;
        }

        // Aquí tu GUI de ADMIN
        plugin.getStreamerGUI().open(player);

        return true;
    }
}