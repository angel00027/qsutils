package org.qs.qsutils.streamer.gui;

import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.qs.qsutils.Qsutils;
import org.qs.qsutils.streamer.holder.StreamerGUIHolder;
import org.qs.qsutils.util.ColorUtil2;

import java.util.List;

public class StreamerGUI {

    private final Qsutils plugin;

    public StreamerGUI(Qsutils plugin) {
        this.plugin = plugin;
    }

    public void open(Player player) {

        String basePath = "streamer.gui";

        int size =
                plugin.getConfig().getInt(basePath + ".size", 27);

        String title =
                plugin.getConfig().getString(
                        basePath + ".title",
                        "&#9146FFStreamer Setup"
                );

        Inventory inventory = Bukkit.createInventory(
                new StreamerGUIHolder(),
                size,
                ColorUtil2.parse(title)
        );

        // =====================================================
        // PLATFORMS
        // =====================================================

        ConfigurationSection section =
                plugin.getConfig().getConfigurationSection(
                        "streamer.platforms"
                );

        if (section == null) {

            player.sendMessage("§cNo hay plataformas configuradas.");

            return;
        }

        for (String key : section.getKeys(false)) {

            String path = "streamer.platforms." + key;

            String materialName =
                    plugin.getConfig().getString(path + ".material");

            String display =
                    plugin.getConfig().getString(path + ".display");

            List<String> lore =
                    plugin.getConfig().getStringList(path + ".lore");

            int slot =
                    plugin.getConfig().getInt(path + ".slot");

            if (materialName == null || display == null) {
                continue;
            }

            Material material =
                    Material.matchMaterial(materialName);

            if (material == null) {
                continue;
            }

            inventory.setItem(
                    slot,
                    createItem(
                            material,
                            display,
                            lore
                    )
            );
        }

        // =====================================================
        // CLOSE BUTTON
        // =====================================================

        if (plugin.getConfig().getBoolean(basePath + ".close-button.enabled")) {

            String materialName =
                    plugin.getConfig().getString(
                            basePath + ".close-button.material",
                            "BARRIER"
                    );

            String display =
                    plugin.getConfig().getString(
                            basePath + ".close-button.display",
                            "&cCerrar"
                    );

            List<String> lore =
                    plugin.getConfig().getStringList(
                            basePath + ".close-button.lore"
                    );

            int slot =
                    plugin.getConfig().getInt(
                            basePath + ".close-button.slot",
                            size - 1
                    );

            Material material =
                    Material.matchMaterial(materialName);

            if (material != null) {

                inventory.setItem(
                        slot,
                        createItem(
                                material,
                                display,
                                lore
                        )
                );
            }
        }

        player.openInventory(inventory);
    }

    private ItemStack createItem(
            Material material,
            String name,
            List<String> loreLines
    ) {

        ItemStack item = new ItemStack(material);

        ItemMeta meta = item.getItemMeta();

        // =====================================================
        // DISPLAY NAME
        // =====================================================

        meta.displayName(
                ColorUtil2.parse(name)
        );

        // =====================================================
        // LORE
        // =====================================================

        if (loreLines != null && !loreLines.isEmpty()) {

            meta.lore(
                    loreLines.stream()
                            .map(ColorUtil2::parse)
                            .toList()
            );
        }

        item.setItemMeta(meta);

        return item;
    }
}