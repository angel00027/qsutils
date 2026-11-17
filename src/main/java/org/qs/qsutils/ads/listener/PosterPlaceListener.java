package org.qs.qsutils.ads.listener;

import org.bukkit.Bukkit;
import org.bukkit.ChatColor;
import org.bukkit.Location;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.entity.GlowItemFrame;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.hanging.HangingBreakByEntityEvent;
import org.bukkit.event.hanging.HangingBreakEvent;
import org.bukkit.event.player.PlayerInteractEntityEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataContainer;
import org.bukkit.persistence.PersistentDataType;
import org.qs.qsutils.Qsutils;
import org.qs.qsutils.ads.AdManager;
import org.qs.qsutils.ads.ResizeMode;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

public class PosterPlaceListener implements Listener {

    private final Qsutils plugin;
    private final AdManager adManager;
    private final Map<String, Long> posterButtonCooldowns =
            new ConcurrentHashMap<>();

    public PosterPlaceListener(Qsutils plugin) {
        this.plugin = plugin;
        this.adManager = plugin.getAdManager();
    }

    // =====================================================
    // PEGAR EL PÓSTER: Click derecho sobre una pared
    // =====================================================
    @EventHandler(priority = EventPriority.HIGH)
    public void onInteract(PlayerInteractEvent event) {

        if (event.getAction() != Action.RIGHT_CLICK_BLOCK) {
            return;
        }

        if (event.getHand() != EquipmentSlot.HAND) {
            return;
        }

        Player player = event.getPlayer();

        ItemStack item = player.getInventory().getItemInMainHand();

        if (!adManager.isPosterItem(item)) {
            return;
        }

        // No abrir cofres/interactores ni nada más al pegar
        event.setCancelled(true);

        Block clicked = event.getClickedBlock();

        if (clicked == null) {
            return;
        }

        BlockFace face = event.getBlockFace();

        // Solo se pega en paredes laterales (N/S/E/W)
        if (face != BlockFace.NORTH
                && face != BlockFace.SOUTH
                && face != BlockFace.EAST
                && face != BlockFace.WEST) {

            player.sendMessage("§cPega el póster en una pared lateral (norte, sur, este u oeste).");
            return;
        }

        String image = adManager.getPosterImage(item);
        int[] size = adManager.getPosterSize(item);
        String posterId = adManager.getPosterId(item);
        java.util.UUID owner = adManager.getPosterOwner(item);
        String posterName = adManager.getPosterName(item);

        if (image == null || size == null || posterId == null) {
            player.sendMessage("§cItem de póster dañado. Vuelve a generarlo con /ads item.");
            return;
        }

        ResizeMode mode = adManager.getPosterMode(item);

        Location anchor =
                clicked.getLocation().add(0.5, 0.5, 0.5);

        adManager.placePoster(
                player,
                anchor,
                face,
                image,
                size[0],
                size[1],
                mode,
                posterId,
                owner,
                posterName
        );

        // Consumir el item al pegarlo (configurable en ad-items.consume-on-place)
        if (plugin.getConfig().getBoolean("ad-items.consume-on-place", true)) {

            int amount = item.getAmount();

            if (amount > 1) {
                item.setAmount(amount - 1);
            } else {
                player.getInventory().setItemInMainHand(null);
            }
        }
    }

    // =====================================================
    // PREVENIR MODIFICAR LOS FRAMES DEL PÓSTER YA PEGADO
    // (Los botones se manejan aparte, en onButtonInteract)
    // =====================================================
    @EventHandler(priority = EventPriority.MONITOR)
    public void onInteractFrame(PlayerInteractEntityEvent event) {

        if (event.getHand() != EquipmentSlot.HAND) {
            return;
        }

        if (!(event.getRightClicked() instanceof GlowItemFrame frame)) {
            return;
        }

        if (isPosterFrame(frame) && getButtonAction(frame) == null) {
            event.setCancelled(true);
        }
    }

    // =====================================================
    // BOTONES DEL PÓSTER (estilo InteractiveBoard)
    // Click (der o izq) sobre un botón ejecuta su acción.
    // =====================================================
    @EventHandler(priority = EventPriority.HIGH)
    public void onButtonInteract(PlayerInteractEntityEvent event) {

        if (event.getHand() != EquipmentSlot.HAND) {
            return;
        }

        if (!(event.getRightClicked() instanceof GlowItemFrame frame)) {
            return;
        }

        String action = getButtonAction(frame);

        if (action == null) {
            return;
        }

        event.setCancelled(true);

        ejecutarBoton(event.getPlayer(), frame, action);
    }

