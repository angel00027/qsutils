package org.qs.qsutils.command;

import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.configuration.ConfigurationSection;
import org.qs.qsutils.Qsutils;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.stream.Collectors;

public class SchedAdminTabCompleter implements TabCompleter {

    private final Qsutils plugin;

    public SchedAdminTabCompleter(Qsutils plugin) {
        this.plugin = plugin;
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {

        if (!sender.hasPermission("qsutils.scheduler")) {
            return Collections.emptyList();
        }

        if (args.length == 1) {
            return filter(Arrays.asList(
                    "menu", "list", "create", "delete", "toggle", "run", "stop", "reset", "reload"
            ), args[0]);
        }

        List<String> taskKeys = getTaskKeys();

        if (args.length == 2) {
            switch (args[0].toLowerCase()) {
                case "delete", "toggle", "run", "stop", "reset" -> {
                    return filter(taskKeys, args[1]);
                }
            }
        }

        if (args.length == 3 && args[0].equalsIgnoreCase("create")) {
            return filter(Arrays.asList("ONCE", "DAILY", "WEEKLY", "MONTHLY", "INTERVAL", "COUNTDOWN"), args[2]);
        }

        return Collections.emptyList();
    }

    private List<String> getTaskKeys() {
        ConfigurationSection section = plugin.getConfig().getConfigurationSection("scheduler.tasks");
        if (section == null) return new ArrayList<>();
        return new ArrayList<>(section.getKeys(false));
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
