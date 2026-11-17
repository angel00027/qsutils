package org.qs.qsutils.ads.gui;

import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.AsyncPlayerChatEvent;
import org.qs.qsutils.Qsutils;
import org.qs.qsutils.ads.AdDisplay;
import org.qs.qsutils.ads.AdManager;

public class ButtonEditChatListener implements Listener {

    private final Qsutils plugin;

    public ButtonEditChatListener(Qsutils plugin) {
        this.plugin = plugin;
    }

    @EventHandler
    public void onChat(AsyncPlayerChatEvent event) {
        Player player = event.getPlayer();

        // Si el jugador no está en modo edición por chat, ignoramos
        if (!ButtonEditListener.CHAT_MODE.containsKey(player)) return;

        // Cancelamos el mensaje inmediatamente en el hilo asíncrono para que nadie lo lea
        event.setCancelled(true);

        String raw = ButtonEditListener.CHAT_MODE.remove(player);
        String[] split = raw.split(":");

        String type = split[0].toLowerCase(); // Agregamos toLowerCase directo para evitar fallos
        String displayId = split[1];
        String buttonName = split[2].toLowerCase();

        String msg = event.getMessage().trim(); // Limpiamos espacios innecesarios que ponga el admin

        // Saltamos al hilo principal de Minecraft para modificar los datos de Bukkit de forma segura
        Bukkit.getScheduler().runTask(plugin, () -> {

            AdDisplay display = plugin.getAdManager().getDisplay(displayId);
            if (display == null) {
                player.sendMessage("§c[!] Display no encontrado.");
                return;
            }

            AdManager.ButtonConfig btn = display.getButtons().get(buttonName);
            if (btn == null) {
                player.sendMessage("§c[!] Botón no encontrado.");
                return;
            }

            // Variable de control por si ocurre un error de formato en el input del chat
            boolean exito = false;

            switch (type) {
                case "material" -> {
                    try {
                        btn.material = Material.valueOf(msg.toUpperCase());
                        player.sendMessage("§a[✓] Material del botón actualizado correctamente.");
                        exito = true;
                    } catch (Exception e) {
                        player.sendMessage("§c[!] Material inválido. Asegúrate de usar nombres válidos (Ej: ARROW, STONE).");
                    }
                }

                case "category" -> {
                    display.setCategory(msg.toLowerCase());
                    player.sendMessage("§a[✓] Categoría del display actualizada a: §f" + msg.toLowerCase());
                    exito = true;
                }

                case "model" -> {
                    try {
                        btn.model = Integer.parseInt(msg);
                        player.sendMessage("§a[✓] CustomModelData actualizado correctamente.");
                        exito = true;
                    } catch (Exception e) {
                        player.sendMessage("§c[!] El modelo debe ser un número entero válido.");
                    }
                }
            }

            // Si la operación fue exitosa, guardamos y refrescamos los cambios físicos en el mundo
            if (exito) {
                // 🔥 SOLUCIÓN AL CUELLO DE BOTELLA: Usamos queueSave() que procesa el archivo de forma asíncrona
                plugin.getAdManager().queueSave();

                // Si cambiaron el material o modelo, hay que recrear físicamente el botón en el mapa
                plugin.getAdManager().refreshButtons(display);

                // Volvemos a renderizar las imágenes de la pantalla por si acaso
                plugin.getAdManager().renderDisplay(display);
            }

            // Cerramos cualquier inventario residual y reabrimos el menú de edición del botón
            player.closeInventory();
            ButtonEditGui.open(plugin, player, display, buttonName);
        });
    }
}