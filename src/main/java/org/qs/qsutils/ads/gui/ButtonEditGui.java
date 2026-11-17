package org.qs.qsutils.ads.gui;

import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.qs.qsutils.Qsutils;
import org.qs.qsutils.ads.AdDisplay;
import org.qs.qsutils.ads.AdManager;

import java.util.ArrayList;
import java.util.List;

public class ButtonEditGui {

    public static void open(Qsutils plugin, Player player, AdDisplay display, String buttonName) {
        if (display == null || buttonName == null) {
            return;
        }

        String lowerButtonName = buttonName.toLowerCase();
        AdManager.ButtonConfig btn = display.getButtons().get(lowerButtonName);

        if (btn == null) {
            player.sendMessage("§cBotón no encontrado: " + buttonName);
            return;
        }

        Inventory inv = Bukkit.createInventory(
                new ButtonEditHolder(display.getId(), lowerButtonName),
                27,
                "§6Edit Button: " + lowerButtonName
        );

        Material material = (btn.material != null ? btn.material : Material.ARROW);

        // MATERIAL
        inv.setItem(10, item(material, "§aMaterial", List.of(
                "§7Actual: §f" + material.name(),
                "§eClick para cambiar (chat)"
        )));

        // MODEL
        inv.setItem(11, item(Material.COMPARATOR, "§aModel", List.of(
                "§7Actual: §f" + btn.model,
                "§eClick para cambiar (chat)"
        )));

        // OFFSET X - Redondeamos a 2 decimales para evitar desbordamientos visuales como 0.4000000001
        inv.setItem(12, item(Material.ARROW, "§bOffset X", List.of(
                "§7Posición horizontal lateral",
                "§7Mueve el botón a los lados",
                "",
                "§7Actual: §f" + String.format("%.2f", btn.ox),
                "",
                "§aClick Izquierdo: §7-0.4 (izquierda)",
                "§aClick Derecho: §7+0.4 (derecha)"
        )));

        // OFFSET Y
        inv.setItem(13, item(Material.ARROW, "§bOffset Y", List.of(
                "§7Altura del botón",
                "§7Sube o baja el objeto",
                "",
                "§7Actual: §f" + String.format("%.2f", btn.oy),
                "",
                "§aClick Izquierdo: §7-0.4 (abajo)",
                "§aClick Derecho: §7+0.4 (arriba)"
        )));

        // OFFSET Z
        inv.setItem(14, item(Material.ARROW, "§bOffset Z", List.of(
                "§7Profundidad del botón",
                "§7Mueve hacia adelante o atrás",
                "",
                "§7Actual: §f" + String.format("%.2f", btn.oz),
                "",
                "§aClick Izquierdo: §7-0.4 (atrás)",
                "§aClick Derecho: §7+0.4 (adelante)"
        )));

        // DELETE
        inv.setItem(15, item(Material.BARRIER, "§cDelete Button", List.of(
                "§cClick para eliminar"
        )));

        // CLOSE
        inv.setItem(16, item(Material.RED_STAINED_GLASS_PANE, "§cClose", List.of(
                "§7Cerrar menú"
        )));

        player.openInventory(inv);
    }

    // =========================================================
    // ITEM BUILDER OPTIMIZADO
    // =========================================================
    private static ItemStack item(Material mat, String name, List<String> lore) {
        ItemStack item = new ItemStack(mat);
        ItemMeta meta = item.getItemMeta();
        if (meta == null) return item;

        // Si usas Paper moderno, esto pasa por debajo a Component de forma limpia
        meta.setDisplayName(name);
        meta.setLore(lore);

        item.setItemMeta(meta);
        return item;
    }
}