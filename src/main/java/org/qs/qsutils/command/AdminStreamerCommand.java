package org.qs.qsutils.command;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.qs.qsutils.Qsutils;
import org.qs.qsutils.streamer.StreamerData;

public class AdminStreamerCommand implements CommandExecutor {

    private final Qsutils plugin;

    public AdminStreamerCommand(Qsutils plugin) {
        this.plugin = plugin;
    }

    @Override
    public boolean onCommand(
            CommandSender sender,
            Command command,
            String label,
            String[] args
    ) {

        // =====================================================
        // PLAYER
        // =====================================================

        if (!(sender instanceof Player player)) {

            sender.sendMessage("Only players.");
            return true;
        }

        // =====================================================
        // PERMISSION
        // =====================================================

        if (!player.hasPermission("qsutils.streamer.admin")) {

            player.sendMessage("§cNo permission.");
            return true;
        }

        // =====================================================
        // USAGE
        // =====================================================

        if (args.length < 2) {

            player.sendMessage("§cUsage:");
            player.sendMessage("§7/adminstreamer edit <id>");
            return true;
        }

        // =====================================================
        // EDIT
        // =====================================================

        if (args[0].equalsIgnoreCase("edit")) {

            String id = args[1];

            StreamerData streamer =
                    plugin.getStreamerManager()
                            .getStreamer(id);

            if (streamer == null) {

                player.sendMessage("§cStreamer not found.");
                return true;
            }

            plugin.getAdminStreamerEditGUI()
                    .open(player, streamer);

            return true;
        }

        if (args[0].equalsIgnoreCase("create")) {

            if (args.length < 3) {

                player.sendMessage(
                        "§c/adminstreamer create <owner> <platform>"
                );

                return true;
            }

            String owner = args[1];
            String platform = args[2];

            String id =
                    owner.toLowerCase()
                            + "_"
                            + platform.toLowerCase();

            // =====================================================
            // EXISTS
            // =====================================================

            if (plugin.getStreamerManager().exists(id)) {

                player.sendMessage(
                        "§cStreamer already exists."
                );

                return true;
            }

            // =====================================================
            // CREATE
            // =====================================================

            plugin.getStreamerManager().addStreamer(
                    id,
                    owner,
                    owner,
                    platform,
                    "",
                    ""
            );

            player.sendMessage(
                    "§aStreamer created: §f" + id
            );

            return true;
        }

        // =====================================================
        // UNKNOWN
        // =====================================================

        player.sendMessage("§cUnknown subcommand.");

        return true;
    }
}