package org.qs.qsutils.streamer.listener;

import org.bukkit.Material;
import org.bukkit.Sound;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.inventory.ItemStack;
import org.qs.qsutils.Qsutils;
import org.qs.qsutils.streamer.SetupStep;
import org.qs.qsutils.streamer.StreamerData;
import org.qs.qsutils.streamer.StreamerSetupSession;
import org.qs.qsutils.streamer.holder.StreamerGUIHolder;

public class StreamerGUIListener implements Listener {

    private final Qsutils plugin;

    public StreamerGUIListener(Qsutils plugin) {
        this.plugin = plugin;
    }

    @EventHandler
    public void onClick(InventoryClickEvent event) {

        if (!(event.getWhoClicked() instanceof Player player)) {
            return;
        }

        if (!(event.getInventory().getHolder() instanceof StreamerGUIHolder)) {
            return;
        }

        event.setCancelled(true);

        ItemStack item = event.getCurrentItem();

        if (item == null || !item.hasItemMeta()) {
            return;
        }

        // =====================================================
        // CLOSE BUTTON
        // =====================================================

        String closeMaterialName =
                plugin.getConfig().getString(
                        "streamer.gui.close-button.material",
                        "BARRIER"
                );

        Material closeMaterial =
                Material.matchMaterial(closeMaterialName);

        if (closeMaterial != null
                && item.getType() == closeMaterial) {

            player.closeInventory();

            player.playSound(
                    player.getLocation(),
                    Sound.UI_BUTTON_CLICK,
                    1f,
                    1f
            );

            return;
        }

        // =====================================================
        // DETECT PLATFORM DYNAMICALLY
        // =====================================================

        ConfigurationSection section =
                plugin.getConfig().getConfigurationSection(
                        "streamer.platforms"
                );

        if (section == null) {
            return;
        }

        String platform = null;

        for (String key : section.getKeys(false)) {

            String path =
                    "streamer.platforms." + key;

            String materialName =
                    plugin.getConfig().getString(
                            path + ".material"
                    );

            if (materialName == null) {
                continue;
            }

            Material material =
                    Material.matchMaterial(materialName);

            if (material == null) {
                continue;
            }

            if (item.getType() == material) {
                platform = key.toLowerCase();
                break;
            }
        }

        if (platform == null) {
            return;
        }

        // =====================================================
        // CHECK EXISTING STREAMER
        // =====================================================

        StreamerData streamer =
                plugin.getStreamerManager().getStreamer(
                        player.getName(),
                        platform
                );

        // =====================================================
        // OPEN EDIT MENU
        // =====================================================

        if (streamer != null) {

            player.closeInventory();

            plugin.getStreamerEditGUI().open(
                    player,
                    streamer
            );

            player.playSound(
                    player.getLocation(),
                    Sound.UI_BUTTON_CLICK,
                    1f,
                    1f
            );

            return;
        }

        // =====================================================
        // CREATE NEW STREAMER
        // =====================================================

        plugin.getStreamerSetupManager().createSession(
                player.getUniqueId(),
                new StreamerSetupSession(
                        platform,
                        SetupStep.USER
                )
        );

        player.closeInventory();

        player.sendMessage(
                "§aEscribe tu nombre de canal."
        );

        player.playSound(
                player.getLocation(),
                Sound.UI_BUTTON_CLICK,
                1f,
                1f
        );
    }
}