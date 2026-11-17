package org.qs.qsutils.ads.listener;

import org.bukkit.ChatColor;
import org.bukkit.Location;
import org.bukkit.block.BlockFace;
import org.bukkit.entity.ItemFrame;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.player.PlayerInteractEntityEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.persistence.PersistentDataType;
import org.qs.qsutils.ads.AdDisplay;
import org.qs.qsutils.ads.AdManager;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

public class AdClickListener implements Listener {

    private final AdManager adManager;
    private final Map<String, Long> cooldowns = new ConcurrentHashMap<>();

    public AdClickListener(AdManager adManager) {
        this.adManager = adManager;
    }

    // 🔹 CLIC DERECHO (Interactuar con el botón)
    // OJO: NO usar PlayerInteractAtEntityEvent además de este:
    // Paper dispara ambos ante un SOLO click y se ejecutaría doble.
    @EventHandler
    public void onClickRight(PlayerInteractEntityEvent event) {
        // Evitar doble ejecución con la mano secundaria (Off-hand)
        if (event.getHand() != EquipmentSlot.HAND) return;

        if (event.getRightClicked() instanceof ItemFrame frame) {
            if (procesarClicZona(event.getPlayer(), frame)) {
                event.setCancelled(true);
                return;
            }

            if (procesarClicBoton(event.getPlayer(), frame)) {
                event.setCancelled(true);
            }
        }
    }

    // 🔹 CLIC IZQUIERDO (Golpear o romper el botón)
    @EventHandler
    public void onClickLeft(EntityDamageByEntityEvent event) {
        if (event.getDamager() instanceof Player player && event.getEntity() instanceof ItemFrame frame) {
            if (procesarClicBoton(player, frame)) {
                event.setCancelled(true);
            }
        }
    }

    // =====================================================
    // ZONAS CLICABLES DENTRO DE LA IMAGEN (InteractiveBoard)
    // Detecta el click sobre un frame del cartel y lo mapea
    // a una zona (tile) configurada con /ads zone.
    // =====================================================
    private boolean procesarClicZona(Player player, ItemFrame frame) {

        if (!frame.getPersistentDataContainer().has(adManager.getAdDisplayKey(), PersistentDataType.STRING)) {
            return false;
        }

        String displayId = frame.getPersistentDataContainer()
                .get(adManager.getAdDisplayKey(), PersistentDataType.STRING);

        if (displayId == null) return false;

        AdDisplay display = adManager.getDisplay(displayId.toLowerCase());
        if (display == null) return false;

        String action = hitZone(display, frame);
        if (action == null) return false;

        // Ejecutar con el mismo cooldown del display
        String key = player.getUniqueId() + ":" + display.getId();
        long now = System.currentTimeMillis();
        long last = cooldowns.getOrDefault(key, 0L);
        long cooldown = display.getCooldownMillis();

        if (now - last < 250) {
            return true;
        }

        if (now - last < cooldown) {
            long remaining = cooldown - (now - last);
            player.sendMessage(ChatColor.RED + "Espera " + Math.max(1, (remaining + 999) / 1000) + "s.");
            return true;
        }

        cooldowns.put(key, now);

        ejecutarAccionZona(player, display, action);
        return true;
    }

    private String hitZone(AdDisplay display, ItemFrame frame) {

        Map<String, AdManager.ButtonConfig> buttons = display.getButtons();

        if (buttons == null || buttons.isEmpty()) {
            return null;
        }

        Location pos1 = display.getPos1();
        Location pos2 = display.getPos2();

        if (pos1 == null || pos2 == null) return null;

        int minX = Math.min(pos1.getBlockX(), pos2.getBlockX());
        int maxX = Math.max(pos1.getBlockX(), pos2.getBlockX());
        int minY = Math.min(pos1.getBlockY(), pos2.getBlockY());
        int maxY = Math.max(pos1.getBlockY(), pos2.getBlockY());
        int minZ = Math.min(pos1.getBlockZ(), pos2.getBlockZ());
        int maxZ = Math.max(pos1.getBlockZ(), pos2.getBlockZ());

        boolean wallOnX = minX != maxX;
        int width = wallOnX ? (maxX - minX) + 1 : (maxZ - minZ) + 1;
        int height = (maxY - minY) + 1;

        int bx = frame.getLocation().getBlockX();
        int by = frame.getLocation().getBlockY();
        int bz = frame.getLocation().getBlockZ();

        int renderX = wallOnX ? (bx - minX) : (bz - minZ);
        int row = maxY - by;

        int col = renderX;
        if (wallOnX && display.getFacing() == BlockFace.NORTH) {
            col = (width - 1) - renderX;
        } else if (!wallOnX && display.getFacing() == BlockFace.EAST) {
            col = (width - 1) - renderX;
        }

        for (Map.Entry<String, AdManager.ButtonConfig> entry : buttons.entrySet()) {

            AdManager.ButtonConfig btn = entry.getValue();

            if (btn.zoneW <= 0 || btn.zoneH <= 0) {
                continue;
            }

            if (col < btn.zoneX || col >= btn.zoneX + btn.zoneW) {
                continue;
            }

            if (row < btn.zoneY || row >= btn.zoneY + btn.zoneH) {
                continue;
            }

            // Acción explícita, si no el propio nombre (ad_next/ad_prev)
            if (btn.action != null && !btn.action.isBlank()) {
                return btn.action;
            }

            return entry.getKey().toLowerCase();
        }

        return null;
    }

