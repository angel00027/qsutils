package org.qs.qsutils.ads.gui;

import org.bukkit.NamespacedKey;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;
import org.qs.qsutils.Qsutils;
import org.qs.qsutils.ads.PosterImageManager;
import org.qs.qsutils.ads.ResizeMode;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/*
 * Gestiona los clicks del editor de imágenes de póster
 * (listado + pantalla de edición por imagen).
 */
public class ImagesEditorListener implements Listener {

    private final Qsutils plugin;
    private final Map<UUID, String> deleteConfirm = new HashMap<>();

    public ImagesEditorListener(Qsutils plugin) {
        this.plugin = plugin;
    }

    @EventHandler
    public void onClick(InventoryClickEvent e) {

        if (!(e.getWhoClicked() instanceof Player player)) return;

        String title = e.getView().getTitle();

        if (title.equals(ImagesEditorGui.TITLE)) {

            e.setCancelled(true);

            if (e.getCurrentItem() == null) return;

            int slot = e.getSlot();

            if (slot == 53) {
                player.closeInventory();
                return;
            }

            if (slot == 49) {
                player.closeInventory();
                plugin.getAdManager().setChatInput(player, "IMG_ADD");
                player.sendMessage(
                        "§eEscribe el nombre de un archivo §7(ya existente en images/) §e"
                                + "o una §eURL. Se abrirá el editor."
                );
                return;
            }

            if (slot == 50) {
                ImagesEditorGui.open(plugin, player);
                return;
            }

            String file = getFile(player, e.getCurrentItem());

            if (file == null) return;

            PosterImageEditGui.open(plugin, player, file);
            return;
        }

        if (title.startsWith(PosterImageEditGui.TITLE_PREFIX)) {

            e.setCancelled(true);

            if (e.getCurrentItem() == null) return;

            String file = title.substring(PosterImageEditGui.TITLE_PREFIX.length());

            int slot = e.getSlot();

            switch (slot) {

                case 26: // Cerrar
                    player.closeInventory();
                    return;

                case 18: // Volver
                    ImagesEditorGui.open(plugin, player);
                    return;

                case 10: // Nombre
                    player.closeInventory();
                    plugin.getAdManager().setChatInput(player, "IMG_NAME:" + file);
                    player.sendMessage("§eEscribe el nuevo nombre para la imagen §f" + file);
                    return;

                case 11: // Descripción
                    player.closeInventory();
                    plugin.getAdManager().setChatInput(player, "IMG_DESC:" + file);
                    player.sendMessage(
                            "§eEscribe la descripción para la imagen §f" + file
                                    + "§e. Usa §f| §epara separar líneas."
                    );
                    return;

                case 12: // Tamaño
                    player.closeInventory();
                    plugin.getAdManager().setChatInput(player, "IMG_SIZE:" + file);
                    player.sendMessage("§eEscribe el tamaño en formato §fancho x alto §e(ej. 3x2).");
                    return;

                case 13: { // Modo (cíclico)
                    cycleMode(file);
                    PosterImageEditGui.open(plugin, player, file);
                    return;
                }

                case 14: { // Entregar póster
                    plugin.getAdManager().givePosterItem(player, file);
                    player.closeInventory();
                    return;
                }

                case 15: { // Restablecer
                    plugin.getPosterImageManager().resetMeta(file);
                    player.sendMessage("§aConfiguración restablecida para §f" + file);
                    PosterImageEditGui.open(plugin, player, file);
                    return;
                }

                case 22: { // Eliminar (doble click para confirmar)
                    String pending = deleteConfirm.get(player.getUniqueId());

                    if (file.equals(pending)) {
                        deleteConfirm.remove(player.getUniqueId());
                        boolean deleted = plugin.getPosterImageManager().removeImage(file);
                        player.sendMessage(
                                deleted
                                        ? "§aImagen eliminada: §f" + file
                                        : "§eImagen config eliminada, pero no se encontró el archivo."
                        );
                        player.closeInventory();
                        return;
                    }

                    deleteConfirm.put(player.getUniqueId(), file);
                    player.sendMessage("§cClic de nuevo en §fEliminar §cpara confirmar.");
                    return;
                }

                default:
                    break;
            }
        }
    }

    private void cycleMode(String file) {

        PosterImageManager manager = plugin.getPosterImageManager();

        ResizeMode[] order = {
                ResizeMode.SMART,
                ResizeMode.COVER,
                ResizeMode.CONTAIN,
                ResizeMode.STRETCH
        };

        ResizeMode current = manager.getMode(file);

        if (current == null) {
            current = ResizeMode.SMART;
        }

        ResizeMode next = order[0];

        for (int i = 0; i < order.length; i++) {

            if (order[i] == current) {
                next = order[(i + 1) % order.length];
                break;
            }
        }

        manager.setMode(file, next);
        manager.save();
    }

    private String getFile(Player player, ItemStack item) {

        ItemMeta im = item.getItemMeta();

        if (im == null) return null;

        return im.getPersistentDataContainer().get(
                new NamespacedKey(plugin, ImagesEditorGui.getFileKey()),
                PersistentDataType.STRING
        );
    }
}