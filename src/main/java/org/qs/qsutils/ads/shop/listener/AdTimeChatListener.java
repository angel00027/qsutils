package org.qs.qsutils.ads.shop.listener;

import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.AsyncPlayerChatEvent;
import org.qs.qsutils.Qsutils;
import org.qs.qsutils.ads.AdDisplay;
import org.qs.qsutils.ads.shop.data.AdImageChatSession;
import org.qs.qsutils.ads.shop.data.AdTimeSession;

import java.util.UUID;

public class AdTimeChatListener implements Listener {

    private final Qsutils plugin;

    public AdTimeChatListener(Qsutils plugin) {
        this.plugin = plugin;
    }

    @EventHandler
    public void onChat(AsyncPlayerChatEvent e) {
        Player player = e.getPlayer();
        UUID uuid = player.getUniqueId();

        // Verificación rápida y ligera: ¿el jugador está esperando ingresar tiempo?
        String displayId = AdTimeSession.waiting.get(uuid);
        if (displayId == null) return;

        // Cancelamos el evento inmediatamente en el hilo asíncrono
        e.setCancelled(true);

        String message = e.getMessage().trim();

        // Opción de salida para que el usuario no quede atrapado si cambia de opinión
        if (message.equalsIgnoreCase("cancelar")) {
            AdTimeSession.waiting.remove(uuid);
            player.sendMessage("§c[!] Compra cancelada.");
            return;
        }

        try {
            int minutes = Integer.parseInt(message);

            if (minutes <= 0) {
                player.sendMessage("§c[!] El tiempo debe ser mayor a 0 minutos. Escribe un número válido o 'cancelar'.");
                return;
            }

            // Saltamos de forma segura al hilo principal para interactuar con AdManager y Bukkit API
            Bukkit.getScheduler().runTask(plugin, () -> {
                AdDisplay display = plugin.getAdManager().getDisplay(displayId);
                if (display == null) {
                    player.sendMessage("§c[!] El display ya no se encuentra disponible.");
                    AdTimeSession.waiting.remove(uuid); // Limpiamos para evitar bucles
                    return;
                }

                double price = display.getPricePerMinute() * minutes;

                // Movemos de sesión de forma segura
                AdTimeSession.waiting.remove(uuid);
                AdImageChatSession.waiting.put(
                        uuid,
                        new AdImageChatSession.Session(displayId, minutes, price, true)
                );

                player.sendMessage("§a[✓] Tiempo seleccionado: §f" + minutes + " minutos §7(Costo total: §e$" + price + "§7)");
                player.sendMessage("§eAhora escribe la URL de la imagen en el chat (o escribe 'cancelar'):");
            });

        } catch (NumberFormatException ex) {
            player.sendMessage("§c[!] Entrada inválida. Debes escribir un número entero (Ej: 10) o la palabra 'cancelar'.");
        }
    }
}