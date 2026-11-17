package org.qs.qsutils.ads.listener;

import org.bukkit.Bukkit;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.AsyncPlayerChatEvent;
import org.bukkit.entity.Player;
import org.qs.qsutils.Qsutils;
import org.qs.qsutils.ads.AdDisplay;
import org.qs.qsutils.ads.AdManager;
import org.qs.qsutils.ads.PosterImageManager;
import org.qs.qsutils.ads.gui.PosterImageEditGui;

import java.util.ArrayList;
import java.util.List;

public class ChatInputListener implements Listener {

    private final Qsutils plugin;

    public ChatInputListener(Qsutils plugin) {
        this.plugin = plugin;
    }

    @EventHandler
    public void onChat(AsyncPlayerChatEvent e) {

        Player player = e.getPlayer();

        String input = plugin.getAdManager().getChatInput(player);

        if (input == null) return;

        e.setCancelled(true);

        plugin.getAdManager().clearChatInput(player);

        // =========================
        // ADD IMAGE
        // =========================
        if (input.startsWith("ADD_IMAGE:")) {

            String id = input.replace("ADD_IMAGE:", "");

            AdDisplay display = plugin.getAdManager().getDisplay(id);

            if (display == null) {
                player.sendMessage("§cDisplay no encontrado.");
                return;
            }

            String image = e.getMessage();

            display.getImages().add(image);

            plugin.getAdManager().saveDisplays();
            plugin.getAdManager().renderDisplay(display);

            player.sendMessage("§aImagen añadida: §f" + image);
            return;
        }

        if (input.startsWith("SET_COOLDOWN:")) {

            String id = input.replace("SET_COOLDOWN:", "");

            AdDisplay display = plugin.getAdManager().getDisplay(id);
            if (display == null) {
                player.sendMessage("§cDisplay no encontrado.");
                return;
            }

            String raw = e.getMessage().toLowerCase().trim();

            if (raw.isEmpty()) {
                player.sendMessage("§cEl cooldown no puede estar vacío.");
                return;
            }

            // VALIDACIÓN básica (sin convertir a long)
            if (!raw.matches("\\d+(s|m|h)?")) {
                player.sendMessage("§cFormato inválido. Usa: 5s, 10s, 1m, 2h");
                return;
            }

            display.setCooldownRaw(raw);

            plugin.getAdManager().saveDisplays();

            player.sendMessage("§aCooldown actualizado: §f" + raw);

            plugin.getAdManager().renderDisplay(display);

            return;
        }

        if (input.startsWith("SET_CATEGORY:")) {

            String id = input.replace("SET_CATEGORY:", "");

            AdDisplay display = plugin.getAdManager().getDisplay(id);

            if (display == null) {
                player.sendMessage("§cDisplay no encontrado.");
                return;
            }

            String category = e.getMessage().toLowerCase().trim();

            if (category.isEmpty()) {
                player.sendMessage("§cLa categoría no puede estar vacía.");
                return;
            }

            display.setCategory(category);

            plugin.getAdManager().saveDisplays();

            player.sendMessage("§aCategoría actualizada: §f" + category);

            plugin.getAdManager().renderDisplay(display);

            return;
        }

        if (input.startsWith("ADD_CATEGORY")) {

            String category = e.getMessage().toLowerCase().trim();

            if (category.isEmpty()) {
                player.sendMessage("§cLa categoría no puede estar vacía.");
                return;
            }

            plugin.getAdManager().addCategory(category);

            player.sendMessage("§aCategoría creada: §f" + category);

            return;
        }

        if (input.startsWith("SET_PRICE:")) {

            String id = input.replace("SET_PRICE:", "");

            AdDisplay display = plugin.getAdManager().getDisplay(id);
            if (display == null) return;

            try {
                double price = Double.parseDouble(e.getMessage());

                display.setPricePerMinute(price);

                plugin.getAdManager().saveDisplays();

                player.sendMessage("§aPrecio actualizado: §f" + price);
                plugin.getAdManager().renderDisplay(display);

            } catch (Exception ex) {
                player.sendMessage("§cNúmero inválido.");
            }

            return;
        }


        if (input.startsWith("SET_INTERVAL:")) {
            String id = input.replace("SET_INTERVAL:", "");

            AdDisplay display = plugin.getAdManager().getDisplay(id);
            if (display == null) {
                player.sendMessage("§cDisplay no encontrado.");
                return;
            }

            String rawInterval = e.getMessage().trim().toLowerCase();

            // 1. Validación básica para evitar formatos rotos en el archivo ads.yml
            if (!rawInterval.matches("\\d+(s|m|h)?")) {
                player.sendMessage("§cFormato inválido. Usa: 10s, 5m, 1h");
                return;
            }

            // 2. Actualizar el intervalo en el display (esto llamará internamente al parseo si aplicaste el paso anterior)
            display.setInterval(rawInterval);

            // 🔥 CORRECCIÓN CRÍTICA: Reiniciar el contador de tiempo a 0 para que empiece a contar el nuevo intervalo desde ya
            display.setTicks(0);

            // 3. Guardar de forma asíncrona amortiguada sin congelar
            plugin.getAdManager().saveDisplays();

            player.sendMessage("§aIntervalo actualizado: §f" + rawInterval);

            // 4. Forzar el renderizado inmediato de la imagen actual con su nueva configuración
            plugin.getAdManager().renderDisplay(display);
            return;
        }

        // =========================
        // EDITOR DE IMÁGENES DE PÓSTER
        // =========================
        if (input.equals("IMG_ADD")) {

            String msg = e.getMessage().trim();

            if (msg.isEmpty()) return;

            PosterImageManager manager = plugin.getPosterImageManager();

            String lower = msg.toLowerCase();

            if (lower.startsWith("http://") || lower.startsWith("https://")) {

                player.sendMessage("§eDescargando imagen desde la red...");

                manager.downloadUrl(msg).thenAccept(fileName ->
                        Bukkit.getScheduler().runTask(plugin, () -> {

                            if (fileName == null) {
                                player.sendMessage("§cNo se pudo descargar la imagen.");
                                return;
                            }

                            manager.save();

                            player.sendMessage("§aImagen descargada: §f" + fileName);

                            PosterImageEditGui.open(plugin, player, fileName);
                        })
                );

            } else {

                String matched = manager.findExistingFile(msg);

                if (matched == null) {
                    player.sendMessage("§cEl archivo §f" + msg + " §cno existe en la carpeta images/.");
                    return;
                }

                PosterImageEditGui.open(plugin, player, matched);
            }

            return;
        }

        if (input.startsWith("IMG_NAME:")) {

            String file = input.substring("IMG_NAME:".length());
            String value = e.getMessage().trim();

            if (value.isEmpty()) {
                plugin.getPosterImageManager().setName(file, null);
                plugin.getPosterImageManager().save();
                player.sendMessage("§eNombre eliminado.");
            } else {
                plugin.getPosterImageManager().setName(file, value);
                plugin.getPosterImageManager().save();
                player.sendMessage("§aNombre actualizado: §f" + value);
            }

            reopenEditor(player, file);
            return;
        }

        if (input.startsWith("IMG_DESC:")) {

            String file = input.substring("IMG_DESC:".length());
            String raw = e.getMessage();

            List<String> lines = new ArrayList<>();

            for (String part : raw.split("\\|")) {
                String trimmed = part.trim();
                if (!trimmed.isEmpty()) lines.add(trimmed);
            }

            PosterImageManager manager = plugin.getPosterImageManager();

            if (!lines.isEmpty()) {
                manager.setDescription(file, lines);
                manager.save();
                player.sendMessage("§aDescripción actualizada.");
            } else {
                manager.setDescription(file, null);
                manager.save();
                player.sendMessage("§eDescripción eliminada.");
            }

            reopenEditor(player, file);
            return;
        }

        if (input.startsWith("IMG_SIZE:")) {

            String file = input.substring("IMG_SIZE:".length());
            String raw = e.getMessage().trim();

            int[] size = AdManager.parseSize(raw);

            if (size == null) {
                player.sendMessage("§cTamaño inválido. Formato: §e3x2 §c(ancho x alto).");
                reopenEditor(player, file);
                return;
            }

            plugin.getPosterImageManager().setSize(file, size[0], size[1]);
            plugin.getPosterImageManager().save();

            player.sendMessage("§aTamaño actualizado: §f" + size[0] + "x" + size[1]);

            reopenEditor(player, file);
            return;
        }

    }

    private void reopenEditor(Player player, String file) {

        Bukkit.getScheduler().runTask(plugin, () ->
                PosterImageEditGui.open(plugin, player, file)
        );
    }
}