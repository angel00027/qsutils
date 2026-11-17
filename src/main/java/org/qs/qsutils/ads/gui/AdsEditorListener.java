package org.qs.qsutils.ads.gui;

import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.inventory.ItemStack;
import org.qs.qsutils.Qsutils;
import org.qs.qsutils.ads.AdDisplay;
import org.qs.qsutils.ads.AdWand;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

public class AdsEditorListener implements Listener {

    private final Qsutils plugin;

    // confirm delete
    private final Map<UUID, String> deleteConfirm = new HashMap<>();

    public AdsEditorListener(Qsutils plugin) {
        this.plugin = plugin;
    }

    @EventHandler
    public void onClick(InventoryClickEvent e) {

        if (!(e.getWhoClicked() instanceof Player player)) return;

        ItemStack item = e.getCurrentItem();

        if (item == null || item.getType() == Material.AIR) {
            return;
        }

        // =====================================================
        // MAIN EDITOR
        // =====================================================
        if (e.getView().getTitle().equals(AdEditorGui.TITLE)) {

            e.setCancelled(true);

            // CLOSE
            if (item.getType() == Material.BARRIER) {

                player.closeInventory();
                return;
            }

            // CREATE
            if (item.getType() == Material.EMERALD_BLOCK) {

                player.getInventory().addItem(
                        AdWand.create(plugin)
                );

                player.closeInventory();

                player.sendMessage("§6===== CREATE DISPLAY =====");
                player.sendMessage("§e1. Selecciona el área");
                player.sendMessage("§e2. Usa:");
                player.sendMessage("§f/ads create <id>");

                return;
            }

            // DISPLAY
            if (!item.hasItemMeta()
                    || !item.getItemMeta().hasDisplayName()) {
                return;
            }

            String id = item.getItemMeta()
                    .getDisplayName()
                    .replace("§e", "")
                    .toLowerCase();

            AdDisplay display =
                    plugin.getAdManager().getDisplay(id);

            if (display == null) {

                player.sendMessage("§cDisplay no encontrado.");
                return;
            }

            AdDisplayEditorGui.open(plugin, player, display);
            return;
        }

// =====================================================
// CATEGORY GUI
// =====================================================
        if (e.getView().getTitle().startsWith("CATEGORY: ")) {

            e.setCancelled(true);

            String id = e.getView()
                    .getTitle()
                    .replace("CATEGORY: ", "")
                    .toLowerCase();

            AdDisplay display =
                    plugin.getAdManager().getDisplay(id);

            if (display == null) {
                return;
            }

            ItemStack items = e.getCurrentItem();

            if (items == null || item.getType() == Material.AIR) {
                return;
            }

            // =================================================
            // CLOSE
            // =================================================
            if (items.getType() == Material.BARRIER) {

                player.closeInventory();
                return;
            }

            if (item.getType() == Material.EMERALD_BLOCK) {

                player.closeInventory();

                player.sendMessage("§aEscribe la nueva categoría en el chat:");
                player.sendMessage("§7Ejemplo: §ftienda, eventos, vip");

                plugin.getAdManager().setChatInput(
                        player,
                        "ADD_CATEGORY"
                );


                return;
            }

            // =================================================
            // VALIDAR META
            // =================================================
            if (!items.hasItemMeta()
                    || !items.getItemMeta().hasDisplayName()) {
                return;
            }

            String category = items.getItemMeta()
                    .getDisplayName()
                    .replace("§e", "")
                    .toLowerCase();

            display.setCategory(category);

            plugin.getAdManager().saveDisplays();

            player.sendMessage(
                    "§aCategoría actualizada: §f" + category
            );

            AdDisplayEditorGui.open(plugin, player, display);

            return;
        }
        // =====================================================
        // IMAGES GUI
        // =====================================================
        if (e.getView().getTitle().startsWith("IMAGES: ")) {

            e.setCancelled(true);

            String id = e.getView()
                    .getTitle()
                    .replace("IMAGES: ", "")
                    .toLowerCase();

            AdDisplay display =
                    plugin.getAdManager().getDisplay(id);

            if (display == null) {
                return;
            }

            // =================================================
            // VALIDAR ITEM
            // =================================================
            if (item == null || item.getType() == Material.AIR) {
                return;
            }

            // =================================================
            // CLOSE
            // =================================================
            if (item.getType() == Material.BARRIER) {

                player.closeInventory();
                return;
            }

            // =================================================
            // ADD IMAGE
            // =================================================
            if (item.getType() == Material.EMERALD_BLOCK) {

                player.closeInventory();

                plugin.getAdManager().setChatInput(player, "ADD_IMAGE:" + display.getId());

                player.sendMessage("§eEscribe la URL o nombre de la imagen en el chat:");
                player.sendMessage("§7Ejemplo: https://... o file.png");

                return;
            }

            // =================================================
            // VALIDAR META
            // =================================================
            if (!item.hasItemMeta()
                    || !item.getItemMeta().hasDisplayName()) {
                return;
            }

            String image = item.getItemMeta()
                    .getDisplayName()
                    .replace("§e", "");

            // =================================================
            // RIGHT CLICK -> REMOVE
            // =================================================
            if (e.isRightClick()) {

                display.getImages().remove(image);

                plugin.getAdManager().saveDisplays();

                player.sendMessage(
                        "§cImagen eliminada: §f" + image
                );

                // 🔥 RE-RENDER PARA ACTUALIZAR EL MUNDO
                plugin.getAdManager().renderDisplay(display);

                ImagesGui.open(plugin, player, display);

                return;
            }

            // =================================================
            // LEFT CLICK -> RENDER
            // =================================================
            display.getImages().remove(image);
            display.getImages().add(0, image);

            plugin.getAdManager().saveDisplays();

            plugin.getAdManager().renderDisplay(display);

            player.sendMessage(
                    "§aImagen renderizada: §f" + image
            );

            ImagesGui.open(plugin, player, display);

            return;
        }
// =====================================================
// BUTTONS GUI
// =====================================================
        if (e.getView().getTitle().startsWith("BUTTONS: ")) {

            e.setCancelled(true);

            String id = e.getView()
                    .getTitle()
                    .replace("BUTTONS: ", "")
                    .toLowerCase();

            AdDisplay display =
                    plugin.getAdManager().getDisplay(id);

            if (display == null) return;

            // CLOSE
            if (item.getType() == Material.BARRIER) {

                player.closeInventory();
                return;
            }

            // ADD BUTTON
            if (item.getType() == Material.EMERALD_BLOCK) {

                player.closeInventory();

                player.sendMessage("§eUsa:");
                player.sendMessage(
                        "§f/ads addbutton "
                                + display.getId()
                                + " <name>"
                );

                return;
            }

            if (!item.hasItemMeta()
                    || !item.getItemMeta().hasDisplayName()) {
                return;
            }

            String button = item.getItemMeta()
                    .getDisplayName()
                    .replace("§e", "")
                    .toLowerCase();

            ButtonEditGui.open(
                    plugin,
                    player,
                    display,
                    button
            );

            return;
        }

            // =====================================================
            // DISPLAY EDITOR
            // =====================================================
        if (e.getView().getTitle().startsWith("EDIT: ")) {

            e.setCancelled(true);

            String id = e.getView()
                    .getTitle()
                    .replace("EDIT: ", "")
                    .toLowerCase();

            AdDisplay display =
                    plugin.getAdManager().getDisplay(id);

            if (display == null) return;

            switch (item.getType()) {

                // =================================================
                // INTERVAL
                // =================================================
                case CLOCK -> {

                    player.closeInventory();

                    plugin.getAdManager().setChatInput(
                            player,
                            "SET_INTERVAL:" + display.getId()
                    );

                    player.sendMessage("§eEscribe el nuevo intervalo.");
                    player.sendMessage("§7Ejemplos:");
                    player.sendMessage("§f30s");
                    player.sendMessage("§f5m");
                    player.sendMessage("§f1h");

                    return;
                }


                case REDSTONE -> {

                    player.closeInventory();

                    plugin.getAdManager().setChatInput(
                            player,
                            "SET_COOLDOWN:" + display.getId()
                    );

                    player.sendMessage("§eEscribe el nuevo cooldown del display.");
                    player.sendMessage("§7Ejemplos:");
                    player.sendMessage("§f5s");
                    player.sendMessage("§f10s");
                    player.sendMessage("§f1m");

                    return;
                }

                // =================================================
                // PRICE
                // =================================================
                case GOLD_INGOT -> {

                    player.closeInventory();

                    plugin.getAdManager().setChatInput(
                            player,
                            "SET_PRICE:" + display.getId()
                    );

                    player.sendMessage("§eEscribe el nuevo precio.");
                    player.sendMessage("§7Ejemplo: §f10.5");

                    return;
                }
                // =================================================
                // CATEGORY
                // =================================================
                case CHEST -> {

                    CategoryGui.open(plugin, player, display);
                }

                // =================================================
                // IMAGES
                // =================================================
                case ITEM_FRAME -> {

                    ImagesGui.open(plugin, player, display);
                }

                // =================================================
                // BUTTONS
                // =================================================
                case STONE_BUTTON -> {

                    ButtonsGui.open(plugin, player, display);
                }

                // =================================================
                // BUYABLE
                // =================================================
                case LIME_DYE, GRAY_DYE -> {

                    display.setBuyable(!display.isBuyable());

                    plugin.getAdManager().saveDisplays();

                    player.sendMessage("§aBuyable actualizado.");

                    AdDisplayEditorGui.open(plugin, player, display);
                }

                // =================================================
                // TELEPORT
                // =================================================
                case ENDER_EYE -> {

                    player.teleport(display.getPos1());

                    player.sendMessage("§aTeletransportado.");
                }

                // =================================================
                // RENDER
                // =================================================
                case PAINTING -> {

                    plugin.getAdManager().renderDisplay(display);

                    player.sendMessage("§aDisplay renderizado.");
                }

                // =================================================
                // DELETE
                // =================================================
                case TNT -> {

                    String pending =
                            deleteConfirm.get(player.getUniqueId());

                    // primer click
                    if (pending == null
                            || !pending.equals(display.getId())) {

                        deleteConfirm.put(
                                player.getUniqueId(),
                                display.getId()
                        );

                        player.sendMessage(
                                "§cHaz click otra vez para eliminar."
                        );

                        return;
                    }

                    // segundo click
                    deleteConfirm.remove(player.getUniqueId());

                    plugin.getAdManager()
                            .removeDisplay(display.getId());

                    player.closeInventory();

                    player.sendMessage("§aDisplay eliminado.");
                }

                // =================================================
                // CLOSE
                // =================================================
                case BARRIER -> {

                    player.closeInventory();
                }
            }

            return;
        }
    }
}