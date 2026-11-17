package org.qs.qsutils.ads.gui;

import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;
import org.qs.qsutils.Qsutils;
import org.qs.qsutils.ads.AdDisplay;

public class AdDisplayEditorGui {

    public static void open(Qsutils plugin,
                            Player player,
                            AdDisplay display) {

        Inventory inv = Bukkit.createInventory(
                null,
                36,
                "EDIT: " + display.getId()
        );

        // =====================================================
        // SETTINGS
        // =====================================================

        inv.setItem(10, GuiItem.of(
                Material.CLOCK,
                "§eInterval",
                "§7Current: §f" + display.getInterval(),
                "",
                "§aCLICK TO EDIT"
        ));

        inv.setItem(11, GuiItem.of(
                Material.GOLD_INGOT,
                "§ePrice",
                "§7Current: §f" + display.getPricePerMinute(),
                "",
                "§aCLICK TO EDIT"
        ));

        inv.setItem(12, GuiItem.of(
                Material.CHEST,
                "§eCategory",
                "§7Current: §f" + display.getCategory(),
                "",
                "§aCLICK TO SELECT"
        ));

        inv.setItem(13, GuiItem.of(
                Material.ITEM_FRAME,
                "§eImages",
                "§7Images: §f" + display.getImages().size(),
                "",
                "§aCLICK TO MANAGE"
        ));

        inv.setItem(14, GuiItem.of(
                Material.STONE_BUTTON,
                "§eButtons",
                "§7Buttons: §f" + display.getButtons().size(),
                "",
                "§aCLICK TO MANAGE"
        ));

        inv.setItem(15, GuiItem.of(
                display.isBuyable()
                        ? Material.LIME_DYE
                        : Material.GRAY_DYE,
                "§eBuyable",
                "§7Current: §f" + display.isBuyable(),
                "",
                "§aCLICK TO TOGGLE"
        ));

        // =====================================================
        // ACTIONS
        // =====================================================

        inv.setItem(31, GuiItem.of(
                Material.TNT,
                "§cDelete Display",
                "§7Remove this display"
        ));

        inv.setItem(30, GuiItem.of(
                Material.ENDER_EYE,
                "§eTeleport",
                "§7Teleport to display"
        ));

        inv.setItem(32, GuiItem.of(
                Material.PAINTING,
                "§eRender",
                "§7Re-render display"
        ));

        inv.setItem(16, GuiItem.of(
                Material.REDSTONE,
                "§eCooldown Display",
                "§7Current: §f" + display.getCooldownRaw(),
                "",
                "§aCLICK TO EDIT"
        ));

        inv.setItem(35, GuiItem.of(
                Material.BARRIER,
                "§cClose"
        ));

        player.openInventory(inv);
    }
}