package org.qs.qsutils.ads.listener;

import org.bukkit.NamespacedKey;
import org.bukkit.entity.ItemFrame;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityExplodeEvent;
import org.bukkit.event.hanging.HangingBreakByEntityEvent;
import org.bukkit.persistence.PersistentDataType;
import org.qs.qsutils.Qsutils;

public class AdProtectionListener implements Listener {

    private final NamespacedKey displayKey;
    private final NamespacedKey buttonKey;

    public AdProtectionListener(Qsutils plugin) {

        this.displayKey =
                new NamespacedKey(plugin, "ad_display");

        this.buttonKey =
                new NamespacedKey(plugin, "ad_button");
    }

    // =====================================================
    // CHECK IF PROTECTED
    // =====================================================

    private boolean isProtected(ItemFrame frame) {

        return frame.getPersistentDataContainer().has(
                displayKey,
                PersistentDataType.STRING
        ) || frame.getPersistentDataContainer().has(
                buttonKey,
                PersistentDataType.STRING
        );
    }

    // =====================================================
    // DAMAGE
    // =====================================================

    @EventHandler
    public void onDamage(EntityDamageByEntityEvent event) {

        if (!(event.getEntity() instanceof ItemFrame frame)) {
            return;
        }

        if (!isProtected(frame)) {
            return;
        }

        event.setCancelled(true);
    }

    // =====================================================
    // BREAK
    // =====================================================

    @EventHandler
    public void onBreak(HangingBreakByEntityEvent event) {

        if (!(event.getEntity() instanceof ItemFrame frame)) {
            return;
        }

        if (!isProtected(frame)) {
            return;
        }

        event.setCancelled(true);
    }

    // =====================================================
    // EXPLOSIONS
    // =====================================================

    @EventHandler
    public void onExplode(EntityExplodeEvent event) {

        event.blockList().removeIf(block ->
                block.getState() instanceof ItemFrame
        );
    }
}