package org.qs.qsutils.streamer.gui;

import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.inventory.meta.SkullMeta;
import org.bukkit.persistence.PersistentDataType;
import org.qs.qsutils.Qsutils;
import org.qs.qsutils.streamer.StreamerData;
import org.qs.qsutils.streamer.holder.StreamerListHolder;
import org.qs.qsutils.util.ColorUtil2;

import java.util.*;

public class StreamerListGUI {

    private final Qsutils plugin;

    private static final int PAGE_SIZE = 45;

    public StreamerListGUI(Qsutils plugin) {
        this.plugin = plugin;
    }

    public void open(Player player, int page) {

        Map<String, List<StreamerData>> grouped =
                plugin.getStreamerManager().getGroupedStreamers();

        List<Map.Entry<String, List<StreamerData>>> entries =
                new ArrayList<>(grouped.entrySet());

        entries.sort((a, b) ->
                Integer.compare(
                        plugin.getStreamerManager().getTotalVotes(b.getKey()),
                        plugin.getStreamerManager().getTotalVotes(a.getKey())
                )
        );

        int maxPage = Math.max(0, (entries.size() - 1) / PAGE_SIZE);

        if (page < 0) page = 0;
        if (page > maxPage) page = maxPage;

        Inventory inv = Bukkit.createInventory(
                new StreamerListHolder(),
                54,
                ColorUtil2.parse("&dStreamers &7(Page " + (page + 1) + ")")
        );

        int start = page * PAGE_SIZE;
        int end = Math.min(start + PAGE_SIZE, entries.size());

        int slot = 0;

        NamespacedKey key = new NamespacedKey(plugin, "streamer_owner");

        for (int i = start; i < end; i++) {

            Map.Entry<String, List<StreamerData>> entry = entries.get(i);

            String owner = entry.getKey();
            List<StreamerData> list = entry.getValue();

            ItemStack item = new ItemStack(Material.PLAYER_HEAD);
            SkullMeta meta = (SkullMeta) item.getItemMeta();

            meta.setOwningPlayer(Bukkit.getOfflinePlayer(owner));
            meta.displayName(ColorUtil2.parse("&f" + owner));

            List<Component> lore = new ArrayList<>();

            lore.add(ColorUtil2.parse("&7Votes: &e" +
                    plugin.getStreamerManager().getTotalVotes(owner)));

            lore.add(Component.empty());
            lore.add(ColorUtil2.parse("&dPlatforms:"));

            for (StreamerData data : list) {
                lore.add(ColorUtil2.parse(
                        "&8- &f" + capitalize(data.platform()) +
                                " &7(" + data.user() + ")"
                ));
            }

            lore.add(Component.empty());
            lore.add(ColorUtil2.parse("&aClick para ver perfil"));

            meta.lore(lore);

            meta.getPersistentDataContainer().set(
                    key,
                    PersistentDataType.STRING,
                    owner
            );

            item.setItemMeta(meta);
            inv.setItem(slot++, item);
        }

        // =====================================================
        // BACK BUTTON
        // =====================================================
        ItemStack back = new ItemStack(Material.ARROW);
        ItemMeta backMeta = back.getItemMeta();
        backMeta.displayName(ColorUtil2.parse("&c⬅ Regresar"));
        back.setItemMeta(backMeta);

        inv.setItem(45, back);

        // =====================================================
        // INFO
        // =====================================================
        ItemStack info = new ItemStack(Material.BOOK);
        ItemMeta infoMeta = info.getItemMeta();
        infoMeta.displayName(ColorUtil2.parse("&7Página " + (page + 1)));
        info.setItemMeta(infoMeta);

        inv.setItem(49, info);

        // =====================================================
        // NEXT PAGE
        // =====================================================
        ItemStack next = new ItemStack(Material.ARROW);
        ItemMeta nextMeta = next.getItemMeta();
        nextMeta.displayName(ColorUtil2.parse("&aSiguiente ➜"));
        next.setItemMeta(nextMeta);

        if (page < maxPage) {
            inv.setItem(53, next);
        }

        player.openInventory(inv);
    }

    private String capitalize(String text) {
        if (text == null || text.isEmpty()) return text;
        return text.substring(0, 1).toUpperCase() + text.substring(1).toLowerCase();
    }
}