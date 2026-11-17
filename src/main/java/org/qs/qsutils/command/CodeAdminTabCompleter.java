package org.qs.qsutils.command;

import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.qs.qsutils.Qsutils;
import org.qs.qsutils.codes.EventCodeData;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.stream.Collectors;

public class CodeAdminTabCompleter implements TabCompleter {

    private final Qsutils plugin;

    public CodeAdminTabCompleter(Qsutils plugin) {
        this.plugin = plugin;
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {

        if (!sender.hasPermission("qsutils.code.admin")) {
            return Collections.emptyList();
        }

        if (args.length == 1) {
            return filter(Arrays.asList(
                    "menu", "list", "create", "delete",
                    "setreusable", "setmaxuses", "setweight",
                    "setincludeinall", "addaction", "addcode",
                    "resetplayer", "resetevent", "resetall", "reload"
            ), args[0]);
        }

        List<String> eventNames = plugin.getEventCodeManager().getEvents().stream()
                .map(EventCodeData::getEventName)
                .collect(Collectors.toList());

        String sub = args[0].toLowerCase();

        if (args.length == 2) {
            switch (sub) {
                case "delete", "setreusable", "setmaxuses", "setweight",
                     "setincludeinall", "addaction", "addcode", "resetevent" -> {
                    return filter(eventNames, args[1]);
                }
                case "resetplayer" -> {
                    return filter(
                            org.bukkit.Bukkit.getOnlinePlayers().stream()
                                    .map(org.bukkit.entity.Player::getName)
                                    .collect(Collectors.toList()),
                            args[1]
                    );
                }
            }
        }

        if (args.length == 3) {
            switch (sub) {
                case "setreusable", "setincludeinall" -> {
                    return filter(Arrays.asList("true", "false"), args[2]);
                }
                case "setmaxuses" -> {
                    return filter(Arrays.asList("-1", "10", "50", "100", "500", "1000"), args[2]);
                }
                case "setweight" -> {
                    return filter(Arrays.asList("1", "2", "5", "10", "20"), args[2]);
                }
                case "resetplayer" -> {
                    return filter(eventNames, args[2]);
                }
            }
        }

        return Collections.emptyList();
    }

    private List<String> filter(List<String> list, String input) {
        if (list == null) return Collections.emptyList();
        if (input == null || input.isEmpty()) return list;

        String lower = input.toLowerCase();
        return list.stream()
                .filter(s -> s.toLowerCase().startsWith(lower))
                .limit(20)
                .collect(Collectors.toList());
    }
}
