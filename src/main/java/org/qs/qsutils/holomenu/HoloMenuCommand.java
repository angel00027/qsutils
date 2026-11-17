package org.qs.qsutils.holomenu;

import org.bukkit.Bukkit;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabExecutor;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;

/**
 * /holomenu open <menu> [jugador]   - abre un menú 3D (para NPCs: "holomenu open warps %player%" desde consola)
 * /holomenu close [jugador]
 * /holomenu list
 * /holomenu reload
 * /holomenu probar <menu>           - prueba sin jugador los mobs / modelos de las vistas previas
 */
public final class HoloMenuCommand implements TabExecutor {

    private static final String ADMIN = "qsutils.holomenu.admin";
    private final HoloMenuManager manager;

    public HoloMenuCommand(HoloMenuManager manager) {
        this.manager = manager;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command cmd, String label, String[] args) {
        if (args.length == 0) {
            sender.sendMessage(HoloText.parse("&6&lMenús 3D &8» &f/" + label + " open <menu> [jugador] &7| &fclose &7| &flist &7| &freload", null));
            return true;
        }

        switch (args[0].toLowerCase()) {
            case "open" -> {
                if (args.length < 2) {
                    sender.sendMessage(HoloText.parse("&cUso: /" + label + " open <menu> [jugador]", null));
                    return true;
                }
                Player target;
                if (args.length >= 3) {
                    if (!sender.hasPermission(ADMIN)) {
                        sender.sendMessage(HoloText.parse("&cNo tienes permiso.", null));
                        return true;
                    }
                    target = Bukkit.getPlayerExact(args[2]);
                    if (target == null) {
                        sender.sendMessage(HoloText.parse("&cJugador no conectado.", null));
                        return true;
                    }
                } else if (sender instanceof Player p) {
                    target = p;
                } else {
                    sender.sendMessage(HoloText.parse("&cDesde consola indica el jugador.", null));
                    return true;
                }
                // "principal" o paneles generados: "kit:vip", "crate:basica"
                HoloMenu menu = manager.resolveMenu(target, args[1]);
                if (menu == null) {
                    sender.sendMessage(HoloText.parse("&cNo existe el menú &f" + args[1], null));
                    return true;
                }
                if (args.length < 3 && menu.permission != null && !target.hasPermission(menu.permission)
                        && !target.hasPermission(ADMIN)) {
                    sender.sendMessage(HoloText.parse("&cNo tienes permiso para abrir este menú.", null));
                    return true;
                }
                manager.open(target, args[1]);
            }
            case "close" -> {
                Player target = args.length >= 2 && sender.hasPermission(ADMIN)
                        ? Bukkit.getPlayerExact(args[1])
                        : (sender instanceof Player p ? p : null);
                if (target != null) manager.close(target, true);
            }
            case "list" -> {
                if (!sender.hasPermission(ADMIN)) return true;
                sender.sendMessage(HoloText.parse("&6Menús 3D: &f" + String.join("&7, &f", manager.getMenuIds()), null));
            }
            case "probar" -> {
                if (!sender.hasPermission(ADMIN)) {
                    sender.sendMessage(HoloText.parse("&cNo tienes permiso.", null));
                    return true;
                }
                if (args.length < 2) {
                    sender.sendMessage(HoloText.parse("&cUso: /" + label + " probar <menu>", null));
                    return true;
                }
                for (String line : manager.probar(args[1])) sender.sendMessage("[holomenu] " + line);
            }
            case "reload" -> {
                if (!sender.hasPermission(ADMIN)) {
                    sender.sendMessage(HoloText.parse("&cNo tienes permiso.", null));
                    return true;
                }
                manager.reload();
                sender.sendMessage(HoloText.parse("&aMenús 3D recargados &7(" + manager.getMenuIds().size() + " menús)", null));
            }
            default -> sender.sendMessage(HoloText.parse("&cSubcomando desconocido.", null));
        }
        return true;
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command cmd, String label, String[] args) {
        List<String> out = new ArrayList<>();
        if (args.length == 1) {
            out.add("open");
            out.add("close");
            if (sender.hasPermission(ADMIN)) {
                out.add("list");
                out.add("reload");
                out.add("probar");
            }
        } else if (args.length == 2 && (args[0].equalsIgnoreCase("open") || args[0].equalsIgnoreCase("probar"))) {
            out.addAll(manager.getMenuIds());
        } else if ((args.length == 3 && args[0].equalsIgnoreCase("open"))
                || (args.length == 2 && args[0].equalsIgnoreCase("close"))) {
            Bukkit.getOnlinePlayers().forEach(p -> out.add(p.getName()));
        }
        String last = args[args.length - 1].toLowerCase();
        return out.stream().filter(s -> s.toLowerCase().startsWith(last)).collect(Collectors.toList());
    }
}
