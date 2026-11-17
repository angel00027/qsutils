package org.qs.qsutils.scheduler.admin;

import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.qs.qsutils.Qsutils;
import org.qs.qsutils.util.ColorUtil2;

import java.util.ArrayList;
import java.util.List;

public class SchedAdminEditGUI {

    private final Qsutils plugin;

    public SchedAdminEditGUI(Qsutils plugin) {
        this.plugin = plugin;
    }

    public void open(Player player, String taskKey) {
        String path = "scheduler.tasks." + taskKey;
        if (!plugin.getConfig().isConfigurationSection(path)) {
            player.sendMessage(ColorUtil2.parseLegacy("&cLa tarea no existe."));
            return;
        }

        String type = plugin.getConfig().getString(path + ".type", "UNKNOWN");
        boolean enabled = plugin.getConfig().getBoolean(path + ".enabled", false);

        Inventory inv = Bukkit.createInventory(
                new SchedAdminEditHolder(taskKey),
                54,
                ColorUtil2.parseLegacy("&e&lEditar: &f" + taskKey)
        );

        inv.setItem(0, createInfoItem(taskKey));

        inv.setItem(9, createButton(Material.NAME_TAG, "&6Nombre: &f" + taskKey));

        Material typeMat = enabled ? Material.LIME_WOOL : Material.RED_WOOL;
        String enabledText = enabled ? "&a&lACTIVADA" : "&c&lDESACTIVADA";
        inv.setItem(10, createButton(typeMat, "&eEstado: " + enabledText));

        inv.setItem(11, createButton(Material.BOOK, "&eTipo: &f" + type));

        switch (type.toUpperCase()) {
            case "ONCE" -> {
                String date = plugin.getConfig().getString(path + ".date", "2026-01-01");
                String time = plugin.getConfig().getString(path + ".time", "00:00:00");
                inv.setItem(12, createButton(Material.BOOKSHELF, "&eFecha: &f" + date));
                inv.setItem(13, createButton(Material.CLOCK, "&eHora: &f" + time));
            }
            case "DAILY" -> {
                String time = plugin.getConfig().getString(path + ".time", "00:00:00");
                inv.setItem(12, createButton(Material.CLOCK, "&eHora: &f" + time));
            }
            case "WEEKLY" -> {
                String day = plugin.getConfig().getString(path + ".day", "MONDAY");
                String time = plugin.getConfig().getString(path + ".time", "00:00:00");
                inv.setItem(12, createButton(Material.BOOKSHELF, "&eDia: &f" + day));
                inv.setItem(13, createButton(Material.CLOCK, "&eHora: &f" + time));
            }
            case "MONTHLY" -> {
                int day = plugin.getConfig().getInt(path + ".day", 1);
                String time = plugin.getConfig().getString(path + ".time", "00:00:00");
                inv.setItem(12, createButton(Material.BOOKSHELF, "&eDia del mes: &f" + day));
                inv.setItem(13, createButton(Material.CLOCK, "&eHora: &f" + time));
            }
            case "INTERVAL" -> {
                String every = plugin.getConfig().getString(path + ".every", "30m");
                boolean runOnStart = plugin.getConfig().getBoolean(path + ".run-on-start", false);
                inv.setItem(12, createButton(Material.REPEATER, "&eCada: &f" + every));
                String rosText = runOnStart ? "&aSi" : "&cNo";
                inv.setItem(13, createButton(Material.COMPARATOR, "&eEjecutar al inicio: " + rosText));
            }
            case "COUNTDOWN" -> {
                String duration = plugin.getConfig().getString(path + ".duration", "1h");
                String time = plugin.getConfig().getString(path + ".time", "00:00:00");
                inv.setItem(12, createButton(Material.CLOCK, "&eDuracion: &f" + duration));
                inv.setItem(13, createButton(Material.CLOCK, "&eHora: &f" + time));

                List<String> announceAt = plugin.getConfig().getStringList(path + ".announce-at");
                inv.setItem(14, createButton(Material.BELL, "&eAnuncios en: &f" + String.join(", ", announceAt)));
            }
        }

        int actionCount;
        String actionLabel;
        if (type.equalsIgnoreCase("COUNTDOWN")) {
            int s = plugin.getConfig().getStringList(path + ".start-actions").size();
            int a = plugin.getConfig().getStringList(path + ".announce-actions").size();
            int e = plugin.getConfig().getStringList(path + ".end-actions").size();
            actionCount = s + a + e;
            actionLabel = "&7Start: &f" + s + " &7| Announce: &f" + a + " &7| End: &f" + e;
        } else {
            actionCount = plugin.getConfig().getStringList(path + ".actions").size();
            actionLabel = "&7Acciones: &f" + actionCount;
        }

inv.setItem(18, createButton(Material.BOOK, "&b&lAcciones"));
        inv.setItem(19, createButton(Material.PAPER, actionLabel));

        if (type.equalsIgnoreCase("COUNTDOWN")) {
            inv.setItem(20, createButton(Material.LIME_DYE, "&a+ Start-action"));
            inv.setItem(21, createButton(Material.YELLOW_DYE, "&e+ Announce-action"));
            inv.setItem(22, createButton(Material.RED_DYE, "&c+ End-action"));
        }

        inv.setItem(27, createButton(Material.GREEN_DYE, "&aEjecutar ahora"));
        inv.setItem(28, createButton(Material.YELLOW_DYE, "&eRecargar scheduler"));
        inv.setItem(29, createButton(Material.ORANGE_DYE, "&6Resetear datos"));

        inv.setItem(44, createButton(Material.BARRIER, "&c&lEliminar tarea"));

        inv.setItem(36, createButton(Material.ARROW, "&7Volver"));

        player.openInventory(inv);
    }

