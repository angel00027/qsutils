package org.qs.qsutils.command;

import org.bukkit.Bukkit;
import org.bukkit.command.*;
import org.bukkit.entity.Player;
import org.qs.qsutils.Qsutils;
import org.qs.qsutils.codes.EventCodeManager;
import org.qs.qsutils.util.MessageManager;

public class PointsCommand implements CommandExecutor {

    private final EventCodeManager manager;
    private final MessageManager messages;

    public PointsCommand(Qsutils plugin) {
        this.manager = plugin.getEventCodeManager();
        this.messages = plugin.getMessageManager();
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {

        // =====================================================
        // HELP
        // =====================================================
        if (args.length == 0) {

            messages.getComponentList("points.help")
                    .forEach(sender::sendMessage);

            return true;
        }

        // =====================================================
        // INFO SELF
        // =====================================================
        if (args[0].equalsIgnoreCase("info")) {

            Player target;

            if (args.length >= 2) {
                target = Bukkit.getPlayer(args[1]);
            } else {

                if (!(sender instanceof Player player)) {
                    sender.sendMessage("Only players.");
                    return true;
                }

                target = player;
            }

            if (target == null) {
                sender.sendMessage(messages.getComponent("points.player_not_found"));
                return true;
            }

            int points = manager.getPoints(target.getName());

            messages.getComponentList(
                    "points.info",
                    "%player%", target.getName(),
                    "%points%", String.valueOf(points)
            ).forEach(sender::sendMessage);

            return true;
        }

        // =====================================================
        // GIVE
        // =====================================================
        if (args[0].equalsIgnoreCase("give")) {

            if (!sender.hasPermission("qsutils.points.give")) {
                sender.sendMessage(messages.getComponent("points.no_permission"));
                return true;
            }

            if (args.length < 3) {
                messages.getComponentList("points.usage")
                        .forEach(sender::sendMessage);
                return true;
            }

            Player target = Bukkit.getPlayer(args[1]);

            if (target == null) {
                sender.sendMessage(messages.getComponent("points.player_not_found"));
                return true;
            }

            int amount;

            try {
                amount = Integer.parseInt(args[2]);
            } catch (Exception e) {
                sender.sendMessage(messages.getComponent("points.invalid_number"));
                return true;
            }

            manager.addPoints(target.getName(), amount);

            messages.getComponentList(
                    "points.given",
                    "%player%", target.getName(),
                    "%amount%", String.valueOf(amount)
            ).forEach(sender::sendMessage);

            return true;
        }

        // =====================================================
        // TAKE
        // =====================================================
        if (args[0].equalsIgnoreCase("take")) {

            if (!sender.hasPermission("qsutils.points.take")) {
                sender.sendMessage(messages.getComponent("points.no_permission"));
                return true;
            }

            if (args.length < 3) {
                messages.getComponentList("points.usage")
                        .forEach(sender::sendMessage);
                return true;
            }

            Player target = Bukkit.getPlayer(args[1]);

            if (target == null) {
                sender.sendMessage(messages.getComponent("points.player_not_found"));
                return true;
            }

            int amount;

            try {
                amount = Integer.parseInt(args[2]);
            } catch (Exception e) {
                sender.sendMessage(messages.getComponent("points.invalid_number"));
                return true;
            }

            manager.removePoints(target.getName(), amount);

            messages.getComponentList(
                    "points.taken",
                    "%player%", target.getName(),
                    "%amount%", String.valueOf(amount)
            ).forEach(sender::sendMessage);

            return true;
        }

        // =====================================================
        // SET
        // =====================================================
        if (args[0].equalsIgnoreCase("set")) {

            if (!sender.hasPermission("qsutils.points.set")) {
                sender.sendMessage(messages.getComponent("points.no_permission"));
                return true;
            }

            if (args.length < 3) {
                messages.getComponentList("points.usage")
                        .forEach(sender::sendMessage);
                return true;
            }

            Player target = Bukkit.getPlayer(args[1]);

            if (target == null) {
                sender.sendMessage(messages.getComponent("points.player_not_found"));
                return true;
            }

            int amount;

            try {
                amount = Integer.parseInt(args[2]);
            } catch (Exception e) {
                sender.sendMessage(messages.getComponent("points.invalid_number"));
                return true;
            }

            manager.setPoints(target.getName(), amount);

            messages.getComponentList(
                    "points.set",
                    "%player%", target.getName(),
                    "%amount%", String.valueOf(amount)
            ).forEach(sender::sendMessage);

            return true;
        }

        sender.sendMessage(messages.getComponent("points.unknown"));
        return true;
    }
}