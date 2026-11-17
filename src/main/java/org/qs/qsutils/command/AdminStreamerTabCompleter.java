package org.qs.qsutils.command;

import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.qs.qsutils.Qsutils;
import org.qs.qsutils.streamer.StreamerData;

import java.util.ArrayList;
import java.util.List;

public class AdminStreamerTabCompleter implements TabCompleter {

    private final Qsutils plugin;

    public AdminStreamerTabCompleter(Qsutils plugin) {
        this.plugin = plugin;
    }

    @Override
    public List<String> onTabComplete(
            CommandSender sender,
            Command command,
            String alias,
            String[] args
    ) {

        List<String> list = new ArrayList<>();

        // =====================================================
        // ROOT
        // =====================================================

        if (args.length == 1) {

            list.add("edit");
            list.add("create");
            list.add("delete");

            return filter(list, args[0]);
        }

        // =====================================================
        // EDIT / DELETE IDS
        // =====================================================

        if (args.length == 2 &&
                (
                        args[0].equalsIgnoreCase("edit")
                                || args[0].equalsIgnoreCase("delete")
                )) {

            for (StreamerData data :
                    plugin.getStreamerManager()
                            .getStreamers()) {

                list.add(data.id());
            }

            return filter(list, args[1]);
        }

        // =====================================================
        // CREATE PLATFORM
        // /adminstreamer create <owner> <platform>
        // =====================================================

        if (args.length == 3 &&
                args[0].equalsIgnoreCase("create")) {

            list.add("twitch");
            list.add("kick");
            list.add("youtube");
            list.add("tiktok");

            return filter(list, args[2]);
        }

        return list;
    }

    // =====================================================
    // FILTER
    // =====================================================

    private List<String> filter(
            List<String> input,
            String current
    ) {

        List<String> result =
                new ArrayList<>();

        String lower =
                current.toLowerCase();

        for (String s : input) {

            if (s.toLowerCase()
                    .startsWith(lower)) {

                result.add(s);
            }
        }

        return result;
    }
}