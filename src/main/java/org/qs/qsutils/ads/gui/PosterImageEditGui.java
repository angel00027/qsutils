package org.qs.qsutils.ads.gui;

import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;
import org.qs.qsutils.Qsutils;
import org.qs.qsutils.ads.PosterImageManager;

import java.util.ArrayList;
import java.util.List;

/*
 * Pantalla de edición de una imagen concreta del editor de imágenes.
 * Cada campo se edita desde el chat (patrón igual al editor de ads).
 */
public class PosterImageEditGui {

    public static final String TITLE_PREFIX = "EDITAR IMAGEN: ";

    public static String title(String file) {
        return TITLE_PREFIX + file;
    }

    public static void open(Qsutils plugin, Player player, String file) {

        Inventory inv = Bukkit.createInventory(null, 27, title(file));

        PosterImageManager manager = plugin.getPosterImageManager();
        PosterImageManager.ImageMeta meta = manager.getMeta(file);

        String nameShown = meta != null && meta.name != null ? meta.name : "—";

        String sizeShown = meta != null && meta.width != null && meta.height != null
                ? meta.width + "x" + meta.height
                : "por defecto";

        String modeShown = meta != null && meta.mode != null
                ? meta.mode
                : "SMART";

        inv.setItem(10, GuiItem.of(
                Material.PAPER,
                "§eNombre",
                "§7Actual: §f" + nameShown,
                "",
                "§aCLICK → escribe el nombre en el chat"
        ));

        List<String> descLore = new ArrayList<>();
        descLore.add("§7Actual:");

        List<String> description = meta != null ? meta.description : null;

        if (description == null || description.isEmpty()) {
            descLore.add("§7—");
        } else {

            int count = 0;

            for (String line : description) {

                if (count++ >= 5) {
                    descLore.add("§7...");
                    break;
                }

                descLore.add("§7" + line);
            }
        }

        descLore.add("");
        descLore.add("§aCLICK → escribe la descripción en el chat");
        descLore.add("§8Separa varias líneas con '|'");

        inv.setItem(11, GuiItem.of(
                Material.WRITABLE_BOOK,
                "§eDescripción",
                descLore.toArray(new String[0])
        ));

        inv.setItem(12, GuiItem.of(
                Material.MAP,
                "§eTamaño",
                "§7Actual: §f" + sizeShown,
                "",
                "§aCLICK → escribe el tamaño en el chat",
                "§8Formato: 3x2 (ancho x alto)",
                "§8Cada mapa = 128px"
        ));

        inv.setItem(13, GuiItem.of(
                Material.LIME_DYE,
                "§eModo de ajuste",
                "§7Actual: §f" + modeShown,
                "",
                "§aCLICK → cambiar modo"
        ));

        inv.setItem(14, GuiItem.of(
                Material.CHEST,
                "§eEntregar póster",
                "§7Te da un póster con esta",
                "§7configuración guardada"
        ));

        inv.setItem(15, GuiItem.of(
                Material.NAME_TAG,
                "§eRestablecer",
                "§7Quita nombre, descripción, tamaño",
                "§7y modo guardados para esta imagen"
        ));

        inv.setItem(18, GuiItem.of(
                Material.ARROW,
                "§eVolver",
                "§7Lista de imágenes"
        ));

        inv.setItem(22, GuiItem.of(
                Material.TNT,
                "§cEliminar imagen",
                "§7Borra el archivo y su configuración",
                "",
                "§cCLICK 2 veces para confirmar"
        ));

        inv.setItem(26, GuiItem.of(Material.BARRIER, "§cCerrar"));

        player.openInventory(inv);
    }
}