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

public class SchedAdminGUI {

    private static final int ITEMS_PER_PAGE = 45;
    private final Qsutils plugin;

    public SchedAdminGUI(Qsutils plugin) {
        this.plugin = plugin;
    }

    public void open(Player player) {
        open(player, 0);
    }

    public void open(Player player, int page) {
        List<String> taskKeys = getTaskKeys();
        int maxPage = Math.max(0, (int) Math.ceil((double) taskKeys.size() / ITEMS_PER_PAGE) - 1);
        page = Math.max(0, Math.min(page, maxPage));

        Inventory inv = Bukkit.createInventory(
                new SchedAdminHolder(page),
                54,
                ColorUtil2.parseLegacy("&#FFD166&lScheduler Admin &7| Pagina " + (page + 1))
        );

        int start = page * ITEMS_PER_PAGE;
        int end = Math.min(start + ITEMS_PER_PAGE, taskKeys.size());

        int slot = 0;
        for (int i = start; i < end; i++) {
            inv.setItem(slot++, createTaskItem(taskKeys.get(i)));
        }

        if (page > 0) {
            inv.setItem(45, createButton(Material.ARROW, "&ePagina anterior"));
        }

        inv.setItem(49, createButton(Material.BARRIER, "&cCerrar"));
        inv.setItem(50, createButton(Material.NETHER_STAR, "&b&lCrear nueva tarea"));

        if (page < maxPage) {
            inv.setItem(53, createButton(Material.ARROW, "&aSiguiente pagina"));
        }

        player.openInventory(inv);
    }

    private List<String> getTaskKeys() {
        ConfigurationSection section = plugin.getConfig().getConfigurationSection("scheduler.tasks");
        if (section == null) return new ArrayList<>();
        return new ArrayList<>(section.getKeys(false));
    }

    private ItemStack createTaskItem(String key) {
        String path = "scheduler.tasks." + key;
        String type = plugin.getConfig().getString(path + ".type", "UNKNOWN");
        boolean enabled = plugin.getConfig().getBoolean(path + ".enabled", false);

        Material material = getMaterialForType(type);

        ItemStack item = new ItemStack(material);
        ItemMeta meta = item.getItemMeta();

        String statusColor = enabled ? "&a&lACTIVADA" : "&c&lDESACTIVADA";
        meta.displayName(ColorUtil2.parseLegacy("&e&l" + key));

        List<Component> lore = new ArrayList<>();
        lore.add(ColorUtil2.parseLegacy("&7Tipo: &f" + type));
        lore.add(ColorUtil2.parseLegacy("&7Estado: " + statusColor));

        switch (type.toUpperCase()) {
            case "ONCE" -> {
                String date = plugin.getConfig().getString(path + ".date", "?");
                String time = plugin.getConfig().getString(path + ".time", "?");
                lore.add(ColorUtil2.parseLegacy("&7Fecha: &f" + date + " " + time));
            }
            case "DAILY" -> {
                String time = plugin.getConfig().getString(path + ".time", "?");
                lore.add(ColorUtil2.parseLegacy("&7Hora: &f" + time));
            }
            case "WEEKLY" -> {
                String day = plugin.getConfig().getString(path + ".day", "?");
                String time = plugin.getConfig().getString(path + ".time", "?");
                lore.add(ColorUtil2.parseLegacy("&7Dia: &f" + day + " &7Hora: &f" + time));
            }
            case "MONTHLY" -> {
                int day = plugin.getConfig().getInt(path + ".day", 1);
                String time = plugin.getConfig().getString(path + ".time", "?");
                lore.add(ColorUtil2.parseLegacy("&7Dia: &f" + day + " &7Hora: &f" + time));
            }
            case "INTERVAL" -> {
                String every = plugin.getConfig().getString(path + ".every", "?");
                lore.add(ColorUtil2.parseLegacy("&7Cada: &f" + every));
            }
            case "COUNTDOWN" -> {
                String duration = plugin.getConfig().getString(path + ".duration", "?");
                String time = plugin.getConfig().getString(path + ".time", "?");
                lore.add(ColorUtil2.parseLegacy("&7Duracion: &f" + duration));
                lore.add(ColorUtil2.parseLegacy("&7Hora: &f" + time));
            }
        }

        int actionCount = plugin.getConfig().getStringList(path + ".actions").size();
        if (actionCount == 0) {
            actionCount = plugin.getConfig().getStringList(path + ".start-actions").size()
                    + plugin.getConfig().getStringList(path + ".announce-actions").size()
                    + plugin.getConfig().getStringList(path + ".end-actions").size();
        }
        lore.add(ColorUtil2.parseLegacy("&7Acciones: &f" + actionCount));
        lore.add(ColorUtil2.parseLegacy(" "));
        lore.add(ColorUtil2.parseLegacy("&7Click izquierdo &8-> &eEditar tarea"));

        meta.lore(lore);
        item.setItemMeta(meta);
        return item;
    }

    private Material getMaterialForType(String type) {
        return switch (type.toUpperCase()) {
            case "ONCE" -> Material.REDSTONE;
            case "DAILY" -> Material.SUNFLOWER;
            case "WEEKLY" -> Material.BOOKSHELF;
            case "MONTHLY" -> Material.BOOK;
            case "INTERVAL" -> Material.REPEATER;
            case "COUNTDOWN" -> Material.CLOCK;
            default -> Material.PAPER;
        };
    }

    private ItemStack createButton(Material material, String name) {
        ItemStack item = new ItemStack(material);
        ItemMeta meta = item.getItemMeta();
        meta.displayName(ColorUtil2.parseLegacy(name));
        item.setItemMeta(meta);
        return item;
    }
}