    @EventHandler(priority = EventPriority.HIGH)
    public void onButtonAttack(EntityDamageByEntityEvent event) {

        if (!(event.getEntity() instanceof GlowItemFrame frame)) {
            return;
        }

        if (!(event.getDamager() instanceof Player player)) {
            return;
        }

        String action = getButtonAction(frame);

        if (action == null) {
            return;
        }

        event.setCancelled(true);

        ejecutarBoton(player, frame, action);
    }

    private void ejecutarBoton(Player player, GlowItemFrame frame, String action) {

        String posterId = frame.getPersistentDataContainer()
                .get(adManager.getPosterIdKey(), PersistentDataType.STRING);

        String key = player.getUniqueId() + ":" +
                (posterId != null ? posterId : frame.getEntityId());

        long now = System.currentTimeMillis();
        long last = posterButtonCooldowns.getOrDefault(key, 0L);
        long cooldown = Math.max(
                250,
                plugin.getConfig().getLong("ad-items.button-cooldown", 1000)
        );

        if (now - last < cooldown) {
            return;
        }

        posterButtonCooldowns.put(key, now);

        if (action.startsWith("command:")) {

            String cmd = action.substring("command:".length()).trim()
                    .replace("<player>", player.getName());

            if (!cmd.isEmpty()) {
                Bukkit.dispatchCommand(Bukkit.getConsoleSender(), cmd);
            }

        } else if (action.startsWith("player_command:")) {

            String cmd = action.substring("player_command:".length()).trim()
                    .replace("<player>", player.getName());

            if (!cmd.isEmpty()) {
                Bukkit.dispatchCommand(player, cmd);
            }

        } else if (action.startsWith("message:")) {

            String msg = action.substring("message:".length()).trim();
            player.sendMessage(ChatColor.translateAlternateColorCodes('&', msg));

        } else if (action.startsWith("broadcast:")) {

            String msg = action.substring("broadcast:".length()).trim();
            Bukkit.broadcastMessage(ChatColor.translateAlternateColorCodes('&', msg));
        }
    }

    private String getButtonAction(GlowItemFrame frame) {

        PersistentDataContainer pdc =
                frame.getPersistentDataContainer();

        if (!pdc.has(adManager.getPosterButtonKey(), PersistentDataType.STRING)) {
            return null;
        }

        return pdc.get(adManager.getPosterButtonKey(), PersistentDataType.STRING);
    }

    // =====================================================
    // RETIRAR PÓSTER PEGADO
    // Solo los frames que vinieron de items (pósters) pueden
    // retirarse: al romperlos un jugador suelta el item único.
    // Explosiones, pistones o falta de bloque no lo destruyen.
    // =====================================================
    @EventHandler(priority = EventPriority.HIGH)
    public void onDamageFrame(EntityDamageByEntityEvent event) {

        if (!(event.getEntity() instanceof GlowItemFrame frame)) {
            return;
        }

        if (!isPosterFrame(frame) || !frame.isValid()) {
            return;
        }

        // Un botón no retira el póster ni se rompe (se maneja arriba)
        if (getButtonAction(frame) != null) {
            return;
        }

        event.setCancelled(true);

        // Solo el dueño puede retirarlo; mobs/proyectiles no
        if (event.getDamager() instanceof Player player) {
            retirarPoster(frame, player);
        }
    }

    @EventHandler(priority = EventPriority.HIGH)
    public void onBreakFrame(HangingBreakEvent event) {

        if (!(event.getEntity() instanceof GlowItemFrame frame)) {
            return;
        }

        if (!isPosterFrame(frame) || !frame.isValid()) {
            return;
        }

        // Un botón no retira el póster
        if (getButtonAction(frame) != null) {
            return;
        }

        event.setCancelled(true);

        // Romper con la mano devuelve el póster a su dueño
        if (event instanceof HangingBreakByEntityEvent byEntity
                && byEntity.getRemover() instanceof Player player) {

            retirarPoster(frame, player);
        }
    }

    private void retirarPoster(GlowItemFrame frame, Player player) {
        adManager.retirarPoster(frame, player);
    }

    private boolean isPosterFrame(GlowItemFrame frame) {

        PersistentDataContainer pdc =
                frame.getPersistentDataContainer();

        return pdc.has(
                adManager.getPosterIdKey(),
                PersistentDataType.STRING
        );
    }
}