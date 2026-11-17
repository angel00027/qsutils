package org.qs.qsutils.command;

import org.bukkit.Bukkit;
import org.bukkit.command.*;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.List;

public class PointsTabCompleter implements TabCompleter {

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {

        List<String> list = new ArrayList<>();

        // =====================================================
        // MAIN COMMANDS (FILTERED BY PERMISSION)
        // =====================================================
        if (args.length == 1) {

            list.add("info");

            if (sender.hasPermission("qsutils.points.give")) list.add("give");
            if (sender.hasPermission("qsutils.points.take")) list.add("take");
            if (sender.hasPermission("qsutils.points.set")) list.add("set");

            list.add("top");

            return filter(list, args[0]);
        }

        String sub = args[0].toLowerCase();

        // =====================================================
        // PLAYER ARGUMENT
        // =====================================================
        if (args.length == 2) {

            if (sub.equals("give") ||
                    sub.equals("take") ||
                    sub.equals("set") ||
                    sub.equals("info")) {

                for (Player p : Bukkit.getOnlinePlayers()) {
                    list.add(p.getName());
                }

                return filter(list, args[1]);
            }
        }

        // =====================================================
        // AMOUNT ARGUMENT
        // =====================================================
        if (args.length == 3) {

            if (sub.equals("give") ||
                    sub.equals("take") ||
                    sub.equals("set")) {

                return filter(List.of("1", "10", "50", "100", "1000"), args[2]);
            }
        }

        return new ArrayList<>();
    }

    // =====================================================
    // FILTER
    // =====================================================
    private List<String> filter(List<String> list, String input) {

        if (input == null || input.isEmpty()) return list;

        String lower = input.toLowerCase();

        List<String> result = new ArrayList<>();

        for (String s : list) {
            if (s.toLowerCase().startsWith(lower)) {
                result.add(s);
            }
        }

        return result;
    }
}