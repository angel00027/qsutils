package org.qs.qsutils.ads;

import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;
import org.qs.qsutils.Qsutils;
import org.qs.qsutils.util.ColorUtil2;

import java.util.List;

public class AdWand {

    public static final String WAND_KEY = "ad_wand";

    public static ItemStack create(Qsutils plugin) {

        ItemStack item =
                new ItemStack(Material.GOLDEN_AXE);

        ItemMeta meta =
                item.getItemMeta();

        meta.displayName(
                ColorUtil2.parse("&6Advertisement Wand")
        );

        meta.lore(List.of(
                ColorUtil2.parse("&7Click izquierdo → Pos1"),
                ColorUtil2.parse("&7Click derecho → Pos2"),
                ColorUtil2.parse("&8Seleccionador de pantallas")
        ));

        meta.getPersistentDataContainer().set(
                new NamespacedKey(plugin, WAND_KEY),
                PersistentDataType.INTEGER,
                1
        );

        meta.setUnbreakable(true);

        item.setItemMeta(meta);

        return item;
    }
}