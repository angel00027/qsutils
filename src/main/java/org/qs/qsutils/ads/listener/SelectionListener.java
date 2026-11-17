package org.qs.qsutils.ads.listener;

import org.bukkit.Location;
import org.bukkit.NamespacedKey;
import org.bukkit.block.Block;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataContainer;
import org.bukkit.persistence.PersistentDataType;
import org.qs.qsutils.Qsutils;
import org.qs.qsutils.ads.AdSelection;
import org.qs.qsutils.ads.AdWand;
import org.qs.qsutils.ads.SelectionManager;
import org.qs.qsutils.util.ColorUtil2;

public class SelectionListener implements Listener {

    private final Qsutils plugin;
    private final SelectionManager selectionManager;

    public SelectionListener(Qsutils plugin, SelectionManager selectionManager) {
        this.plugin = plugin;
        this.selectionManager = selectionManager;
    }

    @EventHandler
    public void onSelect(PlayerInteractEvent event) {

        if (event.getClickedBlock() == null) return;

        ItemStack item = event.getItem();
        if (item == null || !item.hasItemMeta()) return;

        ItemMeta meta = item.getItemMeta();
        if (meta == null) return;

        PersistentDataContainer container = meta.getPersistentDataContainer();

        Integer wand = container.get(
                new NamespacedKey(plugin, AdWand.WAND_KEY),
                PersistentDataType.INTEGER
        );

        if (wand == null) return;

        Action action = event.getAction();

        if (action != Action.LEFT_CLICK_BLOCK && action != Action.RIGHT_CLICK_BLOCK) {
            return;
        }

        event.setCancelled(true);

        Player player = event.getPlayer();
        Block block = event.getClickedBlock();

        // ✔️ FIX IMPORTANTE: centrar bloque
        Location loc = block.getLocation().add(0.5, 0.5, 0.5);

        AdSelection selection = selectionManager.getSelection(player.getUniqueId());
        if (selection == null) return;

        // =====================================================
        // POS1
        // =====================================================
        if (action == Action.LEFT_CLICK_BLOCK) {

            selection.setPos1(loc.clone());

            player.sendMessage(ColorUtil2.parse(
                    "&aPos1 seteada: &f" +
                            loc.getBlockX() + "&7, &f" +
                            loc.getBlockY() + "&7, &f" +
                            loc.getBlockZ()
            ));

            return;
        }

        // =====================================================
        // POS2
        // =====================================================
        if (action == Action.RIGHT_CLICK_BLOCK) {

            selection.setPos2(loc.clone());

            player.sendMessage(ColorUtil2.parse(
                    "&bPos2 seteada: &f" +
                            loc.getBlockX() + "&7, &f" +
                            loc.getBlockY() + "&7, &f" +
                            loc.getBlockZ()
            ));

            if (selection.isComplete()) {

                player.sendMessage(ColorUtil2.parse(
                        "&eSelección completada."
                ));

                // ✔️ FIX recomendado: normalizar selección aquí si existe método
                selection.normalize(); // si lo tienes, MUY recomendado
            }
        }
    }
}