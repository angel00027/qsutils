package org.qs.qsutils.holomenu;

import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.player.PlayerAnimationEvent;
import org.bukkit.event.player.PlayerAnimationType;
import org.bukkit.event.player.PlayerChangedWorldEvent;
import org.bukkit.event.player.PlayerInteractEntityEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.player.PlayerTeleportEvent;
import org.bukkit.event.player.PlayerToggleSneakEvent;

public final class HoloMenuListener implements Listener {

    private final HoloMenuManager manager;
    public HoloMenuListener(HoloMenuManager manager) {
        this.manager = manager;
    }

    // Clic izquierdo (siempre llega como "swing", incluso al aire con la mano vacía)
    @EventHandler(priority = EventPriority.LOWEST)
    public void onSwing(PlayerAnimationEvent e) {
        if (e.getAnimationType() != PlayerAnimationType.ARM_SWING) return;
        if (!manager.hasSession(e.getPlayer())) return;
        manager.click(e.getPlayer());
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void onInteract(PlayerInteractEvent e) {
        Player p = e.getPlayer();
        if (!manager.hasSession(p) || e.getAction() == Action.PHYSICAL) return;
        if (manager.isHovering(p)) {
            e.setCancelled(true);
            manager.click(p);
        }
    }

    // Clic derecho sobre la Interaction invisible que sigue al botón mirado
    @EventHandler(priority = EventPriority.LOWEST)
    public void onInteractEntity(PlayerInteractEntityEvent e) {
        Player p = e.getPlayer();
        if (!manager.hasSession(p)) return;
        if (manager.isClicker(p, e.getRightClicked()) || manager.isHovering(p)) {
            e.setCancelled(true);
            manager.click(p);
        }
    }

    // Que al pulsar un botón no se golpee a un mob/jugador que esté detrás
    @EventHandler(priority = EventPriority.LOWEST)
    public void onDamage(EntityDamageByEntityEvent e) {
        if (e.getDamager() instanceof Player p && manager.hasSession(p) && manager.isHovering(p)) {
            e.setCancelled(true);
        }
    }

    // Mobs de la vista previa: ni daño, ni fuego, ni objetivo de otros mobs, ni clic derecho
    @EventHandler(priority = EventPriority.LOWEST, ignoreCancelled = true)
    public void onPreviewDamage(org.bukkit.event.entity.EntityDamageEvent e) {
        if (manager.isPreviewMob(e.getEntity())) e.setCancelled(true);
    }

    @EventHandler(priority = EventPriority.LOWEST, ignoreCancelled = true)
    public void onPreviewCombust(org.bukkit.event.entity.EntityCombustEvent e) {
        if (manager.isPreviewMob(e.getEntity())) e.setCancelled(true);
    }

    @EventHandler(priority = EventPriority.LOWEST, ignoreCancelled = true)
    public void onPreviewTarget(org.bukkit.event.entity.EntityTargetEvent e) {
        if (manager.isPreviewMob(e.getTarget()) || manager.isPreviewMob(e.getEntity())) e.setCancelled(true);
    }

    @EventHandler(priority = EventPriority.LOWEST, ignoreCancelled = true)
    public void onPreviewInteract(PlayerInteractEntityEvent e) {
        if (manager.isPreviewMob(e.getRightClicked())) e.setCancelled(true);
    }

    @EventHandler
    public void onSneak(PlayerToggleSneakEvent e) {
        if (manager.isSneakToClose() && e.isSneaking() && manager.hasSession(e.getPlayer())) {
            manager.close(e.getPlayer(), true);
        }
    }

    // Addons: al apagarse un plugin se quitan sus integraciones y menús
    @EventHandler
    public void onPluginDisable(org.bukkit.event.server.PluginDisableEvent e) {
        manager.unregisterAll(e.getPlugin());
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent e) {
        manager.close(e.getPlayer(), false);
    }

    @EventHandler
    public void onWorld(PlayerChangedWorldEvent e) {
        manager.close(e.getPlayer(), false);
    }

    @EventHandler
    public void onTeleport(PlayerTeleportEvent e) {
        if (!manager.hasSession(e.getPlayer())) return;
        if (e.getTo() == null || e.getFrom().getWorld() != e.getTo().getWorld()
                || e.getFrom().distanceSquared(e.getTo()) > 9) {
            manager.close(e.getPlayer(), false);
        }
    }

    @EventHandler
    public void onDeath(PlayerDeathEvent e) {
        manager.close(e.getEntity(), false);
    }
}