    private ItemStack createInfoItem(String taskKey) {
        String path = "scheduler.tasks." + taskKey;
        String type = plugin.getConfig().getString(path + ".type", "UNKNOWN");
        boolean enabled = plugin.getConfig().getBoolean(path + ".enabled", false);

        ItemStack item = new ItemStack(Material.PAPER);
        ItemMeta meta = item.getItemMeta();

        meta.displayName(ColorUtil2.parseLegacy("&f&l" + taskKey));

        List<Component> lore = new ArrayList<>();
        lore.add(ColorUtil2.parseLegacy("&7Tipo: &f" + type));
        lore.add(ColorUtil2.parseLegacy("&7Estado: " + (enabled ? "&aActiva" : "&cInactiva")));

        switch (type.toUpperCase()) {
            case "ONCE" -> {
                lore.add(ColorUtil2.parseLegacy("&7Fecha: &f" + plugin.getConfig().getString(path + ".date", "?")));
                lore.add(ColorUtil2.parseLegacy("&7Hora: &f" + plugin.getConfig().getString(path + ".time", "?")));
            }
            case "DAILY" -> {
                lore.add(ColorUtil2.parseLegacy("&7Hora: &f" + plugin.getConfig().getString(path + ".time", "?")));
            }
            case "WEEKLY" -> {
                lore.add(ColorUtil2.parseLegacy("&7Dia: &f" + plugin.getConfig().getString(path + ".day", "?")));
                lore.add(ColorUtil2.parseLegacy("&7Hora: &f" + plugin.getConfig().getString(path + ".time", "?")));
            }
            case "MONTHLY" -> {
                lore.add(ColorUtil2.parseLegacy("&7Dia del mes: &f" + plugin.getConfig().getInt(path + ".day", 1)));
                lore.add(ColorUtil2.parseLegacy("&7Hora: &f" + plugin.getConfig().getString(path + ".time", "?")));
            }
            case "INTERVAL" -> {
                lore.add(ColorUtil2.parseLegacy("&7Cada: &f" + plugin.getConfig().getString(path + ".every", "?")));
                lore.add(ColorUtil2.parseLegacy("&7Al inicio: " + (plugin.getConfig().getBoolean(path + ".run-on-start", false) ? "&aSi" : "&cNo")));
            }
            case "COUNTDOWN" -> {
                lore.add(ColorUtil2.parseLegacy("&7Duracion: &f" + plugin.getConfig().getString(path + ".duration", "?")));
                lore.add(ColorUtil2.parseLegacy("&7Hora: &f" + plugin.getConfig().getString(path + ".time", "?")));
            }
        }

        meta.lore(lore);
        item.setItemMeta(meta);
        return item;
    }

    private ItemStack createButton(Material material, String name) {
        ItemStack item = new ItemStack(material);
        ItemMeta meta = item.getItemMeta();
        meta.displayName(ColorUtil2.parseLegacy(name));
        item.setItemMeta(meta);
        return item;
    }
}

