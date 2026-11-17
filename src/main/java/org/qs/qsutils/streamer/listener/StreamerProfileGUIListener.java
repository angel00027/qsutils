package org.qs.qsutils.streamer.listener;

import net.kyori.adventure.text.event.ClickEvent;
import org.bukkit.NamespacedKey;
import org.bukkit.Sound;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;
import org.qs.qsutils.Qsutils;
import org.qs.qsutils.streamer.StreamerData;
import org.qs.qsutils.streamer.holder.StreamerProfileHolder;
import org.qs.qsutils.util.ColorUtil2;

import java.util.List;

public class StreamerProfileGUIListener implements Listener {

    private final Qsutils plugin;

    private final NamespacedKey buttonKey;
    private final NamespacedKey streamIdKey;

    public StreamerProfileGUIListener(Qsutils plugin) {

        this.plugin = plugin;

        this.buttonKey =
                new NamespacedKey(plugin, "button");

        this.streamIdKey =
                new NamespacedKey(plugin, "stream_id");
    }

    @EventHandler
    public void onClick(InventoryClickEvent event) {

        if (!(event.getWhoClicked() instanceof Player player)) {
            return;
        }

        if (!(event.getView().getTopInventory().getHolder()
                instanceof StreamerProfileHolder holder)) {
            return;
        }

        event.setCancelled(true);

        ItemStack item = event.getCurrentItem();

        if (item == null || item.getType().isAir()) {
            return;
        }

        if (!item.hasItemMeta()) {
            return;
        }

        ItemMeta meta = item.getItemMeta();

        String owner = holder.getStreamerId();

        // =====================================================
        // BUTTON ACTIONS
        // =====================================================

        String button = meta.getPersistentDataContainer()
                .get(buttonKey, PersistentDataType.STRING);

        // =====================================================
        // BACK BUTTON
        // =====================================================

        if ("back".equalsIgnoreCase(button)) {

            player.closeInventory();

            plugin.getStreamerListGUI()
                    .open(player, 1);

            player.playSound(
                    player.getLocation(),
                    Sound.UI_BUTTON_CLICK,
                    1f,
                    1f
            );

            return;
        }

        // =====================================================
        // VOTE BUTTON
        // =====================================================

        if ("vote".equalsIgnoreCase(button)) {

            if (owner.equalsIgnoreCase(player.getName())) {

                player.sendMessage(
                        ColorUtil2.parse("&cNo puedes votarte.")
                );

                player.playSound(
                        player.getLocation(),
                        Sound.ENTITY_VILLAGER_NO,
                        1f,
                        1f
                );

                return;
            }

            if (plugin.getStreamerManager()
                    .hasVotedAny(player.getUniqueId())) {

                player.sendMessage(
                        ColorUtil2.parse("&cYa has votado a un streamer.")
                );

                player.playSound(
                        player.getLocation(),
                        Sound.ENTITY_VILLAGER_NO,
                        1f,
                        1f
                );

                return;
            }

            boolean success =
                    plugin.getStreamerManager().addVote(
                            owner,
                            player.getUniqueId()
                    );

            if (!success) {

                player.sendMessage(
                        ColorUtil2.parse("&cNo se pudo registrar el voto.")
                );

                return;
            }

            // CHECK REWARDS
            plugin.getStreamerRewardManager()
                    .checkRewards(player, owner);

            player.sendMessage(
                    ColorUtil2.parse(
                            "&aHas votado por &f" + owner
                    )
            );

            player.playSound(
                    player.getLocation(),
                    Sound.ENTITY_PLAYER_LEVELUP,
                    1f,
                    1f
            );

            plugin.getStreamerProfileGUI()
                    .open(player, owner);

            return;
        }

        // =====================================================
        // STREAM BUTTONS
        // =====================================================

        String streamId = meta.getPersistentDataContainer()
                .get(streamIdKey, PersistentDataType.STRING);

        if (streamId == null || streamId.isEmpty()) {
            return;
        }

        StreamerData data = plugin.getStreamerManager()
                .getStreamersByOwner(owner)
                .stream()
                .filter(s -> s.id().equalsIgnoreCase(streamId))
                .findFirst()
                .orElse(null);

        if (data == null) {

            player.sendMessage(
                    ColorUtil2.parse("&cNo se encontró el streamer.")
            );

            return;
        }

        player.closeInventory();

        // =====================================================
        // MESSAGES
        // =====================================================

        List<String> lines =
                plugin.getMessageManager()
                        .getList("messages.stream-info");

        for (String line : lines) {

            player.sendMessage(
                    plugin.getMessageManager().apply(
                            line,
                            capitalize(data.platform()),
                            data.user(),
                            owner
                    )
            );
        }

        player.sendMessage(
                plugin.getMessageManager()
                        .getComponent("open-stream")
                        .clickEvent(
                                ClickEvent.openUrl(data.url())
                        )
        );

        player.playSound(
                player.getLocation(),
                Sound.UI_BUTTON_CLICK,
                1f,
                1f
        );
    }

    private String capitalize(String text) {

        if (text == null || text.isEmpty()) {
            return text;
        }

        return text.substring(0, 1).toUpperCase()
                + text.substring(1).toLowerCase();
    }
}