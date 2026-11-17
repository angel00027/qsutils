package org.qs.qsutils.elevator;

import org.bukkit.Location;
import org.bukkit.Sound;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerMoveEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.player.PlayerToggleSneakEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.event.block.Action;
import org.qs.qsutils.Qsutils;
import org.qs.qsutils.util.ColorUtil2;
import org.qs.qsutils.util.ItemSerializer;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

public class ElevatorListener implements Listener {

    private static final long COOLDOWN_MS = 400L;

    private final Qsutils plugin;
    private final Map<UUID, Long> cooldowns = new HashMap<>();

    public ElevatorListener(Qsutils plugin) {
        this.plugin = plugin;
    }

    @EventHandler(ignoreCancelled = true)
    public void onQuit(PlayerQuitEvent event) {
        cooldowns.remove(event.getPlayer().getUniqueId());
    }

    // =========================================================
    // ACTIVAR BLOQUE (shift + clic derecho con la herramienta)
    // =========================================================
    @EventHandler(ignoreCancelled = true)
    public void onActivate(PlayerInteractEvent event) {
        if (event.getAction() != Action.RIGHT_CLICK_BLOCK) return;
        if (event.getHand() != EquipmentSlot.HAND) return;

        Player player = event.getPlayer();
        if (!player.isSneaking()) return;

        ElevatorManager manager = plugin.getElevatorManager();
        if (manager == null || !manager.isEnabled()) return;

        Block block = event.getClickedBlock();
        if (block == null) return;

        ItemStack item = event.getItem();
        if (item == null || item.getType() != manager.getActivatorMaterial()) return;

        // solo bloques configurados pueden ser ascensor (evita afectar otros)
        if (!manager.isConfiguredMaterial(block.getType())) {
            event.setCancelled(true);
            sendMessage(player, manager.getNotConfigBlockMessage());
            return;
        }

        if (manager.isRegisteredBlock(block)) {
            event.setCancelled(true);
            sendMessage(player, manager.getAlreadyRegisteredMessage());
            return;
        }

        String owner = player.getUniqueId().toString();
        int max = manager.getMaxBlocks(player);
        if (manager.countOwnedBlocks(owner) >= max) {
            event.setCancelled(true);
            sendMessage(player, manager.getLimitReachedMessage().replace("{limit}", String.valueOf(max)));
            return;
        }

        String id = manager.registerBlock(block, null, null, owner, null);
        event.setCancelled(true);

        sendMessage(player, manager.getActivatedMessage().replace("{id}", id));
    }

    // =========================================================
    // ROMPER BLOQUE (SOLO shift+clic, devolviendo el item al jugador)
    // =========================================================
    @EventHandler(ignoreCancelled = true)
    public void onBreak(BlockBreakEvent event) {
        ElevatorManager manager = plugin.getElevatorManager();
        if (manager == null || !manager.isEnabled()) return;

        Block block = event.getBlock();

        ElevatorManager.ElevatorBlockData data = manager.getElevatorBlockData(block);
        if (data == null) return;

        Player player = event.getPlayer();

        // solo el dueño (o un admin) puede romper el ascensor
        if (data.owner() != null
                && !data.owner().equalsIgnoreCase(player.getUniqueId().toString())
                && !player.hasPermission("qsutils.elevator.admin")) {
            event.setCancelled(true);
            sendMessage(player, manager.getBreakNotOwnerMessage());
            return;
        }

        // para romper un ascensor hay que agacharse y picar
        if (!player.isSneaking()) {
            event.setCancelled(true);
            sendMessage(player, manager.getBreakNotSneakingMessage());
            return;
        }

        manager.unregisterBlock(block);

        // recuperar el item del ascensor (si se guardó al colocar, o el definido en config)
        ItemStack item = null;
        if (data.itemData() != null && !data.itemData().isEmpty()) {
            item = ItemSerializer.fromBase64(data.itemData());
        }
        if (item == null) {
            item = manager.buildItemForMaterial(block.getType());
        }

        // devolvemos el item al jugador (suelta si no hay espacio)
        if (item != null) {
            event.setDropItems(false);
            HashMap<Integer, ItemStack> leftover = player.getInventory().addItem(item);
            if (!leftover.isEmpty()) {
                block.getWorld().dropItemNaturally(
                        block.getLocation().add(0.5, 0.5, 0.5),
                        leftover.get(0)
                );
            }
        }

        player.sendMessage(ColorUtil2.parse(manager.getRemovedMessage()));
    }

    // =========================================================
    // SUBIR (SALTO)
    // =========================================================
    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onMove(PlayerMoveEvent event) {
        ElevatorManager manager = plugin.getElevatorManager();
        if (manager == null || !manager.isEnabled()) return;

        Player player = event.getPlayer();
        if (!player.hasPermission("qsutils.elevator")) return;

        if (event.getFrom() == null || event.getTo() == null) return;

        // solo mientras asciende
        if (event.getTo().getY() <= event.getFrom().getY()) return;

        // debe tratarse de un salto (en el suelo o con velocidad vertical)
        if (!player.isOnGround() && player.getVelocity().getY() <= 0.0) return;

        // el bloque bajo los pies debe ser de ascensor
        Block under = event.getFrom().getBlock().getRelative(BlockFace.DOWN);
        if (!manager.isElevatorAt(under)) return;

        if (!consumeCooldown(player)) return;

        Location target = manager.findFloor(player, 1);
        if (target == null) {
            sendMessage(player, manager.getNoUpMessage());
            return;
        }

        teleport(player, target, manager);
    }

    // =========================================================
    // BAJAR (AGACHARSE)
    // =========================================================
    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onSneak(PlayerToggleSneakEvent event) {
        if (!event.isSneaking()) return;

        ElevatorManager manager = plugin.getElevatorManager();
        if (manager == null || !manager.isEnabled()) return;

        Player player = event.getPlayer();
        if (!player.hasPermission("qsutils.elevator")) return;

        if (!isOnElevator(player, manager)) return;
        if (!consumeCooldown(player)) return;

        Location target = manager.findFloor(player, -1);
        if (target == null) {
            sendMessage(player, manager.getNoDownMessage());
            return;
        }

        teleport(player, target, manager);
    }

    private boolean isOnElevator(Player player, ElevatorManager manager) {
        Block under = player.getLocation().getBlock().getRelative(BlockFace.DOWN);
        return manager.isElevatorAt(under);
    }

    private boolean consumeCooldown(Player player) {
        long now = System.currentTimeMillis();
        Long last = cooldowns.get(player.getUniqueId());
        if (last != null && now - last < COOLDOWN_MS) return false;
        cooldowns.put(player.getUniqueId(), now);
        return true;
    }

    private void sendMessage(Player player, String raw) {
        if (raw == null || raw.isEmpty()) return;
        player.sendMessage(ColorUtil2.parse(raw));
    }

    private void teleport(Player player, Location target, ElevatorManager manager) {
        player.teleport(target);

        try {
            Sound sound = Sound.valueOf(manager.getSoundName().toUpperCase());
            player.playSound(target, sound, manager.getSoundVolume(), manager.getSoundPitch());
        } catch (Exception ignored) {}

        String message = manager.getMessage();
        if (message != null && !message.isEmpty()) {
            int floor = target.getBlockY() - 1;
            message = message
                    .replace("{floor}", String.valueOf(floor))
                    .replace("{player}", player.getName());
            player.sendMessage(ColorUtil2.parse(message));
        }
    }
}