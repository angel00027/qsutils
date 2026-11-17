package org.qs.qsutils.ads;

import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.bukkit.configuration.ConfigurationSection;
import org.qs.qsutils.Qsutils;
import org.qs.qsutils.ads.gui.AdEditorGui;
import org.qs.qsutils.ads.gui.ButtonEditGui;
import org.qs.qsutils.ads.gui.ImagesEditorGui;
import org.qs.qsutils.ads.shop.AdMarketGui;

import java.io.File;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;

public class AdCommand implements CommandExecutor {

    private final Qsutils plugin;

    public AdCommand(Qsutils plugin) {
        this.plugin = plugin;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {

        if (!(sender instanceof Player player)) {
            sender.sendMessage("Only players.");
            return true;
        }

        if (args.length == 0) {
            player.sendMessage("§6===== ADS =====");
            if (player.hasPermission("qsutils.ads.user")) {
                player.sendMessage("§e/ads shop <category>");
            }
            if (player.hasPermission("qsutils.ads.admin")) {
                player.sendMessage("§e/ads wand");
                player.sendMessage("§e/ads create <id>");
                player.sendMessage("§e/ads addimage <id> <file/url>");
                player.sendMessage("§e/ads render <id>");
                player.sendMessage("§e/ads clear <id>");
                player.sendMessage("§e/ads remove <id>");
                player.sendMessage("§e/ads tp <id>");
                player.sendMessage("§e/ads reload");
                player.sendMessage("§e/ads list");
                player.sendMessage("§e/ads setcategory <id> <category>");
                player.sendMessage("§e/ads addbutton <id> <name>");
                player.sendMessage("§e/ads editbutton <id> <name>");
                player.sendMessage("§e/ads removebutton <id> <name>");
                player.sendMessage("§e/ads buttons <id>");
                player.sendMessage("§e/ads editor");
                player.sendMessage("§e/ads images");
                player.sendMessage("§e/ads move <id>");
                player.sendMessage("§e/ads item <imagen.png> <ancho>x<alto> [jugador]");
            }
            return true;
        }

        // =====================================================
        // WAND
        // =====================================================
        if (args[0].equalsIgnoreCase("wand")) {
            if (noPerm(player, "qsutils.ads.admin")) return true;

            player.getInventory().addItem(AdWand.create(plugin));
            player.sendMessage("§aHas recibido la Ad Wand.");
            return true;
        }

        // =====================================================
        // EDITOR
        // =====================================================
        if (args[0].equalsIgnoreCase("editor")) {
            if (noPerm(player, "qsutils.ads.admin")) return true;

            AdEditorGui.open(plugin, player);
            return true;
        }

        // =====================================================
        // IMAGES (EDITOR DE IMÁGENES DE PÓSTER)
        // =====================================================
        if (args[0].equalsIgnoreCase("images")) {
            if (noPerm(player, "qsutils.ads.admin")) return true;

            ImagesEditorGui.open(plugin, player);
            return true;
        }

        // =====================================================
        // MOVE
        // =====================================================
        if (args[0].equalsIgnoreCase("move")) {
            if (noPerm(player, "qsutils.ads.admin")) return true;

            if (args.length < 2) {
                player.sendMessage("§c/ads move <id>");
                return true;
            }

            String id = args[1].toLowerCase();
            AdDisplay display = plugin.getAdManager().getDisplay(id);

            if (display == null) {
                player.sendMessage("§cDisplay no encontrado.");
                return true;
            }

            AdSelection selection = plugin.getSelectionManager().getSelection(player.getUniqueId());
            if (selection == null || !selection.isComplete()) {
                player.sendMessage("§cDebes seleccionar 2 posiciones.");
                return true;
            }

            plugin.getAdManager().clearFrames(display);
            plugin.getAdManager().clearButtons(display);

            display.setPos1(selection.getPos1());
            display.setPos2(selection.getPos2());
            display.setFacing(player.getFacing().getOppositeFace());

            plugin.getAdManager().queueSave(); // 🔥 OPTIMIZACIÓN: Guardado sin tirones de TPS
            plugin.getAdManager().renderDisplay(display);

            player.sendMessage("§aDisplay movido correctamente.");
            return true;
        }

        // =====================================================
        // CREATE
        // =====================================================
        if (args[0].equalsIgnoreCase("create")) {
            if (noPerm(player, "qsutils.ads.admin")) return true;

            if (args.length < 2) {
                player.sendMessage("§c/ads create <id>");
                return true;
            }

            String id = args[1].toLowerCase();
            if (plugin.getAdManager().getDisplay(id) != null) {
                player.sendMessage("§cEse display ya existe.");
                return true;
            }

            AdSelection selection = plugin.getSelectionManager().getSelection(player.getUniqueId());
            if (selection == null || !selection.isComplete()) {
                player.sendMessage("§cDebes seleccionar 2 posiciones.");
                return true;
            }

            AdDisplay display = new AdDisplay(
                    id,
                    selection.getPos1(),
                    selection.getPos2(),
                    player.getFacing().getOppositeFace()
            );

            plugin.getAdManager().register(display);
            player.sendMessage("§aDisplay creado: §f" + id);
            return true;
        }

        // =====================================================
        // SHOP
        // =====================================================
        if (args[0].equalsIgnoreCase("shop")) {
            if (noPerm(player, "qsutils.ads.user")) return true;

            if (args.length < 2) {
                player.sendMessage("§c/ads shop <category>");
                return true;
            }

            String category = args[1].toLowerCase();
            String perm = plugin.getAdManager().getCategoryPermission(category);

            if (perm != null && !player.hasPermission(perm)) {
                player.sendMessage("§cNo tienes acceso a esta categoría.");
                return true;
            }

            AdMarketGui.open(plugin, player, category, 1);
            return true;
        }

        // =====================================================
        // ADD IMAGE (ULTRA OPTIMIZADO ASÍNCRONO)
        // =====================================================
        if (args[0].equalsIgnoreCase("addimage")) {
            if (noPerm(player, "qsutils.ads.admin")) return true;

            if (args.length < 3) {
                player.sendMessage("§c/ads addimage <id> <imagen.png/jpg | url>");
                return true;
            }

            String id = args[1].toLowerCase();
            String input = args[2];

            AdDisplay display = plugin.getAdManager().getDisplay(id);
            if (display == null) {
                player.sendMessage("§cDisplay no encontrado.");
                return true;
            }

            File imagesFolder = new File(plugin.getDataFolder(), "images");
            if (!imagesFolder.exists()) {
                imagesFolder.mkdirs();
            }

            // 1. DESCARGA E INTERACCIÓN ASÍNCRONA (Previene crashes por red lenta)
            if (input.startsWith("http://") || input.startsWith("https://")) {
                player.sendMessage("§eDescargando imagen desde la red de forma segura...");

                CompletableFuture.supplyAsync(() -> {
                    try {
                        String generatedName = "ad_" + java.util.UUID.randomUUID() + ".png";
                        java.net.URL url = new java.net.URL(input);
                        try (java.io.InputStream in = url.openStream()) {
                            java.nio.file.Files.copy(
                                    in,
                                    new File(imagesFolder, generatedName).toPath(),
                                    java.nio.file.StandardCopyOption.REPLACE_EXISTING
                            );
                        }
                        return generatedName;
                    } catch (Exception e) {
                        return null;
                    }
                }).thenAccept(finalName -> {
                    // Volver de manera segura al hilo principal de Minecraft
                    org.bukkit.Bukkit.getScheduler().runTask(plugin, () -> {
                        if (finalName == null) {
                            player.sendMessage("§cError al descargar la imagen de la URL.");
                            return;
                        }

                        if (display.getImages().stream().anyMatch(img -> img.equalsIgnoreCase(finalName))) {
                            player.sendMessage("§cEsa imagen ya está añadida a este display.");
                            return;
                        }

                        display.getImages().add(finalName);
                        plugin.getAdManager().queueSave();
                        player.sendMessage("§aImagen descargada y añadida al display: §f" + finalName);
                    });
                });
                return true;
            }

            // 2. COMPROBACIÓN DE ARCHIVO LOCAL (Hilo Principal Seguro)
            String lowerInput = input.toLowerCase();
            if (!lowerInput.endsWith(".png") && !lowerInput.endsWith(".jpg") && !lowerInput.endsWith(".jpeg")) {
                player.sendMessage("§cEl archivo debe ser una imagen válida (.png, .jpg, .jpeg).");
                return true;
            }

            if (input.contains("..") || input.contains("/") || input.contains("\\")) {
                player.sendMessage("§cEl nombre del archivo contiene caracteres no permitidos.");
                return true;
            }

            File file = new File(imagesFolder, input);
            if (!file.exists()) {
                player.sendMessage("§cLa imagen '" + input + "' no existe en la carpeta /images.");
                return true;
            }

            String finalLocalName = file.getName();
            if (display.getImages().stream().anyMatch(img -> img.equalsIgnoreCase(finalLocalName))) {
                player.sendMessage("§cEsa imagen ya está añadida a este display.");
                return true;
            }

            display.getImages().add(finalLocalName);
            plugin.getAdManager().queueSave(); // 🔥 Guardado asíncrono
            player.sendMessage("§aImagen añadida al display: §f" + finalLocalName);
            return true;
        }

        // =====================================================
        // ITEM / PÓSTER (DAR IMÁGENES A JUGADORES CON TAMAÑO)
        // =====================================================
        if (args[0].equalsIgnoreCase("item")) {
            if (noPerm(player, "qsutils.ads.item")) return true;

            // /ads item <preset> [jugador] [nombre]
            // /ads item <imagen.png> <Ancho>x<Alto> [jugador] [nombre]
            // /ads item <url> <Ancho>x<Alto> [jugador] [nombre]
            if (args.length < 2) {
                sendItemUsage(player);
                return true;
            }

            String first = args[1];
            Player target = player;
            String image;
            String name = null;
            int width = 1;
            int height = 1;

            // =====================================================
            // 0. ¿Es una URL? -> DESCARGAR y entregar el póster.
            // =====================================================
            String lowerFirst = first.toLowerCase();

            if (lowerFirst.startsWith("http://")
                    || lowerFirst.startsWith("https://")) {

                String sizeArg = args.length >= 3
                        ? args[2]
                        : plugin.getConfig().getString(
                        "ad-items.default-size",
                        "2x2");

                int[] size = AdManager.parseSize(sizeArg);

                if (size == null) {
                    player.sendMessage("§cTamaño inválido. Formato: §e3x2 §c(ancho x alto).");
                    sendItemUsage(player);
                    return true;
                }

                if (args.length >= 4) {
                    Player t = Bukkit.getPlayerExact(args[3]);
                    if (t != null) {
                        target = t;
                        if (args.length >= 5) name = joinArgs(args, 4);
                    } else if (args.length == 4) {
                        name = joinArgs(args, 3);
                    }
                }

                downloadAndGivePoster(player, target, first, size[0], size[1], name);
                return true;
            }

            ConfigurationSection preset =
                    plugin.getConfig().getConfigurationSection(
                            "ad-items.presets." + first.toLowerCase()
                    );

            if (preset != null) {

                // USO CON PRESET: /ads item <preset> [jugador] [nombre]
                image = preset.getString("image", "");
                width = preset.getInt("width", 1);
                height = preset.getInt("height", 1);
                name = preset.getString("name");

                if (args.length >= 3) {
                    Player t = Bukkit.getPlayerExact(args[2]);
                    if (t != null) {
                        target = t;
                        if (args.length >= 4) name = joinArgs(args, 3);
                    } else if (args.length == 3) {
                        name = joinArgs(args, 2);
                    }
                }

            } else {

                // USO CON ARCHIVO: /ads item <imagen.png> <Ancho>x<Alto> [jugador] [nombre]
                String lower = first.toLowerCase();

                if (!lower.endsWith(".png")
                        && !lower.endsWith(".jpg")
                        && !lower.endsWith(".jpeg")) {
                    player.sendMessage("§cEl archivo debe ser una imagen válida (.png, .jpg, .jpeg).");
                    sendItemUsage(player);
                    return true;
                }

                if (first.contains("..")
                        || first.contains("/")
                        || first.contains("\\")) {
                    player.sendMessage("§cNombre de archivo no permitido.");
                    return true;
                }

                image = first;

                PosterImageManager.ImageMeta imgMeta =
                        plugin.getPosterImageManager().getMeta(image);

                String sizeArg;

                if (args.length >= 3) {
                    sizeArg = args[2];
                } else if (imgMeta != null && imgMeta.width != null && imgMeta.height != null) {
                    // El tamaño guardado en el editor de imágenes manda
                    sizeArg = imgMeta.width + "x" + imgMeta.height;
                } else {
                    sizeArg = plugin.getConfig().getString(
                            "ad-items.default-size",
                            "2x2");
                }

                int[] size = AdManager.parseSize(sizeArg);

                if (size == null) {
                    player.sendMessage("§cTamaño inválido. Formato: §e3x2 §c(ancho x alto).");
                    sendItemUsage(player);
                    return true;
                }

                width = size[0];
                height = size[1];

                if (args.length >= 4) {
                    Player t = Bukkit.getPlayerExact(args[3]);
                    if (t != null) {
                        target = t;
                        if (args.length >= 5) name = joinArgs(args, 4);
                    } else if (args.length == 4) {
                        name = joinArgs(args, 3);
                    }
                } else if (name == null && imgMeta != null && imgMeta.name != null) {
                    // Sin nombre en el comando -> usa el guardado en el editor
                    name = imgMeta.name;
                }
            }

            if (image.isEmpty()) {
                player.sendMessage("§cEl preset no tiene ninguna imagen configurada.");
                return true;
            }

            plugin.getAdManager().givePosterItem(target, image, width, height, name);
            return true;
        }

        // =====================================================
        // RENDER
        // =====================================================
        if (args[0].equalsIgnoreCase("render")) {
            if (noPerm(player, "qsutils.ads.admin")) return true;

            if (args.length < 2) {
                player.sendMessage("§c/ads render <id>");
                return true;
            }

            String id = args[1].toLowerCase();
            AdDisplay display = plugin.getAdManager().getDisplay(id);

            if (display == null) {
                player.sendMessage("§cDisplay no encontrado.");
                return true;
            }

            if (display.getCurrentImage() == null) {
                player.sendMessage("§cEl display no tiene imágenes.");
                return true;
            }

            plugin.getAdManager().clearFrames(display);
            plugin.getAdManager().clearButtons(display);
            plugin.getAdManager().renderDisplay(display);

            player.sendMessage("§aDisplay renderizado.");
            return true;
        }

        // =====================================================
        // CLEAR
        // =====================================================
        if (args[0].equalsIgnoreCase("clear")) {
            if (noPerm(player, "qsutils.ads.admin")) return true;

            if (args.length < 2) {
                player.sendMessage("§c/ads clear <id>");
                return true;
            }

            String id = args[1].toLowerCase();
            AdDisplay display = plugin.getAdManager().getDisplay(id);

            if (display == null) {
                player.sendMessage("§cDisplay no encontrado.");
                return true;
            }

            plugin.getAdManager().clearFrames(display);
            plugin.getAdManager().clearButtons(display);

            player.sendMessage("§aFrames eliminados.");
            return true;
        }

        // =====================================================
        // REMOVE
        // =====================================================
        if (args[0].equalsIgnoreCase("remove")) {
            if (noPerm(player, "qsutils.ads.admin")) return true;

            if (args.length < 2) {
                player.sendMessage("§c/ads remove <id>");
                return true;
            }

            String id = args[1].toLowerCase();
            if (plugin.getAdManager().getDisplay(id) == null) {
                player.sendMessage("§cDisplay no encontrado.");
                return true;
            }

            plugin.getAdManager().removeDisplay(id);
            player.sendMessage("§aDisplay eliminado.");
            return true;
        }

        // =====================================================
        // TP
        // =====================================================
        if (args[0].equalsIgnoreCase("tp")) {
            if (noPerm(player, "qsutils.ads.admin")) return true;

            if (args.length < 2) {
                player.sendMessage("§c/ads tp <id>");
                return true;
            }

            String id = args[1].toLowerCase();
            AdDisplay display = plugin.getAdManager().getDisplay(id);

            if (display == null) {
                player.sendMessage("§cDisplay no encontrado.");
                return true;
            }

            player.teleport(display.getPos1());
            player.sendMessage("§aTeletransportado al display.");
            return true;
        }

        // =====================================================
        // SET CATEGORY
        // =====================================================
        if (args[0].equalsIgnoreCase("setcategory")) {
            if (noPerm(player, "qsutils.ads.admin")) return true;

            if (args.length < 3) {
                player.sendMessage("§c/ads setcategory <id> <category>");
                return true;
            }

            String id = args[1].toLowerCase();
            String category = args[2].toLowerCase();

            AdDisplay display = plugin.getAdManager().getDisplay(id);
            if (display == null) {
                player.sendMessage("§cDisplay no encontrado.");
                return true;
            }

            display.setCategory(category);
            plugin.getAdManager().queueSave(); // 🔥 Guardado asíncrono

            player.sendMessage("§aCategoría asignada: §f" + category);
            return true;
        }

        // =====================================================
        // RELOAD
        // =====================================================
        if (args[0].equalsIgnoreCase("reload")) {
            if (noPerm(player, "qsutils.ads.admin")) return true;

            plugin.getAdManager().reload();
            player.sendMessage("§aAds recargados.");
            return true;
        }

        // =====================================================
        // ADD BUTTON
        // =====================================================
        if (args[0].equalsIgnoreCase("addbutton")) {
            if (noPerm(player, "qsutils.ads.admin")) return true;

            if (args.length < 3) {
                player.sendMessage("§c/ads addbutton <id> <name>");
                return true;
            }

            String id = args[1].toLowerCase();
            String name = args[2].toLowerCase();

            AdDisplay display = plugin.getAdManager().getDisplay(id);
            if (display == null) {
                player.sendMessage("§cDisplay no encontrado.");
                return true;
            }

            if (display.getButtons().containsKey(name)) {
                player.sendMessage("§cEse botón ya existe.");
                return true;
            }

            AdManager.ButtonConfig btn = new AdManager.ButtonConfig();
            btn.material = Material.ARROW;
            btn.model = 0;

            switch (name) {
                case "ad_next" -> {
                    btn.ox = -0.5;
                    btn.oy = 0.4;
                    btn.oz = 0.5;
                }
                case "ad_prev" -> {
                    btn.ox = 0.7;
                    btn.oy = 0.4;
                    btn.oz = 0.5;
                }
                default -> {
                    btn.ox = 0;
                    btn.oy = 0;
                    btn.oz = 0;
                }
            }

            display.getButtons().put(name, btn);
            plugin.getAdManager().queueSave(); // 🔥 Guardado asíncrono
            plugin.getAdManager().refreshButtons(display);

            player.sendMessage("§aBotón creado: §f" + name);
            return true;
        }

        // =====================================================
        // REMOVE BUTTON
        // =====================================================
        if (args[0].equalsIgnoreCase("removebutton")) {
            if (noPerm(player, "qsutils.ads.admin")) return true;

            if (args.length < 3) {
                player.sendMessage("§c/ads removebutton <id> <name>");
                return true;
            }

            String id = args[1].toLowerCase();
            String name = args[2].toLowerCase();

            AdDisplay display = plugin.getAdManager().getDisplay(id);
            if (display == null) {
                player.sendMessage("§cDisplay no encontrado.");
                return true;
            }

            if (!display.getButtons().containsKey(name)) {
                player.sendMessage("§cEse botón no existe.");
                return true;
            }

            display.getButtons().remove(name);
            plugin.getAdManager().queueSave(); // 🔥 Guardado asíncrono
            plugin.getAdManager().refreshButtons(display);
            plugin.getAdManager().renderDisplay(display); // si era zona, quitar su marcado de la imagen

            player.sendMessage("§aBotón eliminado: §f" + name);
            return true;
        }

        // =====================================================
        // BUTTONS
        // =====================================================
        if (args[0].equalsIgnoreCase("buttons")) {
            if (noPerm(player, "qsutils.ads.admin")) return true;

            if (args.length < 2) {
                player.sendMessage("§c/ads buttons <id>");
                return true;
            }

            String id = args[1].toLowerCase();
            AdDisplay display = plugin.getAdManager().getDisplay(id);

            if (display == null) {
                player.sendMessage("§cDisplay no encontrado.");
                return true;
            }

            player.sendMessage("§6===== BOTONES =====");
            if (display.getButtons().isEmpty()) {
                player.sendMessage("§cNo hay botones.");
                return true;
            }

            for (var entry : display.getButtons().entrySet()) {
                AdManager.ButtonConfig btn = entry.getValue();
                player.sendMessage("§e- §f" + entry.getKey() + " §7| " + btn.material + " | model: " + btn.model + " | offset: " + btn.ox + "," + btn.oy + "," + btn.oz);
            }
            return true;
        }

        // =====================================================
        // EDIT BUTTON
        // =====================================================
        if (args[0].equalsIgnoreCase("editbutton")) {
            if (noPerm(player, "qsutils.ads.admin")) return true;

            if (args.length < 3) {
                player.sendMessage("§c/ads editbutton <id> <button>");
                return true;
            }

            String id = args[1].toLowerCase();
            String name = args[2].toLowerCase();

            AdDisplay display = plugin.getAdManager().getDisplay(id);
            if (display == null) {
                player.sendMessage("§cDisplay no encontrado.");
                return true;
            }

            if (!display.getButtons().containsKey(name)) {
                player.sendMessage("§cEse botón no existe.");
                return true;
            }

            ButtonEditGui.open(plugin, player, display, name);
            return true;
        }

        // =====================================================
        // ZONE: botón clicable DENTRO de la imagen (sin item frame)
        // /ads zone <id> <nombre> <x1> <y1> <x2> <y2> [accion]
        // /ads zone <id> <nombre>        -> ver zona actual
        // =====================================================
        if (args[0].equalsIgnoreCase("zone")) {
            if (noPerm(player, "qsutils.ads.admin")) return true;

            if (args.length < 3) {
                player.sendMessage("§c/ads zone <id> <nombre> <x1> <y1> <x2> <y2> [accion]");
                player.sendMessage("§7Ej: /ads zone anuncio1 ad_next 0 0 1 2");
                return true;
            }

            String id = args[1].toLowerCase();
            String name = args[2].toLowerCase();

            AdDisplay display = plugin.getAdManager().getDisplay(id);
            if (display == null) {
                player.sendMessage("§cDisplay no encontrado.");
                return true;
            }

            AdManager.ButtonConfig btn = display.getButtons().get(name);

            // Modo consulta: sin coordenadas -> mostrar la zona actual
            if (args.length < 7) {
                if (btn == null) {
                    player.sendMessage("§cEl botón §f" + name + "§c no existe aún.");
                    return true;
                }
                if (btn.zoneW <= 0 || btn.zoneH <= 0) {
                    player.sendMessage("§e" + name + "§7 no tiene zona definida."
                            + (btn.action != null ? " §8Acción: §f" + btn.action : ""));
                    return true;
                }
                player.sendMessage("§6Zona §f" + name + "§6:");
                player.sendMessage("§7Rectángulo: §f(" + btn.zoneX + "," + btn.zoneY
                        + ") §7-> §f(" + (btn.zoneX + btn.zoneW - 1) + "," + (btn.zoneY + btn.zoneH - 1) + ")");
                player.sendMessage("§7Acción: §f" + (btn.action != null ? btn.action : "(el nombre: " + name + ")"));
                player.sendMessage("§8Para redefinirla, usa el mismo nombre con nuevas coordenadas.");
                return true;
            }

            int x1, y1, x2, y2;
            try {
                x1 = Integer.parseInt(args[3]);
                y1 = Integer.parseInt(args[4]);
                x2 = Integer.parseInt(args[5]);
                y2 = Integer.parseInt(args[6]);
            } catch (NumberFormatException e) {
                player.sendMessage("§cCoordenadas inválidas. Usa números enteros.");
                return true;
            }

            if (x2 < x1 || y2 < y1) {
                player.sendMessage("§cRecuerda: x2 >= x1 y y2 >= y1.");
                return true;
            }

            if (btn == null) {
                btn = new AdManager.ButtonConfig();
                btn.material = Material.ARROW;
                btn.model = 0;
                btn.ox = 0;
                btn.oy = 0;
                btn.oz = 0;
                btn.visible = true;
                display.getButtons().put(name, btn);
            }

            // -1 -1 -1 -1  ->  borrar la zona (eliminar el área clicable)
            if (x1 == -1 && y1 == -1 && x2 == -1 && y2 == -1) {
                btn.zoneX = 0;
                btn.zoneY = 0;
                btn.zoneW = 0;
                btn.zoneH = 0;
                plugin.getAdManager().queueSave();
                plugin.getAdManager().renderDisplay(display); // quitar el marcado de la imagen
                player.sendMessage("§aZona de §f" + name + "§a eliminada.");
                return true;
            }

            btn.zoneX = x1;
            btn.zoneY = y1;
            btn.zoneW = (x2 - x1) + 1;
            btn.zoneH = (y2 - y1) + 1;

            if (args.length >= 8) {
                btn.action = joinArgs(args, 7);
            }

            plugin.getAdManager().queueSave();
            plugin.getAdManager().clearButtons(display);
            plugin.getAdManager().refreshButtons(display);
            plugin.getAdManager().renderDisplay(display); // mostrar el marcado de la zona al momento

            player.sendMessage("§aZona creada: §f" + name
                    + " §a(" + x1 + "," + y1 + ")->(" + x2 + "," + y2 + ")");
            return true;
        }

        // =====================================================
        // ZONES: listar zonas/botones de un cartel
        // /ads zones <id>
        // =====================================================
        if (args[0].equalsIgnoreCase("zones")) {
            if (noPerm(player, "qsutils.ads.admin")) return true;

            if (args.length < 2) {
                player.sendMessage("§c/ads zones <id>");
                return true;
            }

            String id = args[1].toLowerCase();

            AdDisplay display = plugin.getAdManager().getDisplay(id);
            if (display == null) {
                player.sendMessage("§cDisplay no encontrado.");
                return true;
            }

            Map<String, AdManager.ButtonConfig> buttons = display.getButtons();

            player.sendMessage("§6===== BOTONES/ZONAS DE §f" + id + " §6=====");

            if (buttons.isEmpty()) {
                player.sendMessage("§cNo hay botones ni zonas.");
                return true;
            }

            for (Map.Entry<String, AdManager.ButtonConfig> entry : buttons.entrySet()) {

                String bName = entry.getKey();
                AdManager.ButtonConfig btn = entry.getValue();
                StringBuilder line = new StringBuilder("§e- §f" + bName);

                if (btn.zoneW > 0 && btn.zoneH > 0) {
                    line.append(" §7[ZONA §f(").append(btn.zoneX).append(",").append(btn.zoneY)
                            .append(")->(").append(btn.zoneX + btn.zoneW - 1).append(",")
                            .append(btn.zoneY + btn.zoneH - 1).append(")§7]");
                } else {
                    line.append(" §7[item frame]");
                }

                if (btn.action != null) {
                    line.append(" §7Acción: §f").append(btn.action);
                }

                player.sendMessage(line.toString());
            }

            player.sendMessage("§8/ads zone <id> <nombre> <x1> <y1> <x2> <y2> [accion] para crear/editar");
            return true;
        }

        // =====================================================
        // SETVISIBLE: mostrar/ocultar el marcado visible de una zona
        // /ads setvisible <id> <nombre> true|false
        // =====================================================
        if (args[0].equalsIgnoreCase("setvisible")) {
            if (noPerm(player, "qsutils.ads.admin")) return true;

            if (args.length < 4) {
                player.sendMessage("§c/ads setvisible <id> <boton> true|false");
                return true;
            }

            String id = args[1].toLowerCase();
            String name = args[2].toLowerCase();

            AdDisplay display = plugin.getAdManager().getDisplay(id);
            if (display == null) {
                player.sendMessage("§cDisplay no encontrado.");
                return true;
            }

            AdManager.ButtonConfig btn = display.getButtons().get(name);
            if (btn == null) {
                player.sendMessage("§cEse botón no existe.");
                return true;
            }

            boolean visible;
            if (args[3].equalsIgnoreCase("true")) {
                visible = true;
            } else if (args[3].equalsIgnoreCase("false")) {
                visible = false;
            } else {
                player.sendMessage("§cUsa true o false.");
                return true;
            }

            btn.visible = visible;
            plugin.getAdManager().queueSave();
            plugin.getAdManager().renderDisplay(display);

            player.sendMessage("§aMarcado visible del botón §f" + name + "§a: " + (visible ? "§2ON" : "§cOFF"));
            return true;
        }

        // =====================================================
        // SET ACTION: acción de un botón/zona de cartel
        // /ads setaction <id> <nombre> <accion>
        // =====================================================
        if (args[0].equalsIgnoreCase("setaction")) {
            if (noPerm(player, "qsutils.ads.admin")) return true;

            if (args.length < 4) {
                player.sendMessage("§c/ads setaction <id> <boton> <accion>");
                player.sendMessage("§7Acciones: ad_next | ad_prev | command:<cmd> | " +
                        "player_command:<cmd> | message:<msg> | broadcast:<msg>");
                return true;
            }

            String id = args[1].toLowerCase();
            String name = args[2].toLowerCase();

            AdDisplay display = plugin.getAdManager().getDisplay(id);
            if (display == null) {
                player.sendMessage("§cDisplay no encontrado.");
                return true;
            }

            AdManager.ButtonConfig btn = display.getButtons().get(name);

            if (btn == null) {
                player.sendMessage("§cEse botón no existe.");
                return true;
            }

            btn.action = joinArgs(args, 3);
            plugin.getAdManager().queueSave();

            player.sendMessage("§aAcción del botón §f" + name + "§a establecida.");
            return true;
        }

        // =====================================================
        // LIST
        // =====================================================
        if (args[0].equalsIgnoreCase("list")) {
            if (noPerm(player, "qsutils.ads.admin")) return true;

            player.sendMessage("§6===== DISPLAYS =====");
            if (plugin.getAdManager().getDisplays().isEmpty()) {
                player.sendMessage("§cNo hay displays.");
                return true;
            }

            for (AdDisplay display : plugin.getAdManager().getDisplays()) {
                int width = Math.abs(display.getPos1().getBlockX() - display.getPos2().getBlockX()) + 1;
                int height = Math.abs(display.getPos1().getBlockY() - display.getPos2().getBlockY()) + 1;

                player.sendMessage("§e- §f" + display.getId() + " §7[" + width + "x" + height + "] §8- §7" + (display.getCurrentImage() == null ? "sin imágenes" : display.getCurrentImage()));
            }
            return true;
        }

        player.sendMessage("§cSubcomando desconocido.");
        return true;
    }

    private boolean noPerm(Player player, String perm) {
        if (player.hasPermission(perm)) {
            return false;
        }
        player.sendMessage("§cNo tienes permisos.");
        return true;
    }

    private String joinArgs(String[] args, int start) {
        StringBuilder sb = new StringBuilder();
        for (int i = start; i < args.length; i++) {
            if (sb.length() > 0) sb.append(' ');
            sb.append(args[i]);
        }
        return sb.toString();
    }

    private void sendItemUsage(Player player) {
        player.sendMessage("§6===== PÓSTER / ITEM =====");
        player.sendMessage("§e/ads item <imagen.png> <ancho>x<alto> [jugador] [nombre]");
        player.sendMessage("§e/ads item <url> <ancho>x<alto> [jugador] [nombre]");
        player.sendMessage("§e/ads item <preset> [jugador] [nombre]");
        player.sendMessage("§7Tamaños ejemplo: §e1x1 §7, §e2x2 §7, §e3x3 §7, §e3x2 §7, §e4x3 §7(cada mapa = 128px)");
        player.sendMessage("§7Presets configurables en §econfig.yml §7-> §ead-items.presets (campo opcional §ename§7)");
        player.sendMessage("§7Editor de imágenes: §e/ads images §7(nombre, descripción, tamaño, modo)");
    }

    private void downloadAndGivePoster(Player sender, Player target, String url, int width, int height, String name) {

        sender.sendMessage("§eDescargando imagen desde la red...");

        CompletableFuture.supplyAsync(() -> {

            try {

                // Extraer la extensión real desde el path de la URL
                String ext = ".png";
                String fileName = url.substring(url.lastIndexOf('/') + 1);
                int query = fileName.indexOf('?');
                if (query >= 0) {
                    fileName = fileName.substring(0, query);
                }

                String lower = fileName.toLowerCase();
                if (lower.endsWith(".jpg") || lower.endsWith(".jpeg")) {
                    ext = ".jpg";
                }

                String generatedName = "ad_" + UUID.randomUUID() + ext;

                File folder = new File(plugin.getDataFolder(), "images");
                if (!folder.exists()) {
                    folder.mkdirs();
                }

                java.net.URL u = new java.net.URL(url);

                try (java.io.InputStream in = u.openStream()) {
                    java.nio.file.Files.copy(
                            in,
                            new File(folder, generatedName).toPath(),
                            java.nio.file.StandardCopyOption.REPLACE_EXISTING
                    );
                }

                return generatedName;

            } catch (Exception e) {
                return null;
            }
        }).thenAccept(finalName -> {

            // Volver al hilo principal de Minecraft (los Bukkit API exigen el main thread)
            Bukkit.getScheduler().runTask(plugin, () -> {

                if (finalName == null) {
                    sender.sendMessage("§cError al descargar la imagen de la URL.");
                    return;
                }

                sender.sendMessage("§aImagen descargada: §f" + finalName);

                plugin.getAdManager().givePosterItem(target, finalName, width, height, name);
            });
        });
    }
}