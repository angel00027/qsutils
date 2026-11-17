package org.qs.qsutils.ads.gui;

import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;
import org.qs.qsutils.Qsutils;
import org.qs.qsutils.ads.PosterImageManager;

import java.util.ArrayList;
import java.util.List;

/*
 * Editor de imágenes de póster (independiente del editor de ads).
 * Lista los archivos de la carpeta images/ con su configuración guardada.
 */
public class ImagesEditorGui {

    public static final String TITLE = "IMÁGENES DE PÓSTER";

    private static final String FILE_KEY = "editor_image_file";

    public static void open(Qsutils plugin, Player player) {

        Inventory inv = Bukkit.createInventory(null, 54, TITLE);

        PosterImageManager manager = plugin.getPosterImageManager();

        List<String> files = manager.getImageFiles();

        int slot = 0;

        for (String file : files) {

            if (slot >= 45) break;

            PosterImageManager.ImageMeta meta = manager.getMeta(file);

            List<String> lore = new ArrayList<>();

            lore.add("§8" + file);

            if (meta != null && meta.description != null && !meta.description.isEmpty()) {

                lore.add("");

                int count = 0;

                for (String line : meta.description) {

                    if (count++ >= 5) {
                        lore.add("§7...");
                        break;
                    }

                    lore.add("§7" + line);
                }
            }

            lore.add("");

            String sizeShown = meta != null && meta.width != null && meta.height != null
                    ? meta.width + "x" + meta.height
                    : "por defecto";

            String modeShown = meta != null && meta.mode != null
                    ? meta.mode
                    : "SMART";

            lore.add("§7Tamaño: §f" + sizeShown);
            lore.add("§7Modo: §f" + modeShown);
            lore.add("");
            lore.add("§aCLICK → editar");

            String displayName = meta != null && meta.name != null
                    ? meta.name
                    : stripExtension(file);

            inv.setItem(slot++, withFileKey(
                    plugin,
                    GuiItem.of(Material.PAINTING, "§e" + displayName, lore.toArray(new String[0])),
                    file
            ));
        }

        inv.setItem(49, GuiItem.of(
                Material.EMERALD_BLOCK,
                "§aNueva imagen",
                "§7Escribe un nombre de archivo o URL en el chat"
        ));

        inv.setItem(50, GuiItem.of(
                Material.ENDER_EYE,
                "§eActualizar",
                "§7Recargar la lista de imágenes"
        ));

        inv.setItem(53, GuiItem.of(Material.BARRIER, "§cCerrar"));

        player.openInventory(inv);
    }

    /*
     * Codifica el nombre del archivo en el PersistentDataContainer del item
     * para poder recuperarlo al hacer click aunque el nombre guardado cambie.
     */
    private static ItemStack withFileKey(Qsutils plugin, ItemStack item, String file) {

        ItemMeta im = item.getItemMeta();

        if (im != null) {

            im.getPersistentDataContainer().set(
                    new NamespacedKey(plugin, FILE_KEY),
                    PersistentDataType.STRING,
                    file
            );

            item.setItemMeta(im);
        }

        return item;
    }

    public static String getFileKey() {
        return FILE_KEY;
    }

    private static String stripExtension(String file) {

        int idx = file.lastIndexOf('.');

        return idx > 0 ? file.substring(0, idx) : file;
    }
}