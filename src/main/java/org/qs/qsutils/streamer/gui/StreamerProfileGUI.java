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
import org.qs.qsutils.streamer.holder.StreamerProfileHolder;
import org.qs.qsutils.util.ColorUtil2;

import java.util.ArrayList;
import java.util.List;

public class StreamerProfileGUI {

    private final Qsutils plugin;

    private final NamespacedKey buttonKey;
    private final NamespacedKey streamIdKey;

    public StreamerProfileGUI(Qsutils plugin) {

        this.plugin = plugin;

        this.buttonKey =
                new NamespacedKey(plugin, "button");

        this.streamIdKey =
                new NamespacedKey(plugin, "stream_id");
    }

    public void open(Player player, String owner) {

        List<StreamerData> platforms =
                plugin.getStreamerManager()
                        .getStreamersByOwner(owner);

        if (platforms.isEmpty()) {

            player.sendMessage(
                    ColorUtil2.parse("&cStreamer no encontrado.")
            );

            return;
        }

        // =====================================================
        // CONFIG
        // =====================================================

        int size =
                plugin.getConfig()
                        .getInt("streamer-gui.size");

        int headSlot =
                plugin.getConfig()
                        .getInt("streamer-gui.slots.head");

        int voteSlot =
                plugin.getConfig()
                        .getInt("streamer-gui.slots.vote");

        int backSlot =
                plugin.getConfig()
                        .getInt("streamer-gui.slots.back");

        List<Integer> platformSlots =
                plugin.getConfig()
                        .getIntegerList(
                                "streamer-gui.platforms.start-slots"
                        );

        Inventory inv = Bukkit.createInventory(
                new StreamerProfileHolder(owner),
                size,
                ColorUtil2.parse("&b" + owner)
        );

        // =====================================================
        // HEAD
        // =====================================================

        ItemStack head =
                new ItemStack(Material.PLAYER_HEAD);

        SkullMeta headMeta =
                (SkullMeta) head.getItemMeta();

        headMeta.setOwningPlayer(
                Bukkit.getOfflinePlayer(owner)
        );

        headMeta.displayName(
                ColorUtil2.parse("&f" + owner)
        );

        List<Component> headLore =
                new ArrayList<>();

        headLore.add(
                ColorUtil2.parse(
                        "&7Total Votes: &e"
                                + plugin.getStreamerManager()
                                .getTotalVotes(owner)
                )
        );

        headLore.add(Component.empty());

        headLore.add(
                ColorUtil2.parse("&dPlatforms:")
        );

        for (StreamerData data : platforms) {

            headLore.add(
                    ColorUtil2.parse(
                            "&8- &f"
                                    + capitalize(data.platform())
                                    + " &7("
                                    + data.user()
                                    + ")"
                    )
            );
        }

        headMeta.lore(headLore);

        head.setItemMeta(headMeta);

        inv.setItem(headSlot, head);

        // =====================================================
        // VOTE BUTTON
        // =====================================================

        boolean isOwner =
                owner.equalsIgnoreCase(player.getName());

        boolean alreadyVoted =
                plugin.getStreamerManager()
                        .hasVotedAny(player.getUniqueId());

        Material voteMaterial;
        String voteText;

        if (isOwner) {

            voteMaterial = Material.BARRIER;
            voteText = "&cNo puedes votarte";

        } else if (alreadyVoted) {

            voteMaterial = Material.RED_WOOL;
            voteText = "&cYa votaste";

        } else {

            voteMaterial = Material.EMERALD_BLOCK;
            voteText = "&aClick para votar";
        }

        ItemStack vote =
                new ItemStack(voteMaterial);

        ItemMeta voteMeta =
                vote.getItemMeta();

        voteMeta.displayName(
                ColorUtil2.parse("&aSistema de Voto")
        );

        voteMeta.lore(
                List.of(
                        ColorUtil2.parse(voteText)
                )
        );

        // BUTTON PDC
        voteMeta.getPersistentDataContainer().set(
                buttonKey,
                PersistentDataType.STRING,
                "vote"
        );

        vote.setItemMeta(voteMeta);

        inv.setItem(voteSlot, vote);

        // =====================================================
        // BACK BUTTON
        // =====================================================

        ItemStack back =
                new ItemStack(Material.ARROW);

        ItemMeta backMeta =
                back.getItemMeta();

        backMeta.displayName(
                ColorUtil2.parse("&c⬅ Regresar")
        );

        backMeta.lore(
                List.of(
                        ColorUtil2.parse("&7Volver al menú")
                )
        );

        // BUTTON PDC
        backMeta.getPersistentDataContainer().set(
                buttonKey,
                PersistentDataType.STRING,
                "back"
        );

        back.setItemMeta(backMeta);

        inv.setItem(backSlot, back);

        // =====================================================
        // PLATFORM BUTTONS
        // =====================================================

        int index = 0;

        for (StreamerData data : platforms) {

            if (index >= platformSlots.size()) {
                break;
            }

            int slot =
                    platformSlots.get(index);

            ItemStack item =
                    new ItemStack(
                            getIcon(data.platform())
                    );

            ItemMeta meta =
                    item.getItemMeta();

            meta.displayName(
                    ColorUtil2.parse(
                            "&b"
                                    + capitalize(data.platform())
                    )
            );

            meta.lore(
                    List.of(
                            ColorUtil2.parse(
                                    "&7Usuario: &f"
                                            + data.user()
                            ),

                            ColorUtil2.parse(
                                    "&7URL: &f"
                                            + data.url()
                            ),

                            ColorUtil2.parse(
                                    "&a▶ Click para abrir"
                            )
                    )
            );

            // =====================================================
            // SAVE UNIQUE STREAM ID
            // =====================================================

            meta.getPersistentDataContainer().set(
                    streamIdKey,
                    PersistentDataType.STRING,
                    data.id()
            );

            item.setItemMeta(meta);

            inv.setItem(slot, item);

            index++;
        }

        player.openInventory(inv);
    }

    // =====================================================
    // PLATFORM ICONS
    // =====================================================

    private Material getIcon(String platform) {

        return switch (platform.toLowerCase()) {

            case "youtube", "yt" ->
                    Material.RED_WOOL;

            case "twitch" ->
                    Material.PURPLE_WOOL;

            case "kick" ->
                    Material.LIME_WOOL;

            case "facebook" ->
                    Material.BLUE_WOOL;

            case "tiktok" ->
                    Material.BLACK_WOOL;

            case "trovo" ->
                    Material.GREEN_WOOL;

            case "bilibili" ->
                    Material.LIGHT_GRAY_WOOL;

            case "douyu" ->
                    Material.ORANGE_WOOL;

            case "huya" ->
                    Material.YELLOW_WOOL;

            case "dlive" ->
                    Material.CYAN_WOOL;

            case "nimotv" ->
                    Material.MAGENTA_WOOL;

            default ->
                    Material.GRAY_WOOL;
        };
    }

    private String capitalize(String text) {

        if (text == null || text.isEmpty()) {
            return text;
        }

        return text.substring(0, 1).toUpperCase()
                + text.substring(1).toLowerCase();
    }
}