    private void ejecutarAccionZona(Player player, AdDisplay display, String action) {

        switch (action) {
            case "ad_next" -> {
                display.setTicks(0);
                display.nextPage();
                adManager.renderDisplay(display);
            }
            case "ad_prev" -> {
                display.setTicks(0);
                display.prevPage();
                adManager.renderDisplay(display);
            }
            default -> {
                if (action.startsWith("command:")) {
                    String cmd = action.substring("command:".length()).trim()
                            .replace("<player>", player.getName());
                    if (!cmd.isEmpty()) {
                        org.bukkit.Bukkit.dispatchCommand(org.bukkit.Bukkit.getConsoleSender(), cmd);
                    }
                } else if (action.startsWith("player_command:")) {
                    String cmd = action.substring("player_command:".length()).trim()
                            .replace("<player>", player.getName());
                    if (!cmd.isEmpty()) {
                        org.bukkit.Bukkit.dispatchCommand(player, cmd);
                    }
                } else if (action.startsWith("message:")) {
                    String msg = action.substring("message:".length()).trim();
                    player.sendMessage(ChatColor.translateAlternateColorCodes('&', msg));
                } else if (action.startsWith("broadcast:")) {
                    String msg = action.substring("broadcast:".length()).trim();
                    org.bukkit.Bukkit.broadcastMessage(ChatColor.translateAlternateColorCodes('&', msg));
                }
            }
        }
    }

    /**
     * Lógica centralizada para procesar el comportamiento de los botones de anuncios.
     * @return true si era un botón válido y fue procesado (para cancelar el evento original).
     */
    private boolean procesarClicBoton(Player player, ItemFrame frame) {
        // Validar directamente el PersistentDataContainer
        if (!frame.getPersistentDataContainer().has(adManager.getAdButtonKey(), PersistentDataType.STRING)) {
            return false;
        }

        String data = frame.getPersistentDataContainer().get(adManager.getAdButtonKey(), PersistentDataType.STRING);
        if (data == null) return false;

        String[] split = data.split(":");
        if (split.length != 2) return false;

        // Estructura basada en tu formato del PDC: ID:ACCION
        String displayId = split[0].toLowerCase();
        String action = split[1].toLowerCase();

        AdDisplay display = adManager.getDisplay(displayId);
        if (display == null) return false;

        // =====================================================
        // COOLDOWN ROBUSTO + ANTI DE-BOUNCE (FILTRO DE SPAM)
        // =====================================================
        String key = player.getUniqueId() + ":" + displayId;
        long now = System.currentTimeMillis();
        long last = cooldowns.getOrDefault(key, 0L);
        long cooldown = display.getCooldownMillis();
        long elapsed = now - last;

        // ⏱️ FILTRO SILENCIOSO: Si el clic (izq o der) ocurre en menos de 250ms,
        // lo cancelamos sin enviar mensaje. Esto devora los clics fantasma de Minecraft.
        if (elapsed < 250) {
            return true;
        }

        // Alerta de Cooldown normal configurado por la pantalla (ej. 2 segundos)
        if (elapsed < cooldown) {
            long remaining = cooldown - elapsed;
            long seconds = (remaining + 999) / 1000;
            player.sendMessage(
                    ChatColor.RED + "Espera " + Math.max(1, seconds) + "s para cambiar de anuncio."
            );
            return true;
        }

        // Bloqueo inmediato registrando el milisegundo actual
        cooldowns.put(key, now);

        // =====================================================
        // EJECUCIÓN DE ACCIONES
        // =====================================================
        switch (action) {
            case "ad_next" -> {
                display.setTicks(0); // Reinicia el temporizador de auto-rotación
                display.nextPage();
                adManager.renderDisplay(display);
            }
            case "ad_prev" -> {
                display.setTicks(0);
                display.prevPage();
                adManager.renderDisplay(display);
            }
        }
        return true;
    }
}