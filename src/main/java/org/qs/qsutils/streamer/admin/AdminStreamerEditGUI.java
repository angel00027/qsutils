package org.qs.qsutils.streamer.admin;

import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.qs.qsutils.Qsutils;
import org.qs.qsutils.streamer.StreamerData;
import org.qs.qsutils.streamer.admin.holder.AdminStreamerEditHolder;
import org.qs.qsutils.util.ColorUtil2;

import java.util.ArrayList;
import java.util.List;

public class AdminStreamerEditGUI {

    private final Qsutils plugin;

    public AdminStreamerEditGUI(Qsutils plugin) {
        this.plugin = plugin;
    }

    public void open(Player player, StreamerData streamer) {

        Inventory inventory = Bukkit.createInventory(
                new AdminStreamerEditHolder(streamer),
                27,
                ColorUtil2.parse("&#FF4D94Admin Edit")
        );

        // =====================================================
        // INFO
        // =====================================================

        ItemStack info = new ItemStack(Material.PAPER);
        ItemMeta meta = info.getItemMeta();

        meta.displayName(
                ColorUtil2.parse("&f" + streamer.user())
        );

        List<Component> lore = new ArrayList<>();

        lore.add(ColorUtil2.parse("&7Owner: &f" + streamer.owner()));
        lore.add(ColorUtil2.parse("&7Platform: &f" + streamer.platform()));
        lore.add(ColorUtil2.parse("&7URL: &f" + streamer.url()));
        lore.add(ColorUtil2.parse("&7ID: &f" + streamer.id()));

        meta.lore(lore);

        info.setItemMeta(meta);

        inventory.setItem(13, info);

        // =====================================================
        // BUTTONS
        // =====================================================

        inventory.setItem(
                11,
                createButton(Material.NAME_TAG, "&aEdit Username")
        );

        inventory.setItem(
                15,
                createButton(Material.LIME_WOOL, "&bEdit URL")
        );

        inventory.setItem(
                14,
                createButton(Material.PAINTING, "&dEdit Image")
        );

        inventory.setItem(
                22,
                createButton(Material.BARRIER, "&cDelete Streamer")
        );

        inventory.setItem(
                18,
                createButton(Material.ARROW, "&eBack")
        );

        player.openInventory(inventory);
    }

    private ItemStack createButton(
            Material material,
            String name
    ) {

        ItemStack item = new ItemStack(material);

        ItemMeta meta = item.getItemMeta();

        meta.displayName(
                ColorUtil2.parse(name)
        );

        item.setItemMeta(meta);

        return item;
    }
}