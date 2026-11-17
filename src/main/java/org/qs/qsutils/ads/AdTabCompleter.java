package org.qs.qsutils.ads;

import org.bukkit.Bukkit;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;
import org.qs.qsutils.Qsutils;

import java.io.File;
import java.util.ArrayList;
import java.util.List;

public class AdTabCompleter implements TabCompleter {

    private final Qsutils plugin;

    public AdTabCompleter(Qsutils plugin) {
        this.plugin = plugin;
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {

        List<String> list = new ArrayList<>();

        Player player = (sender instanceof Player p) ? p : null;

        // =====================================================
        // ROOT COMMANDS (FILTER BY PERMISSIONS)
        // =====================================================
        if (args.length == 1) {

            if (has(player, "qsutils.ads.admin")) {
                list.add("wand");
                list.add("create");
                list.add("addimage");
                list.add("render");
                list.add("clear");
                list.add("remove");
                list.add("tp");
                list.add("editor");
                list.add("images");
                list.add("reload");
                list.add("list");
                list.add("move");
                list.add("addbutton");
                list.add("editbutton");
                list.add("removebutton");
                list.add("buttons");
                list.add("zone");
                list.add("zones");
                list.add("setaction");
                list.add("setvisible");
                list.add("setcategory");
                list.add("setmode");
                list.add("item");
            }

            if (has(player, "qsutils.ads.user")) {
                list.add("shop");
            }

            return filter(list, args[0]);
        }

        // =====================================================
        // DISPLAY IDS
        // =====================================================
        if (args.length == 2) {

            String sub = args[0].toLowerCase();

            if (sub.equals("addimage")
                    || sub.equals("render")
                    || sub.equals("clear")
                    || sub.equals("remove")
                    || sub.equals("tp")
                    || sub.equals("move")
                    || sub.equals("addbutton")
                    || sub.equals("editbutton")
                    || sub.equals("removebutton")
                    || sub.equals("buttons")
                    || sub.equals("zone")
                    || sub.equals("zones")
                    || sub.equals("setaction")
                    || sub.equals("setvisible")
                    || sub.equals("setmode")
                    || sub.equals("setcategory")) {

                if (!has(player, "qsutils.ads.admin")) return list;

                for (AdDisplay display : plugin.getAdManager().getDisplays()) {
                    list.add(display.getId());
                }

                return filter(list, args[1]);
            }
        }




        // =====================================================
        // SHOP CATEGORIES (FILTERED BY PERMISSION)
        // =====================================================
        if (args.length == 2 && args[0].equalsIgnoreCase("shop")) {

            if (!has(player, "qsutils.ads.user")) return list;

            list.addAll(plugin.getAdManager().getCategories(player));

            return filter(list, args[1]);
        }

        // =====================================================
        // SET CATEGORY
        // =====================================================
        if (args.length == 2 && args[0].equalsIgnoreCase("setcategory")) {

            if (!has(player, "qsutils.ads.admin")) return list;

            list.addAll(plugin.getAdManager().getCategories(player));

            return filter(list, args[1]);
        }

        // =====================================================
        // ADD IMAGE FILES
        // =====================================================
        if (args.length == 3 && args[0].equalsIgnoreCase("addimage")) {

            if (!has(player, "qsutils.ads.admin")) return list;

            File folder = new File(plugin.getDataFolder(), "images");
            if (!folder.exists()) return list;

            File[] files = folder.listFiles();
            if (files == null) return list;

            for (File file : files) {
                String name = file.getName();

                if (name.endsWith(".png")
                        || name.endsWith(".jpg")
                        || name.endsWith(".jpeg")
                        || name.endsWith(".webp")) {
                    list.add(name);
                }
            }

            return filter(list, args[2]);
        }


        // =====================================================
        // SET MODE
        // =====================================================

        if (args.length == 3
                && args[0].equalsIgnoreCase("setmode")) {

            if (!has(player, "qsutils.ads.admin")) {
                return list;
            }

            list.add("SMART");
            list.add("COVER");
            list.add("CONTAIN");
            list.add("STRETCH");

            return filter(list, args[2]);
        }

        // =====================================================
        // BUTTON LIST
        // =====================================================
        if (args.length == 3 &&
                (args[0].equalsIgnoreCase("removebutton")
                        || args[0].equalsIgnoreCase("editbutton")
                        || args[0].equalsIgnoreCase("zone")
                        || args[0].equalsIgnoreCase("setaction")
                        || args[0].equalsIgnoreCase("setvisible"))) {

            if (!has(player, "qsutils.ads.admin")) return list;

            AdDisplay display = plugin.getAdManager().getDisplay(args[1]);

            if (display != null) {
                list.addAll(display.getButtons().keySet());
            }

            list.add("ad_prev");
            list.add("ad_next");

            return filter(list, args[2]);
        }

        // =====================================================
        // SET ACTION: acciones sugeridas
        // =====================================================
        if (args.length == 4 && args[0].equalsIgnoreCase("setaction")) {

            if (!has(player, "qsutils.ads.admin")) return list;

            list.add("ad_next");
            list.add("ad_prev");
            list.add("command:");
            list.add("player_command:");
            list.add("message:");
            list.add("broadcast:");

            return filter(list, args[3]);
        }

        // =====================================================
        // SETVISIBLE: true / false
        // =====================================================
        if (args.length == 4 && args[0].equalsIgnoreCase("setvisible")) {

            if (!has(player, "qsutils.ads.admin")) return list;

            list.add("true");
            list.add("false");

            return filter(list, args[3]);
        }

        // =====================================================
        // ZONE: acciones sugeridas (pos 8)
        // =====================================================
        if (args.length == 8 && args[0].equalsIgnoreCase("zone")) {

            if (!has(player, "qsutils.ads.admin")) return list;

            list.add("ad_next");
            list.add("ad_prev");
            list.add("command:");
            list.add("player_command:");
            list.add("message:");
            list.add("broadcast:");

            return filter(list, args[7]);
        }


        // =====================================================
        // ADD BUTTON (AUTO COMPLETE BUTTON IDS)
        // =====================================================
        if (args.length == 3 && args[0].equalsIgnoreCase("addbutton")) {

            if (!has(player, "qsutils.ads.admin")) return list;

            AdDisplay display = plugin.getAdManager().getDisplay(args[1]);

            if (display != null) {
                // botones ya existentes
                list.addAll(display.getButtons().keySet());
            }

            // sugerencias comunes
            list.add("ad_prev");
            list.add("ad_next");

            return filter(list, args[2]);
        }

        // =====================================================
        // ITEM: ARCHIVOS + PRESETS
        // =====================================================
        if (args.length == 2 && args[0].equalsIgnoreCase("item")) {

            if (!has(player, "qsutils.ads.item")) return list;

            // Presets configurables primero
            var presets = plugin.getConfig().getConfigurationSection("ad-items.presets");
            if (presets != null) {
                list.addAll(presets.getKeys(false));
            }

            // Archivos de imagen
            File folder = new File(plugin.getDataFolder(), "images");
            if (folder.exists()) {
                File[] files = folder.listFiles();
                if (files != null) {
                    for (File file : files) {
                        String name = file.getName();
                        if (name.endsWith(".png")
                                || name.endsWith(".jpg")
                                || name.endsWith(".jpeg")
                                || name.endsWith(".webp")) {
                            list.add(name);
                        }
                    }
                }
            }

            return filter(list, args[1]);
        }

        // =====================================================
        // ITEM: TAMAÑOS (Ancho x Alto)
        // =====================================================
        if (args.length == 3 && args[0].equalsIgnoreCase("item")) {

            if (!has(player, "qsutils.ads.item")) return list;

            list.add("1x1");
            list.add("2x2");
            list.add("3x3");
            list.add("3x2");
            list.add("2x4");
            list.add("4x3");
            list.add("5x3");

            return filter(list, args[2]);
        }

        // =====================================================
        // ITEM: JUGADOR DESTINO
        // =====================================================
        if (args.length == 4 && args[0].equalsIgnoreCase("item")) {

            if (!has(player, "qsutils.ads.item")) return list;

            for (Player online : Bukkit.getOnlinePlayers()) {
                list.add(online.getName());
            }

            return filter(list, args[3]);
        }

        return list;
    }

    // =====================================================
    // PERMISSION CHECK
    // =====================================================
    private boolean has(Player player, String perm) {
        return player != null && player.hasPermission(perm);
    }

    private List<String> filter(List<String> input, String current) {

        List<String> result = new ArrayList<>();
        String lower = current.toLowerCase();

        for (String s : input) {
            if (s.toLowerCase().startsWith(lower)) {
                result.add(s);
            }
        }

        return result;
    }
}