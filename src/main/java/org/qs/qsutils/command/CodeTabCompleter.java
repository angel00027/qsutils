package org.qs.qsutils.command;

import org.bukkit.Bukkit;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;
import org.qs.qsutils.codes.EventCodeData;
import org.qs.qsutils.codes.EventCodeManager;

import java.util.*;
import java.util.stream.Collectors;

public class CodeTabCompleter implements TabCompleter {

    private final EventCodeManager manager;

    public CodeTabCompleter(EventCodeManager manager) {
        this.manager = manager;
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {

        // =====================================================
        // ROOT COMMANDS (PERMISSIONS)
        // =====================================================
        if (args.length == 1) {
            List<String> cmds = new ArrayList<>();

            if (sender.hasPermission("qsutils.code.admin")) {
                cmds.add("generate");
                cmds.add("generateall");
                cmds.add("remove");
            }

            if (sender.hasPermission("qsutils.code.use")) {
                cmds.add("use");
            }

            if (sender.hasPermission("qsutils.code.shop")) {
                cmds.add("shop");
            }

            if (sender.hasPermission("qsutils.code.list")) {
                cmds.add("list");
            }

            return filter(cmds, args[0]);
        }

        String sub = args[0].toLowerCase();

        // =====================================================
        // GENERATE <player> <event|all> <amount>
        // =====================================================
        if (sub.equals("generate")) {
            if (!sender.hasPermission("qsutils.code.admin")) {
                return Collections.emptyList();
            }

            if (args.length == 2) {
                return filter(
                        Bukkit.getOnlinePlayers()
                                .stream()
                                .map(Player::getName)
                                .collect(Collectors.toList()),
                        args[1]
                );
            }

            if (args.length == 3) {
                List<String> events = manager.getEvents()
                        .stream()
                        .map(EventCodeData::getEventName)
                        .collect(Collectors.toList());

                events = new ArrayList<>(events);
                events.add("all");

                return filter(events, args[2]);
            }

            if (args.length == 4) {
                return filter(Arrays.asList("1", "2", "5", "10", "20", "50"), args[3]);
            }
        }

        // =====================================================
        // REMOVE <all|player> [code|event]
        // =====================================================
        if (sub.equals("remove")) {
            if (!sender.hasPermission("qsutils.code.admin")) {
                return Collections.emptyList();
            }

            // Segundo argumento: /code remove <all|jugador>
            if (args.length == 2) {
                List<String> suggestions = new ArrayList<>();
                suggestions.add("all");

                for (Player p : Bukkit.getOnlinePlayers()) {
                    suggestions.add(p.getName());
                }

                return filter(suggestions, args[1]);
            }

            // Tercer argumento: Depende de lo elegido en el paso anterior
            if (args.length == 3) {
                String target = args[1];

                // CASO A: /code remove all [evento] -> Sugerir nombres de eventos
                if (target.equalsIgnoreCase("all")) {
                    List<String> events = manager.getEvents()
                            .stream()
                            .map(EventCodeData::getEventName)
                            .collect(Collectors.toList());
                    return filter(events, args[2]);
                }

                // CASO B: /code remove <jugador> [código] -> Sugerir códigos del jugador
                List<String> playerCodes = manager.getPlayerCodes(target);
                return filter(playerCodes, args[2]);
            }
        }

        // =====================================================
        // GENERATEALL <event|all> <amount> (FILTRADO MEJORADO)
        // =====================================================
        if (sub.equals("generateall")) {
            if (!sender.hasPermission("qsutils.code.admin")) {
                return Collections.emptyList();
            }

            if (args.length == 2) {
                // Filtramos para sugerir únicamente eventos que tengan permitido el comando masivo
                List<String> allowedEvents = manager.getEvents()
                        .stream()
                        .filter(EventCodeData::isIncludeInAll)
                        .map(EventCodeData::getEventName)
                        .collect(Collectors.toList());

                allowedEvents = new ArrayList<>(allowedEvents);
                allowedEvents.add("all"); // 'all' siempre debe estar disponible

                return filter(allowedEvents, args[1]);
            }

            if (args.length == 3) {
                return filter(Arrays.asList("1", "2", "5", "10", "20"), args[2]);
            }
        }

        // =====================================================
        // USE <code>
        // =====================================================
        if (sub.equals("use")) {
            if (!(sender instanceof Player player)) {
                return Collections.emptyList();
            }

            if (!player.hasPermission("qsutils.code.use")) {
                return Collections.emptyList();
            }

            if (args.length == 2) {
                return filter(
                        manager.getPlayerCodes(player.getName()),
                        args[1]
                );
            }
        }

        return Collections.emptyList();
    }

    // =====================================================
    // FILTER
    // =====================================================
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