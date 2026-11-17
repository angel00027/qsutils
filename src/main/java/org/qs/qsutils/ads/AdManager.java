package org.qs.qsutils.ads;

import org.bukkit.*;
import org.bukkit.block.BlockFace;
import org.bukkit.entity.Entity;
import org.bukkit.entity.GlowItemFrame;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.inventory.meta.MapMeta;
import org.bukkit.map.MapView;
import org.bukkit.persistence.PersistentDataContainer;
import org.bukkit.persistence.PersistentDataType;
import org.qs.qsutils.Qsutils;
import org.qs.qsutils.util.TimeParser;

import javax.imageio.ImageIO;
import java.awt.AlphaComposite;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.File;
import java.util.*;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.logging.Level;

public class AdManager {

    private final Qsutils plugin;
    private final Map<String, AdDisplay> displays = new ConcurrentHashMap<>();
    private final Map<String, String> categoryPermissions = new HashMap<>();
    private final Map<UUID, String> chatInput = new HashMap<>();

    // Guarda temporalmente los índices que están esperando que su chunk cargue de fondo
    private final java.util.Set<String> pendingSpawns = ConcurrentHashMap.newKeySet();
    private final NamespacedKey adDisplayKey;
    private final NamespacedKey adButtonKey;

    private final Set<String> categories = new HashSet<>();

    private final Map<String, BufferedImage> imageCache = new ConcurrentHashMap<>();
    private final Map<String, List<BufferedImage>> splitCache = new ConcurrentHashMap<>();

    // CACHÉ CRÍTICA: Indexación local por identificador de Chunk para destruir el uso de Bukkit.getEntity()

    private final Map<String, ConcurrentHashMap<UUID, GlowItemFrame>> chunkEntityCache =
            new ConcurrentHashMap<>();

    /*
     * Firma del último render completado por display.
     * Permite a renderAll() saltarse displays sin cambios (evita
     * re-renderizar/re-recorrer las imágenes aunque sean solo una).
     */
    private final Map<String, String> renderedSignature = new ConcurrentHashMap<>();

    private static final int MAX_SPLIT_CACHE = 300;

    private final ExecutorService imageExecutor =
            Executors.newFixedThreadPool(2);


    public static class ButtonConfig {
        public Material material;
        public int model;
        public double ox, oy, oz;
        // Acción del botón (command:/player_command:/message:/broadcast:).
        // Si es null, se usa el nombre (ad_next / ad_prev) como acción.
        public String action;
        // Zona clicable DENTRO de la imagen (coords de tile 0-based).
        // zoneW > 0 y zoneH > 0 => botón invisible sobre la imagen, sin item frame.
        public int zoneX, zoneY, zoneW, zoneH;
        // Si es true, la zona se marca visible sobre la imagen (recuadro + nombre).
        public boolean visible = true;
    }

    // =====================================================
    // PÓSTER ITEM (1 item que al pegarlo arma la imagen)
    // =====================================================
    private final NamespacedKey posterImageKey;
    private final NamespacedKey posterWidthKey;
    private final NamespacedKey posterHeightKey;
    private final NamespacedKey posterModeKey;
    private final NamespacedKey posterIdKey;
    private final NamespacedKey posterOwnerKey;
    private final NamespacedKey posterButtonKey;
    private final NamespacedKey posterNameKey;
    private final NamespacedKey posterCacheKey;

    // Evita pegar el mismo poster dos veces a la vez
    private final Set<String> placingPosters = ConcurrentHashMap.newKeySet();

    private final AdPageIndicator pageIndicator;

    public AdPageIndicator getPageIndicator() {
        return pageIndicator;
    }

    public AdManager(Qsutils plugin) {
        this.plugin = plugin;
        this.pageIndicator = new AdPageIndicator(plugin);
        this.adDisplayKey = new NamespacedKey(plugin, "ad_display");
        this.adButtonKey = new NamespacedKey(plugin, "ad_button");
        this.posterImageKey = new NamespacedKey(plugin, "poster_image");
        this.posterWidthKey = new NamespacedKey(plugin, "poster_width");
        this.posterHeightKey = new NamespacedKey(plugin, "poster_height");
        this.posterModeKey = new NamespacedKey(plugin, "poster_mode");
        this.posterIdKey = new NamespacedKey(plugin, "poster_id");
        this.posterOwnerKey = new NamespacedKey(plugin, "poster_owner");
        this.posterButtonKey = new NamespacedKey(plugin, "poster_button");
        this.posterNameKey = new NamespacedKey(plugin, "poster_name");
        this.posterCacheKey = new NamespacedKey(plugin, "poster_cache_key");

        categories.add("default");
        categories.add("tienda");
        categories.add("eventos");
        categories.add("vip");
    }

    // Identificador rápido de Chunks plano (O(1))
    private String getChunkKey(Location loc) {
        return loc.getWorld().getName() + ":" + (loc.getBlockX() >> 4) + ":" + (loc.getBlockZ() >> 4);
    }

    private BufferedImage loadImageCached(String imageName) {

        return imageCache.computeIfAbsent(imageName, name -> {

            try {

                File file =
                        new File(plugin.getDataFolder(),
                                "images/" + name);

                if (!file.exists() || !file.isFile()) {
                    return null;
                }

                // Limitar tamaño de archivo físico
                long maxFileSize = 10L * 1024L * 1024L; // 10 MB

                if (file.length() > maxFileSize) {

                    plugin.getLogger().warning(
                            "Imagen demasiado pesada: " + name);

                    return null;
                }

                BufferedImage image = ImageIO.read(file);

                if (image == null) {

                    plugin.getLogger().warning(
                            "No se pudo decodificar imagen: " + name);

                    return null;
                }

                // Limitar dimensiones máximas
                int maxDimension = 4096;

                if (image.getWidth() > maxDimension ||
                        image.getHeight() > maxDimension) {

                    plugin.getLogger().warning(
                            "Imagen demasiado grande: " + name +
                                    " (" +
                                    image.getWidth() + "x" +
                                    image.getHeight() + ")");

                    image.flush();

                    return null;
                }

                return image;

            } catch (OutOfMemoryError oom) {

                plugin.getLogger().severe(
                        "OOM cargando imagen: " + name);

                System.gc();

                return null;

            } catch (Exception e) {

                plugin.getLogger().severe(
                        "Error leyendo imagen: " + name);

                e.printStackTrace();

                return null;
            }
        });
    }

    // =====================================================
    // RENDER DISPLAY OPTIMIZADO Y SEGURO
    // =====================================================

    public void renderDisplay(AdDisplay display) {
        if (display == null || display.getCurrentImage() == null) return;

        Location pos1 = display.getPos1();
        Location pos2 = display.getPos2();
        if (pos1 == null || pos2 == null) return;

        World world = pos1.getWorld();
        if (world == null) return;

        try {
            pageIndicator.update(display);
        } catch (Exception ex) {
            plugin.getLogger().warning("Indicador de página: " + ex.getMessage());
        }

        int minX = Math.min(pos1.getBlockX(), pos2.getBlockX());
        int maxX = Math.max(pos1.getBlockX(), pos2.getBlockX());
        int minY = Math.min(pos1.getBlockY(), pos2.getBlockY());
        int maxY = Math.max(pos1.getBlockY(), pos2.getBlockY());
        int minZ = Math.min(pos1.getBlockZ(), pos2.getBlockZ());
        int maxZ = Math.max(pos1.getBlockZ(), pos2.getBlockZ());

        boolean wallOnX = minX != maxX;
        int width = wallOnX ? (maxX - minX) + 1 : (maxZ - minZ) + 1;
        int height = (maxY - minY) + 1;


        long renderVersion = display.nextRenderVersion();

        // PASO 1: Procesar la carga y división asíncronamente
        loadAndSplitAsync(display, width, height).thenAccept(parts -> {
            if (parts.isEmpty() || renderVersion != display.getRenderVersion()) return;

            // PASO 2: Volver al Main Thread únicamente para interactuar con Bukkit
            Bukkit.getScheduler().runTask(plugin, () -> {
                if (renderVersion != display.getRenderVersion()) return;

                try {
                    int totalRequired = width * height;

                    while (display.getImageFrames().size() < totalRequired) {
                        display.getImageFrames().add(null);
                    }

                    if (display.getImageFrames().size() > totalRequired) {
                        for (int i = totalRequired; i < display.getImageFrames().size(); i++) {
                            UUID uuid = display.getImageFrames().get(i);
                            if (uuid != null) {
                                Entity e = findEntityByUUID(world, uuid, getChunkKey(pos1));
                                if (e != null) e.remove();
                            }
                        }
                        display.setImageFrames(new ArrayList<>(display.getImageFrames().subList(0, totalRequired)));
                    }

                    int index = 0;
                    List<Location> locations = new ArrayList<>(totalRequired);
                    List<ItemStack> maps = new ArrayList<>(totalRequired);

                    // Marcado visible de zonas sobre la imagen
                    // zoneOverlay[index] = nombre del botón que pinta ese tile (null = limpio)
                    String[] zoneOverlay = new String[Math.max(0, totalRequired)];
                    StringBuilder sig = new StringBuilder();

                    for (Map.Entry<String, ButtonConfig> e : display.getButtons().entrySet()) {
                        ButtonConfig zb = e.getValue();
                        if (zb.zoneW <= 0 || zb.zoneH <= 0) continue;

                        for (int zy = Math.max(0, zb.zoneY);
                             zy < height && zy < zb.zoneY + zb.zoneH; zy++) {
                            for (int zx = Math.max(0, zb.zoneX);
                                 zx < width && zx < zb.zoneX + zb.zoneW; zx++) {
                                int zi = zy * width + zx;
                                if (zi >= 0 && zi < zoneOverlay.length) {
                                    zoneOverlay[zi] = zb.visible ? e.getKey().toLowerCase() : null;
                                }
                            }
                        }
                        sig.append(e.getKey()).append(';')
                                .append(zb.zoneX).append(',').append(zb.zoneY).append(',')
                                .append(zb.zoneW).append(',').append(zb.zoneH).append('|')
                                .append(zb.visible).append('|');
                    }

                    String overlaySig = Integer.toHexString(sig.toString().hashCode());

                    for (int y = 0; y < height; y++) {
                        for (int x = 0; x < width; x++) {
                            if (index >= parts.size()) break;

                            int realY = maxY - y;
                            int renderX = x;

                            if (wallOnX) {
                                if (display.getFacing() == BlockFace.NORTH) renderX = (width - 1) - x;
                            } else {
                                if (display.getFacing() == BlockFace.EAST) renderX = (width - 1) - x;
                            }

                            Location loc = wallOnX
                                    ? new Location(world, minX + renderX, realY, minZ)
                                    : new Location(world, minX, realY, minZ + renderX);

                            loc = loc.getBlock().getLocation().add(0.5, 0.5, 0.5);

                            switch (display.getFacing()) {
                                case NORTH -> loc.add(0, 0, -0.01);
                                case SOUTH -> loc.add(0, 0, 0.01);
                                case EAST  -> loc.add(0.01, 0, 0);
                                case WEST  -> loc.add(-0.01, 0, 0);
                            }

                            String cacheKey = world.getName() + ":" + display.getCurrentImage() + ":" +
                                    display.getResizeMode().name() + ":" + width + "x" + height + ":" + index
                                    + ":" + overlaySig;

                            BufferedImage part = parts.get(index);
                            if (index < zoneOverlay.length && zoneOverlay[index] != null) {
                                aplicarOverlayZona(part, zoneOverlay[index]);
                            }

                            ItemStack item = MapFactory.createMap(world, part, cacheKey);
                            locations.add(loc);
                            maps.add(item);

                            index++;
                        }
                    }

                    // PASO 3: Ejecutar la amortiguación distribuida por ticks (Batching)
                    processFramesInBatches(display, locations, maps, world, renderVersion, 0, 12, width, height);

                } catch (Exception e) {
                    plugin.getLogger().severe("Error renderizando display de anuncios: " + display.getId());
                    e.printStackTrace();
                }
            });
        });
    }




    // =====================================================
    // REEMPLAZA TODO processFramesInBatches() CORREGIDO
    // =====================================================
    private void processFramesInBatches(
            AdDisplay display,
            List<Location> locations,
            List<ItemStack> maps,
            World world,
            long version,
            int startIndex,
            int batchSize,
            int width,
            int height
    ) {
        if (version != display.getRenderVersion()) {
            return;
        }

        int limit = Math.min(startIndex + batchSize, locations.size());

        for (int i = startIndex; i < limit; i++) {
            final int index = i;
            Location loc = locations.get(index);
            ItemStack newMap = maps.get(index);
            String chunkKey = getChunkKey(loc);
            String spawnKey = display.getId() + ":" + index;

            // Si ya hay un spawn asíncrono en proceso para este índice, no duplicar
            if (pendingSpawns.contains(spawnKey)) {
                continue;
            }

            UUID targetUUID = display.getImageFrames().get(index);
            GlowItemFrame existingFrame = null;

            // O(1) Búsqueda en caché local limpia
            if (targetUUID != null) {
                existingFrame = (GlowItemFrame) findEntityByUUID(chunkKey, targetUUID);
            }

            // Fallback síncrono si la caché se limpió pero el chunk sigue ahí
            if (existingFrame == null && targetUUID != null && loc.isChunkLoaded()) {
                Entity entity = world.getEntity(targetUUID);
                if (entity instanceof GlowItemFrame gif && gif.isValid()) {
                    existingFrame = gif;
                    cacheEntity(chunkKey, gif);
                }
            }

            // 🔥 REUTILIZACIÓN ENCONTRADA: Cambiar el mapa y continuar sin spawnear nada nuevo
            if (existingFrame != null) {
                updateFrameItem(existingFrame, newMap);
                continue;
            }

            // SPAWN CONTROLADO: No existía entidad válida previa en este índice
            pendingSpawns.add(spawnKey);

            world.getChunkAtAsync(loc).thenAccept(chunk -> {
                Bukkit.getScheduler().runTask(plugin, () -> {
                    pendingSpawns.remove(spawnKey);

                    // Si cambió la versión de renderizado mientras cargaba el chunk, abortar
                    if (version != display.getRenderVersion()) {
                        return;
                    }

                    // Doble verificación síncrona dentro del hilo principal antes de forzar un spawn
                    UUID currentUuid = display.getImageFrames().get(index);
                    if (currentUuid != null) {
                        Entity entity = world.getEntity(currentUuid);
                        if (entity instanceof GlowItemFrame gif && gif.isValid()) {
                            cacheEntity(chunkKey, gif);
                            updateFrameItem(gif, newMap);
                            return;
                        }
                    }

                    // Proceder al spawn real si de verdad está vacío el espacio
                    GlowItemFrame frame = world.spawn(loc, GlowItemFrame.class);
                    frame.setFacingDirection(display.getFacing(), true);
                    frame.setVisible(false);
                    frame.setFixed(true);
                    frame.setInvulnerable(true);
                    frame.setPersistent(true);

                    frame.getPersistentDataContainer().set(
                            adDisplayKey,
                            PersistentDataType.STRING,
                            display.getId()
                    );

                    frame.setItem(newMap, false);
                    display.getImageFrames().set(index, frame.getUniqueId());
                    cacheEntity(chunkKey, frame);
                });
            });
        }

        // Siguiente Batch programado para el próximo tick
        if (limit < locations.size()) {
            int nextIndex = limit;
            Bukkit.getScheduler().runTaskLater(
                    plugin,
                    () -> processFramesInBatches(display, locations, maps, world, version, nextIndex, batchSize, width, height),
                    1L
            );
            return;
        }

        // Render completado: guardamos la firma para que renderAll()
        // no vuelva a recorrer este display si no ha cambiado nada.
        renderedSignature.put(
                display.getId(),
                buildRenderSignature(display, width, height)
        );

        // Spawn/Actualización de botones una vez finalizada la carga de la pantalla
        Location pos1 = display.getPos1();
        Location pos2 = display.getPos2();
        if (pos1 == null || pos2 == null) return;

        spawnButtons(
                display,
                world,
                Math.min(pos1.getBlockX(), pos2.getBlockX()),
                Math.min(pos1.getBlockY(), pos2.getBlockY()),
                Math.min(pos1.getBlockZ(), pos2.getBlockZ()),
                Math.max(pos1.getBlockX(), pos2.getBlockX()),
                Math.max(pos1.getBlockY(), pos2.getBlockY()),
                Math.max(pos1.getBlockZ(), pos2.getBlockZ())
        );
    }






    // =====================================================
    // GUARDADO / CARGA ASÍNCRONA AMORTIGUADA

    // 🔥 NUEVO MÉTODO: Guarda los datos de golpe en el hilo principal (Ideal para onDisable)
    public void saveDisplaysImmediately() {
        // Cancelar cualquier guardado amortiguado que esté pendiente en cola
        if (saveTask != -1) {
            Bukkit.getScheduler().cancelTask(saveTask);
            saveTask = -1;
        }

        String yamlContent = buildYamlString();
        File file = new File(plugin.getDataFolder(), "ads.yml");

        try {
            com.google.common.io.Files.createParentDirs(file);
            try (java.io.FileOutputStream out = new java.io.FileOutputStream(file);
                 java.io.OutputStreamWriter writer = new java.io.OutputStreamWriter(out, java.nio.charset.StandardCharsets.UTF_8)) {
                writer.write(yamlContent);
            }
        } catch (Exception e) {
            plugin.getLogger().severe("No se pudo escribir ads.yml de forma síncrona: " + e.getMessage());
        }
    }

    // =====================================================
// GETTERS & SETTERS (Añadir este método aquí)
// =====================================================
// MARCADO VISIBLE DE ZONAS (recuadro + nombre sobre el tile)
// =====================================================

    private static final Color[] ZONE_COLORS = {
            new Color(220, 30, 30),
            new Color(30, 120, 220),
            new Color(40, 180, 60),
            new Color(240, 150, 20),
            new Color(180, 60, 200),
            new Color(30, 190, 190)
    };

    private void aplicarOverlayZona(BufferedImage img, String nombre) {

        if (img == null) return;

        int w = img.getWidth();
        int h = img.getHeight();

        Color color = ZONE_COLORS[Math.floorMod(nombre.hashCode(), ZONE_COLORS.length)];

        Graphics2D g = img.createGraphics();
        try {
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);

            // Tinte translúcido del tile
            g.setComposite(AlphaComposite.getInstance(AlphaComposite.SRC_OVER, 0.5f));
            g.setColor(color);
            g.fillRect(0, 0, w, h);

            // Recuadro exterior
            g.setComposite(AlphaComposite.SrcOver);
            g.setStroke(new BasicStroke(6f));
            g.setColor(color.darker());
            g.drawRect(3, 3, w - 7, h - 7);

            // Etiqueta con el nombre del botón
            Font font = new Font("SansSerif", Font.BOLD, 16);
            g.setFont(font);
            FontMetrics fm = g.getFontMetrics();
            int tw = fm.stringWidth(nombre);
            int tx = Math.max(4, (w - tw) / 2);
            int ty = Math.max(18, fm.getAscent() + 4);

            g.setColor(new Color(0, 0, 0, 170));
            g.fillRect(Math.max(0, tx - 4), ty - fm.getAscent() - 2, Math.min(w, tw + 8), fm.getHeight() + 4);
            g.setColor(Color.WHITE);
            g.drawString(nombre, tx, ty);
        } finally {
            g.dispose();
        }
    }

// =====================================================

    public NamespacedKey getAdDisplayKey() {
        return this.adDisplayKey;
    }



    private void updateFrameItem(GlowItemFrame frame, ItemStack newMap) {
        ItemStack currentItem = frame.getItem();

        if (currentItem == null || currentItem.getType() == Material.AIR) {
            frame.setItem(newMap, false);
            return;
        }

        if (currentItem.getType() != newMap.getType()) {
            frame.setItem(newMap, false);
            return;
        }

        if (newMap.getType() == Material.FILLED_MAP) {
            ItemMeta currentMeta = currentItem.getItemMeta();
            ItemMeta newMeta = newMap.getItemMeta();

            if (currentMeta instanceof MapMeta currentMapMeta && newMeta instanceof MapMeta newMapMeta) {
                if (currentMapMeta.hasMapView() && newMapMeta.hasMapView()) {
                    // Verificar si el ID del MapView cambió. Si es diferente, se reemplaza.
                    if (currentMapMeta.getMapView().getId() != newMapMeta.getMapView().getId()) {
                        frame.setItem(newMap, false);
                    }
                } else {
                    frame.setItem(newMap, false);
                }
            } else {
                frame.setItem(newMap, false);
            }
        }
    }




    private CompletableFuture<List<BufferedImage>> loadAndSplitAsync(
            AdDisplay display,
            int width,
            int height
    ) {

        final String imageName =
                display.getCurrentImage();

        final ResizeMode resizeMode =
                display.getResizeMode();

        return CompletableFuture.supplyAsync(() -> {

            try {

                File file =
                        new File(
                                plugin.getDataFolder(),
                                "images/" + imageName
                        );

                if (!file.exists()) {

                    plugin.getLogger().warning(
                            "Imagen no encontrada: "
                                    + file.getAbsolutePath()
                    );

                    return Collections.emptyList();
                }

                BufferedImage image =
                        loadImageCached(imageName);

                if (image == null) {
                    return Collections.emptyList();
                }

                String splitKey =
                        imageName + ":" +
                                width + "x" + height + ":" +
                                resizeMode.name();

                return getSplitCached(
                        splitKey,
                        image,
                        width,
                        height,
                        resizeMode
                );

            } catch (Exception e) {

                plugin.getLogger().log(
                        Level.SEVERE,
                        "Error cargando imagen: " + imageName,
                        e
                );

                return Collections.emptyList();
            }

        }, imageExecutor);
    }

    // =====================================================
    // VARIANTE PARA POSTERS: NO depende de ningún AdDisplay.
    // Carga y divide una imagen para entregarla como item(s).
    // =====================================================

    private CompletableFuture<List<BufferedImage>> loadAndSplitAsync(
            String imageName,
            int width,
            int height,
            ResizeMode mode
    ) {

        return CompletableFuture.supplyAsync(() -> {

            try {

                BufferedImage image =
                        loadImageCached(imageName);

                if (image == null) {
                    return Collections.emptyList();
                }

                String splitKey =
                        imageName + ":" +
                                width + "x" + height + ":" +
                                mode.name();

                return getSplitCached(
                        splitKey,
                        image,
                        width,
                        height,
                        mode
                );

            } catch (Exception e) {

                plugin.getLogger().log(
                        Level.SEVERE,
                        "Error cargando imagen: " + imageName,
                        e
                );

                return Collections.emptyList();
            }

        }, imageExecutor);
    }

    // =====================================================
    // 🔥 PÓSTERS PARA JUGADORES
    // Entrega el set de mapas (ancho x alto) de una imagen.
    // =====================================================

    public void givePoster(
            Player target,
            String imageName,
            int width,
            int height,
            ResizeMode mode
    ) {

        if (target == null || imageName == null || imageName.isEmpty()) {
            return;
        }

        int max = plugin.getConfig().getInt("ad-items.max-size", 12);

        width = Math.max(1, Math.min(width, max));
        height = Math.max(1, Math.min(height, max));

        final int finalWidth = width;
        final int finalHeight = height;

        loadAndSplitAsync(imageName, width, height, mode).thenAccept(parts -> {

            if (parts.isEmpty()) {
                Bukkit.getScheduler().runTask(plugin, () ->
                        target.sendMessage("§cLa imagen §f" + imageName + " §cno existe o no se pudo cargar.")
                );
                return;
            }

            // Volver al hilo principal únicamente para Bukkit
            Bukkit.getScheduler().runTask(plugin, () -> {

                if (!target.isOnline() || target.isDead()) {
                    return;
                }

                World world = target.getWorld();

                List<ItemStack> maps =
                        new ArrayList<>(parts.size());

                for (int i = 0; i < parts.size(); i++) {

                    String cacheKey =
                            world.getName() + ":" +
                                    imageName + ":" +
                                    mode.name() + ":" +
                                    finalWidth + "x" + finalHeight + ":" +
                                    i;

                    maps.add(MapFactory.createMap(
                            world,
                            parts.get(i),
                            cacheKey
                    ));
                }

                for (ItemStack map : maps) {

                    Map<Integer, ItemStack> leftover =
                            target.getInventory().addItem(map);

                    for (ItemStack drop : leftover.values()) {
                        world.dropItemNaturally(
                                target.getLocation(),
                                drop
                        );
                    }
                }

                target.sendMessage(
                        "§aRecibiste el póster "
                                + "§f" + imageName
                                + " §a(" + finalWidth + "x" + finalHeight
                                + " mapas) en tu inventario."
                );
            });
        });
    }

    public void givePoster(
            Player target,
            String imageName,
            int width,
            int height
    ) {

        ResizeMode mode;

        try {

            mode = ResizeMode.valueOf(
                    plugin.getConfig().getString(
                            "ad-items.resize-mode",
                            "SMART"
                    ).toUpperCase()
            );

        } catch (Exception e) {

            mode = ResizeMode.SMART;
        }

        givePoster(target, imageName, width, height, mode);
    }

    // =====================================================
    // 🔥 ITEM ÚNICO DE PÓSTER
    // Un solo item que al hacer click derecho en la pared
    // extiende la imagen completa (sin pedazos sueltos).
    // =====================================================

    public void givePosterItem(
            Player target,
            String imageName,
            int width,
            int height,
            ResizeMode mode,
            String name
    ) {

        if (target == null || imageName == null || imageName.isEmpty()) {
            return;
        }

        int max = plugin.getConfig().getInt("ad-items.max-size", 12);

        width = Math.max(1, Math.min(width, max));
        height = Math.max(1, Math.min(height, max));

        final int finalWidth = width;
        final int finalHeight = height;

        loadAndSplitAsync(imageName, width, height, mode).thenAccept(parts -> {

            if (parts.isEmpty()) {

                Bukkit.getScheduler().runTask(plugin, () ->
                        target.sendMessage(
                                "§cLa imagen §f" + imageName + " §cno existe o no se pudo cargar."
                        )
                );

                return;
            }

            // Volver al hilo principal únicamente para Bukkit
            Bukkit.getScheduler().runTask(plugin, () -> {

                if (!target.isOnline() || target.isDead()) {
                    return;
                }

                World world = target.getWorld();

                ItemStack item =
                        createPosterItem(
                                world,
                                imageName,
                                finalWidth,
                                finalHeight,
                                mode,
                                parts,
                                target.getUniqueId(),
                                name
                        );

                Map<Integer, ItemStack> leftover =
                        target.getInventory().addItem(item);

                if (!leftover.isEmpty()) {

                    world.dropItemNaturally(
                            target.getLocation(),
                            leftover.get(0)
                    );
                }

                target.sendMessage(
                        "§aRecibiste el póster "
                                + "§f" + (name != null && !name.isBlank() ? name : imageName)
                                + " §a(" + finalWidth + "x" + finalHeight
                                + "). Pégalo haciendo §eclick derecho §aen una pared."
                );
            });
        });
    }

    public void givePosterItem(
            Player target,
            String imageName,
            int width,
            int height,
            ResizeMode mode
    ) {

        givePosterItem(target, imageName, width, height, mode, null);
    }

    public void givePosterItem(
            Player target,
            String imageName,
            int width,
            int height,
            String name
    ) {

        ResizeMode mode = plugin.getPosterImageManager().getMode(imageName);

        if (mode == null) {
            mode = resolveAdItemsResizeMode();
        }

        givePosterItem(target, imageName, width, height, mode, name);
    }

    /*
     * Version simple: usa el tamaño, nombre y modo guardados para la
     * imagen en el editor de imágenes (la config de la imagen manda).
     */
    public void givePosterItem(
            Player target,
            String imageName
    ) {

        if (target == null || imageName == null || imageName.isEmpty()) {
            return;
        }

        int[] size = plugin.getPosterImageManager().getDefaultSize(imageName);

        String name = plugin.getPosterImageManager().getName(imageName);

        givePosterItem(target, imageName, size[0], size[1], name);
    }

    public void givePosterItem(
            Player target,
            String imageName,
            int width,
            int height
    ) {

        givePosterItem(target, imageName, width, height,
                resolveAdItemsResizeMode(), null);
    }

    private ResizeMode resolveAdItemsResizeMode() {

        try {

            return ResizeMode.valueOf(
                    plugin.getConfig().getString(
                            "ad-items.resize-mode",
                            "SMART"
                    ).toUpperCase()
            );

        } catch (Exception e) {

            return ResizeMode.SMART;
        }
    }

    /*
     * Construye el item único con la vista previa de la imagen COMPLETA
     * (escala el póster entero a un solo mapa 128x128) y los datos del
     * póster guardados en el PersistentDataContainer.
     */
    public ItemStack createPosterItem(
            World world,
            String imageName,
            int width,
            int height,
            ResizeMode mode,
            List<BufferedImage> parts,
            UUID owner
    ) {

        return createPosterItem(world, imageName, width, height, mode, parts, owner, null);
    }

    public ItemStack createPosterItem(
            World world,
            String imageName,
            int width,
            int height,
            ResizeMode mode,
            List<BufferedImage> parts,
            UUID owner,
            String name
    ) {

        ItemStack item = new ItemStack(Material.FILLED_MAP);

        MapMeta meta = (MapMeta) item.getItemMeta();

        if (parts != null && !parts.isEmpty()) {

            BufferedImage preview =
                    buildPreviewImage(parts, width, height);

            String previewKey =
                    world.getName() + ":" +
                            imageName + ":" +
                            mode.name() + ":" +
                            width + "x" + height + ":PREVIEW";

            MapView view =
                    MapFactory.getOrCreateView(
                            world,
                            previewKey,
                            preview
                    );

            meta.setMapView(view);
        }

        String displayName =
                name != null && !name.isBlank()
                        ? "§aPóster: §f" + name
                        : "§aPóster: §f" + imageName;

        meta.setDisplayName(displayName);

        List<String> lore = new ArrayList<>();

        List<String> description = plugin.getPosterImageManager().getDescription(imageName);

        if (description != null && !description.isEmpty()) {

            for (String line : description) {
                lore.add("§7" + line);
            }

            lore.add("");
        }

        lore.add("§7Tamaño: §e" + width + "x" + height);
        lore.add("§7Click derecho en una pared para pegarlo.");

        meta.setLore(lore);

        item.setItemMeta(meta);

        ItemMeta im = item.getItemMeta();

        if (im != null) {

            PersistentDataContainer pdc =
                    im.getPersistentDataContainer();

            pdc.set(posterImageKey, PersistentDataType.STRING, imageName);
            pdc.set(posterWidthKey, PersistentDataType.INTEGER, width);
            pdc.set(posterHeightKey, PersistentDataType.INTEGER, height);
            pdc.set(posterModeKey, PersistentDataType.STRING, mode.name());
            pdc.set(posterIdKey, PersistentDataType.STRING, UUID.randomUUID().toString());

            if (name != null && !name.isBlank()) {
                pdc.set(posterNameKey, PersistentDataType.STRING, name);
            }

            if (owner != null) {
                pdc.set(posterOwnerKey, PersistentDataType.STRING, owner.toString());
            }

            item.setItemMeta(im);
        }

        return item;
    }

    /*
     * Convierte los tiles (ancho x alto) del póster en un único mapa de
     * vista previa 128x128 con la imagen completa escalada.
     */
    private BufferedImage buildPreviewImage(
            List<BufferedImage> parts,
            int width,
            int height
    ) {

        int canvasWidth = width * 128;
        int canvasHeight = height * 128;

        BufferedImage full =
                new BufferedImage(
                        canvasWidth,
                        canvasHeight,
                        BufferedImage.TYPE_INT_RGB
                );

        Graphics2D fg = full.createGraphics();

        fg.setColor(Color.BLACK);

        fg.fillRect(0, 0, canvasWidth, canvasHeight);

        for (int row = 0; row < height; row++) {

            for (int col = 0; col < width; col++) {

                int idx = (row * width) + col;

                if (idx >= parts.size()) {
                    continue;
                }

                fg.drawImage(
                        parts.get(idx),
                        col * 128,
                        row * 128,
                        null
                );
            }
        }

        fg.dispose();

        BufferedImage preview =
                new BufferedImage(
                        128,
                        128,
                        BufferedImage.TYPE_INT_RGB
                );

        Graphics2D g = preview.createGraphics();

        g.setRenderingHint(
                RenderingHints.KEY_INTERPOLATION,
                RenderingHints.VALUE_INTERPOLATION_BICUBIC
        );

        g.setRenderingHint(
                RenderingHints.KEY_RENDERING,
                RenderingHints.VALUE_RENDER_QUALITY
        );

        g.setColor(Color.BLACK);

        g.fillRect(0, 0, 128, 128);

        g.drawImage(
                full,
                0,
                0,
                128,
                128,
                null
        );

        g.dispose();

        full.flush();

        return preview;
    }

    /*
     * Vista previa completa (128x128) de un póster ya colocado, si su
     * imagen sigue en caché. Si no hay nada en caché devuelve la vista
     * del propio frame (fallback rápido y síncrono).
     */
    private MapView getCachedPreviewView(
            World world,
            String imageName,
            int width,
            int height,
            ResizeMode mode
    ) {

        if (imageName == null) {
            return null;
        }

        String splitKey =
                imageName + ":" +
                        width + "x" + height + ":" +
                        mode.name();

        List<BufferedImage> parts = splitCache.get(splitKey);

        if (parts == null || parts.isEmpty()) {
            return null;
        }

        BufferedImage preview =
                buildPreviewImage(parts, width, height);

        String previewKey =
                world.getName() + ":" +
                        imageName + ":" +
                        mode.name() + ":" +
                        width + "x" + height + ":PREVIEW";

        return MapFactory.getOrCreateView(world, previewKey, preview);
    }

    public boolean isPosterItem(ItemStack item) {

        if (item == null || item.getType() != Material.FILLED_MAP) {
            return false;
        }

        ItemMeta im = item.getItemMeta();

        return im != null
                && im.getPersistentDataContainer()
                .has(posterImageKey, PersistentDataType.STRING);
    }

    public String getPosterImage(ItemStack item) {
        ItemMeta im = item.getItemMeta();
        if (im == null) return null;
        return im.getPersistentDataContainer()
                .get(posterImageKey, PersistentDataType.STRING);
    }

    public int[] getPosterSize(ItemStack item) {
        ItemMeta im = item.getItemMeta();
        if (im == null) return null;
        PersistentDataContainer pdc = im.getPersistentDataContainer();
        if (!pdc.has(posterWidthKey, PersistentDataType.INTEGER)
                || !pdc.has(posterHeightKey, PersistentDataType.INTEGER)) {
            return null;
        }
        return new int[]{
                pdc.get(posterWidthKey, PersistentDataType.INTEGER),
                pdc.get(posterHeightKey, PersistentDataType.INTEGER)
        };
    }

    public ResizeMode getPosterMode(ItemStack item) {
        ItemMeta im = item.getItemMeta();
        if (im == null) return null;
        String name = im.getPersistentDataContainer()
                .get(posterModeKey, PersistentDataType.STRING);
        try {
            return name == null ? ResizeMode.SMART : ResizeMode.valueOf(name);
        } catch (Exception e) {
            return ResizeMode.SMART;
        }
    }

    public String getPosterId(ItemStack item) {
        ItemMeta im = item.getItemMeta();
        if (im == null) return null;
        return im.getPersistentDataContainer()
                .get(posterIdKey, PersistentDataType.STRING);
    }

    public UUID getPosterOwner(ItemStack item) {
        ItemMeta im = item.getItemMeta();
        if (im == null) return null;
        String owner = im.getPersistentDataContainer()
                .get(posterOwnerKey, PersistentDataType.STRING);
        if (owner == null) return null;
        try {
            return UUID.fromString(owner);
        } catch (Exception e) {
            return null;
        }
    }

    public UUID getPosterOwnerFromFrame(GlowItemFrame frame) {
        String owner = frame.getPersistentDataContainer()
                .get(posterOwnerKey, PersistentDataType.STRING);
        if (owner == null) return null;
        try {
            return UUID.fromString(owner);
        } catch (Exception e) {
            return null;
        }
    }

    public String getPosterName(ItemStack item) {
        ItemMeta im = item.getItemMeta();
        if (im == null) return null;
        return im.getPersistentDataContainer()
                .get(posterNameKey, PersistentDataType.STRING);
    }

    public String getPosterNameFromFrame(GlowItemFrame frame) {
        return frame.getPersistentDataContainer()
                .get(posterNameKey, PersistentDataType.STRING);
    }

    public String getPosterCacheKeyFromFrame(GlowItemFrame frame) {
        return frame.getPersistentDataContainer()
                .get(posterCacheKey, PersistentDataType.STRING);
    }

    public NamespacedKey getPosterNameKey() {
        return posterNameKey;
    }

    /*
     * Retira el póster completo: elimina TODOS los frames del mismo
     * posterId y suelta un único item del póster reconstruido.
     */
    public void retirarPoster(GlowItemFrame frame, Player player) {

        if (frame == null || !frame.isValid()) {
            return;
        }

        String posterId =
                frame.getPersistentDataContainer()
                        .get(posterIdKey, PersistentDataType.STRING);

        if (posterId == null) {
            return;
        }

        if (!player.hasPermission("qsutils.ads.admin")) {

            UUID owner = getPosterOwnerFromFrame(frame);

            if (owner == null || !owner.equals(player.getUniqueId())) {
                player.sendMessage("§cEste póster solo puede retirarlo quien lo colocó.");
                return;
            }
        }

        ItemStack poster = createPosterItemFromFrame(frame);

        Location loc = frame.getLocation().add(0.5, 0, 0.5);

        // Juntar todos los frames del póster (pueden estar en varios chunks)
        List<String[]> removals = new ArrayList<>();

        for (Map.Entry<String, ConcurrentHashMap<UUID, GlowItemFrame>> e
                : chunkEntityCache.entrySet()) {

            for (Map.Entry<UUID, GlowItemFrame> f : e.getValue().entrySet()) {

                GlowItemFrame gf = f.getValue();

                if (gf == null || !gf.isValid()) {
                    continue;
                }

                String id = gf.getPersistentDataContainer()
                        .get(posterIdKey, PersistentDataType.STRING);

                if (posterId.equals(id)) {
                    removals.add(new String[]{e.getKey(), f.getKey().toString()});
                }
            }
        }

        for (String[] r : removals) {

            String chunkKey = r[0];

            UUID uuid;
            try {
                uuid = UUID.fromString(r[1]);
            } catch (Exception ignored) {
                continue;
            }

            Map<UUID, GlowItemFrame> map = chunkEntityCache.get(chunkKey);

            if (map == null) {
                continue;
            }

            GlowItemFrame gf = map.get(uuid);

            if (gf != null && gf.isValid()) {
                gf.remove();
            }

            uncacheEntity(chunkKey, uuid);
        }

        // Por si el frame golpeado no estaba cacheado
        if (frame.isValid()) {
            frame.remove();
            uncacheEntity(getChunkKey(frame.getLocation()), frame.getUniqueId());
        }

        if (poster != null) {
            loc.getWorld().dropItemNaturally(loc, poster);
            player.sendMessage("§aRetiraste el póster completo. Pégalo de nuevo con click derecho en una pared.");
        }
    }

    // =====================================================
    // PEGAR EL PÓSTER EN LA PARED
    // =====================================================

    public void placePoster(
            Player player,
            Location anchor,
            org.bukkit.block.BlockFace facing,
            String imageName,
            int width,
            int height,
            ResizeMode mode,
            String posterId,
            UUID owner,
            String name
    ) {

        if (posterId == null || !placingPosters.add(posterId)) {
            player.sendMessage("§cEse póster ya se está pegando.");
            return;
        }

        loadAndSplitAsync(imageName, width, height, mode).thenAccept(parts -> {

            if (parts.isEmpty()) {

                placingPosters.remove(posterId);

                Bukkit.getScheduler().runTask(plugin, () ->
                        player.sendMessage(
                                "§cLa imagen §f" + imageName + " §cno existe o no se pudo cargar."
                        )
                );

                return;
            }

            Bukkit.getScheduler().runTask(plugin, () -> {

                placingPosters.remove(posterId);

                if (!player.isOnline()) {
                    return;
                }

                spawnPosterGrid(
                        player.getWorld(),
                        anchor,
                        facing,
                        parts,
                        width,
                        height,
                        mode,
                        imageName,
                        posterId,
                        owner,
                        name
                );

                player.sendMessage(
                        "§aPóster pegado: §f"
                                + (name != null && !name.isBlank() ? name : imageName)
                                + " §a(" + width + "x" + height + ")."
                );
            });
        });
    }

    private void spawnPosterGrid(
            World world,
            Location anchor,
            org.bukkit.block.BlockFace facing,
            List<BufferedImage> parts,
            int width,
            int height,
            ResizeMode mode,
            String imageName,
            String posterId,
            UUID owner,
            String name
    ) {

        int cx = anchor.getBlockX();
        int cy = anchor.getBlockY();
        int cz = anchor.getBlockZ();

        // Eje horizontal de la pared
        boolean horizontalX =
                facing == org.bukkit.block.BlockFace.NORTH
                        || facing == org.bukkit.block.BlockFace.SOUTH;

        // Corrige la orientación de izquierda-derecha según la cara
        boolean flipX =
                facing == org.bukkit.block.BlockFace.NORTH
                        || facing == org.bukkit.block.BlockFace.EAST;

        int x0 = horizontalX ? cx - ((width - 1) / 2) : cx;
        int z0 = horizontalX ? cz : cz - ((width - 1) / 2);
        int y0 = cy - ((height - 1) / 2);

        int frameX = cx;
        int frameZ = cz;

        switch (facing) {

            case NORTH -> frameZ = cz - 1;
            case SOUTH -> frameZ = cz + 1;
            case EAST -> frameX = cx + 1;
            case WEST -> frameX = cx - 1;
            default -> {
                return; // Solo paredes horizontales (N/S/E/W)
            }
        }

        for (int row = 0; row < height; row++) {

            for (int col = 0; col < width; col++) {

                int index = (row * width) + col;

                int x = horizontalX ? x0 + (flipX ? (width - 1) - col : col) : frameX;
                int z = horizontalX ? frameZ : z0 + (flipX ? (width - 1) - col : col);
                int y = y0 + (height - 1) - row;

                Location frameLoc =
                        new Location(world, x, y, z)
                                .add(0.5, 0.5, 0.5);

                if (!frameLoc.isChunkLoaded()) {
                    continue;
                }

                // Si hay un bloque sólido donde iría el frame, lo saltamos
                if (frameLoc.getBlock().getType().isOccluding()) {
                    continue;
                }

                String cacheKey =
                        world.getName() + ":" +
                                imageName + ":" +
                                mode.name() + ":" +
                                width + "x" + height + ":" +
                                index;

                ItemStack map =
                        MapFactory.createMap(
                                world,
                                parts.get(index),
                                cacheKey
                        );

                GlowItemFrame frame =
                        world.spawn(frameLoc, GlowItemFrame.class);

                frame.setFacingDirection(facing, true);
                frame.setVisible(false);
                frame.setPersistent(true);

                frame.getPersistentDataContainer().set(
                        posterIdKey,
                        PersistentDataType.STRING,
                        posterId
                );

                frame.getPersistentDataContainer().set(
                        posterImageKey,
                        PersistentDataType.STRING,
                        imageName
                );

                frame.getPersistentDataContainer().set(
                        posterWidthKey,
                        PersistentDataType.INTEGER,
                        width
                );

                frame.getPersistentDataContainer().set(
                        posterHeightKey,
                        PersistentDataType.INTEGER,
                        height
                );

                frame.getPersistentDataContainer().set(
                        posterModeKey,
                        PersistentDataType.STRING,
                        mode.name()
                );

                frame.getPersistentDataContainer().set(
                        posterCacheKey,
                        PersistentDataType.STRING,
                        cacheKey
                );

                if (name != null && !name.isBlank()) {
                    frame.getPersistentDataContainer().set(
                            posterNameKey,
                            PersistentDataType.STRING,
                            name
                    );
                }

                if (owner != null) {
                    frame.getPersistentDataContainer().set(
                            posterOwnerKey,
                            PersistentDataType.STRING,
                            owner.toString()
                    );
                }

                frame.setItem(map, false);

                cacheEntity(getChunkKey(frameLoc), frame);
            }
        }

        // 🔥 Botones configurables por imagen (estilo InteractiveBoard)
        spawnPosterButtons(world, anchor, facing, width, height, imageName, posterId);
    }

    // =====================================================
    // BOTONES EN PÓSTERS (estilo InteractiveBoard)
    // Se colocan sobre tiles concretos del póster al pegarlo.
    // =====================================================

    private void spawnPosterButtons(
            World world,
            Location anchor,
            org.bukkit.block.BlockFace facing,
            int width,
            int height,
            String imageName,
            String posterId
    ) {

        List<Map<?, ?>> buttons =
                getPosterButtons(imageName);

        if (buttons.isEmpty()) {
            return;
        }

        boolean horizontalX =
                facing == org.bukkit.block.BlockFace.NORTH
                        || facing == org.bukkit.block.BlockFace.SOUTH;

        boolean flipX =
                facing == org.bukkit.block.BlockFace.NORTH
                        || facing == org.bukkit.block.BlockFace.EAST;

        int cx = anchor.getBlockX();
        int cy = anchor.getBlockY();
        int cz = anchor.getBlockZ();

        int x0 = horizontalX ? cx - ((width - 1) / 2) : cx;
        int z0 = horizontalX ? cz : cz - ((width - 1) / 2);
        int y0 = cy - ((height - 1) / 2);

        int frameX = cx;
        int frameZ = cz;

        switch (facing) {
            case NORTH -> frameZ = cz - 1;
            case SOUTH -> frameZ = cz + 1;
            case EAST -> frameX = cx + 1;
            case WEST -> frameX = cx - 1;
            default -> {
                return;
            }
        }

        for (Map<?, ?> raw : buttons) {

            try {

                Number nX = (Number) raw.get("x");
                Number nY = (Number) raw.get("y");

                if (nX == null || nY == null) {
                    continue;
                }

                int col = nX.intValue();
                int row = nY.intValue();

                if (col < 0 || col >= width || row < 0 || row >= height) {
                    continue;
                }

                String action = String.valueOf(raw.get("action"));

                if (action == null || action.isBlank()) {
                    continue;
                }

                Material material = Material.DIAMOND;

                if (raw.get("material") != null) {

                    try {

                        material = Material.valueOf(
                                String.valueOf(raw.get("material")).toUpperCase()
                        );

                    } catch (Exception ignored) {
                    }
                }

                int model = 0;

                if (raw.get("model") instanceof Number nModel) {
                    model = nModel.intValue();
                }

                int bx = horizontalX ? x0 + (flipX ? (width - 1) - col : col) : frameX;
                int bz = horizontalX ? frameZ : z0 + (flipX ? (width - 1) - col : col);
                int by = y0 + (height - 1) - row;

                Location btnLoc =
                        new Location(world, bx + 0.5, by + 0.5, bz + 0.5);

                // Destaca el botón hacia fuera de la pared
                switch (facing) {
                    case NORTH -> btnLoc.add(0, 0, -0.35);
                    case SOUTH -> btnLoc.add(0, 0, 0.35);
                    case EAST -> btnLoc.add(0.35, 0, 0);
                    case WEST -> btnLoc.add(-0.35, 0, 0);
                }

                if (!btnLoc.isChunkLoaded()) {
                    continue;
                }

                GlowItemFrame button =
                        world.spawn(btnLoc, GlowItemFrame.class);

                button.setFacingDirection(facing, true);
                button.setVisible(false);
                button.setFixed(true);
                button.setInvulnerable(true);
                button.setPersistent(true);

                button.getPersistentDataContainer().set(
                        posterIdKey,
                        PersistentDataType.STRING,
                        posterId
                );

                button.getPersistentDataContainer().set(
                        posterButtonKey,
                        PersistentDataType.STRING,
                        action
                );

                ItemStack icon = new ItemStack(material);

                ItemMeta im = icon.getItemMeta();

                if (im != null) {

                    if (model > 0) {
                        im.setCustomModelData(model);
                    }

                    icon.setItemMeta(im);
                }

                button.setItem(icon, false);

                cacheEntity(getChunkKey(btnLoc), button);

            } catch (Exception ignored) {
            }
        }
    }

    /*
     * Botones configurados para una imagen en ad-items.buttons.
     * Acepta la clave con o sin extensión ("ejemplo.png" o "ejemplo").
     */
    private List<Map<?, ?>> getPosterButtons(String imageName) {

        org.bukkit.configuration.ConfigurationSection sec =
                plugin.getConfig()
                        .getConfigurationSection("ad-items.buttons");

        if (sec == null || imageName == null) {
            return new ArrayList<>();
        }

        List<Map<?, ?>> list = sec.getMapList(imageName);

        if (!list.isEmpty()) {
            return list;
        }

        String bare = imageName;

        int dot = bare.lastIndexOf('.');

        if (dot > 0) {
            bare = bare.substring(0, dot);
        }

        return sec.getMapList(bare);
    }

    public NamespacedKey getPosterButtonKey() {
        return posterButtonKey;
    }

    /*
     * Reconstruye el item único del póster a partir de un frame
     * (conserva la vista previa del mapa y los datos guardados).
     * Se usa al retirar el póster rompiendo un frame.
     */
    public ItemStack createPosterItemFromFrame(GlowItemFrame frame) {

        PersistentDataContainer pdc =
                frame.getPersistentDataContainer();

        String image = pdc.get(posterImageKey, PersistentDataType.STRING);
        Integer w = pdc.get(posterWidthKey, PersistentDataType.INTEGER);
        Integer h = pdc.get(posterHeightKey, PersistentDataType.INTEGER);
        String modeName = pdc.get(posterModeKey, PersistentDataType.STRING);
        String id = pdc.get(posterIdKey, PersistentDataType.STRING);
        String ownerStr = pdc.get(posterOwnerKey, PersistentDataType.STRING);
        String name = pdc.get(posterNameKey, PersistentDataType.STRING);

        if (image == null || w == null || h == null) {
            return null;
        }

        ResizeMode mode = ResizeMode.SMART;

        try {
            if (modeName != null) {
                mode = ResizeMode.valueOf(modeName);
            }
        } catch (Exception ignored) {
        }

        ItemStack map = frame.getItem();

        if (map == null || map.getType() != Material.FILLED_MAP) {
            map = new ItemStack(Material.FILLED_MAP);
        }

        ItemStack poster = map.clone();

        ItemMeta im = poster.getItemMeta();

        if (im == null) {
            return null;
        }

        if (im instanceof MapMeta mm
                && frame.getWorld() != null) {

            // Vista previa completa si la imagen sigue en caché
            MapView previewView =
                    getCachedPreviewView(
                            frame.getWorld(),
                            image,
                            w,
                            h,
                            mode
                    );

            if (previewView != null) {
                mm.setMapView(previewView);
                poster.setItemMeta(im);
                im = poster.getItemMeta();
            }
        }

        String displayName =
                name != null && !name.isBlank()
                        ? "§aPóster: §f" + name
                        : "§aPóster: §f" + image;

        im.setDisplayName(displayName);

        List<String> lore = new ArrayList<>();

        List<String> description = plugin.getPosterImageManager().getDescription(image);

        if (description != null && !description.isEmpty()) {

            for (String line : description) {
                lore.add("§7" + line);
            }

            lore.add("");
        }

        lore.add("§7Tamaño: §e" + w + "x" + h);
        lore.add("§7Click derecho en una pared para pegarlo.");

        im.setLore(lore);

        PersistentDataContainer p = im.getPersistentDataContainer();

        p.set(posterImageKey, PersistentDataType.STRING, image);
        p.set(posterWidthKey, PersistentDataType.INTEGER, w);
        p.set(posterHeightKey, PersistentDataType.INTEGER, h);
        p.set(posterModeKey, PersistentDataType.STRING, mode.name());
        p.set(posterIdKey, PersistentDataType.STRING,
                id != null ? id : UUID.randomUUID().toString());

        if (name != null && !name.isBlank()) {
            p.set(posterNameKey, PersistentDataType.STRING, name);
        }

        if (ownerStr != null) {
            p.set(posterOwnerKey, PersistentDataType.STRING, ownerStr);
        }

        poster.setItemMeta(im);

        return poster;
    }

    public NamespacedKey getPosterImageKey() {
        return posterImageKey;
    }

    public NamespacedKey getPosterIdKey() {
        return posterIdKey;
    }

    /*
     * Parsea "3x2" -> {3, 2}. Devuelve null si el formato es inválido.
     */
    public static int[] parseSize(String input) {

        if (input == null) {
            return null;
        }

        String s = input.toLowerCase().trim();

        int idx = s.indexOf('x');

        if (idx <= 0 || idx == s.length() - 1) {
            return null;
        }

        try {

            int w = Integer.parseInt(s.substring(0, idx).trim());
            int h = Integer.parseInt(s.substring(idx + 1).trim());

            if (w <= 0 || h <= 0) {
                return null;
            }

            return new int[]{w, h};

        } catch (NumberFormatException e) {
            return null;
        }
    }



// MANEJO DE BOTONES (FIX ROBUSTO CONTRA FUGAS)
// =====================================================
private void spawnButtons(AdDisplay display, World world, int minX, int minY, int minZ, int maxX, int maxY, int maxZ) {
    Map<String, ButtonConfig> buttons = display.getButtons();

    // 🔥 VERIFICACIÓN ESTRICTA: Si no hay botones configurados, frena el proceso de inmediato.
    if (buttons == null || buttons.isEmpty()) {
        return;
    }

    if (!buttons.containsKey("ad_prev") && !buttons.containsKey("ad_next")) {
        return;
    }

    BlockFace face = display.getFacing();
    Location prevLoc;
    Location nextLoc;

    switch (face) {
        case NORTH -> {
            prevLoc = new Location(world, minX, minY, minZ);
            nextLoc = new Location(world, maxX, minY, minZ);
        }
        case SOUTH -> {
            prevLoc = new Location(world, maxX, minY, maxZ);
            nextLoc = new Location(world, minX, minY, maxZ);
        }
        case EAST -> {
            prevLoc = new Location(world, maxX, minY, minZ);
            nextLoc = new Location(world, maxX, minY, maxZ);
        }
        case WEST -> {
            prevLoc = new Location(world, minX, minY, maxZ);
            nextLoc = new Location(world, minX, minY, minZ);
        }
        default -> {
            prevLoc = new Location(world, minX, minY, minZ);
            nextLoc = new Location(world, maxX, minY, maxZ);
        }
    }

    prevLoc = prevLoc.clone().add(0.5, 0.5, 0.5);
    nextLoc = nextLoc.clone().add(0.5, 0.5, 0.5);

    // 🔥 Limpieza total y física basada en proximidad y NBT para asegurar 0 duplicados
    clearButtons(display);

    // Solo spawnea si el botón específico fue declarado en el archivo ads.yml
    if (buttons.containsKey("ad_prev")) {
        spawnButton(display, world, prevLoc, "ad_prev");
    }
    if (buttons.containsKey("ad_next")) {
        spawnButton(display, world, nextLoc, "ad_next");
    }
}



// =====================================================
// REEMPLAZA spawnButton()
// =====================================================

    private void spawnButton(
            AdDisplay display,
            World world,
            Location loc,
            String name
    ) {

        ButtonConfig btn =
                display.getButtons()
                        .get(name.toLowerCase());

        if (btn == null) {
            return;
        }

        // Botones de zona: no se renderizan como item frames,
        // son zonas clicables sobre la propia imagen.
        if (btn.zoneW > 0 && btn.zoneH > 0) {
            return;
        }

        Location spawnLoc =
                loc.clone();

        double x = btn.ox;
        double y = btn.oy;
        double z = btn.oz;

        switch (display.getFacing()) {

            case NORTH ->
                    spawnLoc.add(x, y, -z);

            case SOUTH ->
                    spawnLoc.add(-x, y, z);

            case EAST ->
                    spawnLoc.add(z, y, x);

            case WEST ->
                    spawnLoc.add(-z, y, -x);
        }

        if (!spawnLoc.isChunkLoaded()) {
            return;
        }

        GlowItemFrame frame =
                world.spawn(
                        spawnLoc,
                        GlowItemFrame.class
                );

        frame.setFacingDirection(
                display.getFacing(),
                true
        );

        frame.setVisible(false);

        frame.setFixed(true);

        frame.setInvulnerable(true);

        frame.setPersistent(true);

        frame.getPersistentDataContainer().set(
                adButtonKey,
                PersistentDataType.STRING,
                display.getId() + ":" + name
        );

        Material material =
                btn.material != null
                        ? btn.material
                        : Material.ARROW;

        ItemStack item =
                new ItemStack(material);

        ItemMeta meta =
                item.getItemMeta();

        if (meta != null) {

            meta.setCustomModelData(btn.model);

            item.setItemMeta(meta);
        }

        frame.setItem(item, false);

        display.getButtonFrames()
                .add(frame.getUniqueId());

        cacheEntity(
                getChunkKey(spawnLoc),
                frame
        );
    }


    public void clearButtons(AdDisplay display) {
        Location pos = display.getPos1();
        if (pos == null || pos.getWorld() == null) {
            return;
        }

        String chunkKey = getChunkKey(pos);

        // 1. Limpieza estándar por UUID desde la lista de memoria
        if (!display.getButtonFrames().isEmpty()) {
            Iterator<UUID> iterator = display.getButtonFrames().iterator();
            while (iterator.hasNext()) {
                UUID uuid = iterator.next();
                Entity entity = findEntityByUUID(chunkKey, uuid);
                if (entity == null && pos.isChunkLoaded()) {
                    entity = pos.getWorld().getEntity(uuid);
                }
                if (entity != null) {
                    entity.remove();
                    uncacheEntity(chunkKey, uuid);
                }
                iterator.remove();
            }
        }

        // 2. 🔥 FILTRO DE SEGURIDAD ABSOLUTO (Anti-Duplicados en Vivo):
        // Buscamos cualquier GlowItemFrame residual en el área del display que tenga el NBT del botón de este display
        if (pos.isChunkLoaded()) {
            Location pos2 = display.getPos2();
            if (pos2 != null) {
                Location center = pos.clone().add(pos2).multiply(0.5);
                double radius = pos.distance(pos2) + 2.0;

                for (Entity entity : center.getWorld().getNearbyEntities(center, radius, radius, radius)) {
                    if (entity instanceof GlowItemFrame frame) {
                        if (frame.getPersistentDataContainer().has(adButtonKey, PersistentDataType.STRING)) {
                            String data = frame.getPersistentDataContainer().get(adButtonKey, PersistentDataType.STRING);
                            if (data != null && data.startsWith(display.getId() + ":")) {
                                frame.remove();
                                uncacheEntity(chunkKey, frame.getUniqueId());
                            }
                        }
                    }
                }
            }
        }
    }



    public void refreshButtons(AdDisplay display) {
        if (display == null) return;

        Location pos1 = display.getPos1();
        Location pos2 = display.getPos2();
        if (pos1 == null || pos2 == null) return;

        World world = pos1.getWorld();
        if (world == null) return;

        int minX = Math.min(pos1.getBlockX(), pos2.getBlockX());
        int maxX = Math.max(pos1.getBlockX(), pos2.getBlockX());
        int minY = Math.min(pos1.getBlockY(), pos2.getBlockY());
        int minZ = Math.min(pos1.getBlockZ(), pos2.getBlockZ());
        int maxZ = Math.max(pos1.getBlockZ(), pos2.getBlockZ());

        spawnButtons(display, world, minX, minY, minZ, maxX, Math.max(pos1.getBlockY(), pos2.getBlockY()), maxZ);
    }

    /**
     * Auxiliar de alto rendimiento para ubicar la entidad sin congelar la API de Bukkit.
     */
    private Entity findEntityByUUID(
            World world,
            UUID uuid,
            String chunkKey
    ) {

        ConcurrentHashMap<UUID, GlowItemFrame> cached =
                chunkEntityCache.get(chunkKey);

        if (cached != null) {

            GlowItemFrame frame =
                    cached.get(uuid);

            if (frame != null &&
                    frame.isValid()) {

                return frame;
            }

            // limpiar referencias inválidas
            cached.remove(uuid);

            if (cached.isEmpty()) {
                chunkEntityCache.remove(chunkKey);
            }
        }

        // fallback seguro
        Entity entity =
                world.getEntity(uuid);

        if (entity instanceof GlowItemFrame gif &&
                gif.isValid()) {

            cacheEntity(
                    chunkKey,
                    gif
            );

            return gif;
        }

        return null;
    }

    public void handleChunkUnload(
            String worldName,
            int cx,
            int cz
    ) {

        String key =
                worldName + ":" + cx + ":" + cz;

        ConcurrentHashMap<UUID, GlowItemFrame> removed =
                chunkEntityCache.remove(key);

        if (removed != null) {
            removed.clear();
        }
    }

    public void clearFrames(AdDisplay display) {

        if (display == null ||
                display.getImageFrames().isEmpty()) {
            return;
        }

        List<UUID> toRemove =
                new ArrayList<>(
                        display.getImageFrames()
                );

        display.getImageFrames().clear();

        // 🔥 Eliminar la firma: tras borrar los frames, el display
        // debe poder volver a renderizarse por completo.
        renderedSignature.remove(display.getId());

        Runnable task = () -> {

            Location pos =
                    display.getPos1();

            if (pos == null ||
                    pos.getWorld() == null) {
                return;
            }

            String chunkKey =
                    getChunkKey(pos);

            for (UUID uuid : toRemove) {

                Entity entity =
                        findEntityByUUID(
                                chunkKey,
                                uuid
                        );

                if (entity != null) {

                    entity.remove();

                    uncacheEntity(
                            chunkKey,
                            uuid
                    );
                }
            }
        };

        if (Bukkit.isPrimaryThread()) {
            task.run();
        } else {
            Bukkit.getScheduler()
                    .runTask(plugin, task);
        }
    }


    private List<BufferedImage> getSplitCached(
            String key,
            BufferedImage image,
            int width,
            int height,
            ResizeMode mode
    ) {

        List<BufferedImage> existing =
                splitCache.get(key);

        if (existing != null) {
            return existing;
        }

        synchronized (splitCache) {

            existing = splitCache.get(key);

            if (existing != null) {
                return existing;
            }

            if (splitCache.size() >= MAX_SPLIT_CACHE) {

                Iterator<Map.Entry<String,
                        List<BufferedImage>>> it =
                        splitCache.entrySet().iterator();

                if (it.hasNext()) {

                    Map.Entry<String,
                            List<BufferedImage>> entry =
                            it.next();

                    List<BufferedImage> parts =
                            entry.getValue();

                    if (parts != null) {
                        parts.forEach(
                                BufferedImage::flush
                        );
                    }

                    // Extraer nombre de imagen de la clave: imagen:WxH:MODE
                    String evictedKey = entry.getKey();
                    int colon = evictedKey.indexOf(':');
                    if (colon > 0) {
                        MapFactory.removeAllForImage(
                                evictedKey.substring(0, colon)
                        );
                    }

                    it.remove();
                }
            }

            List<BufferedImage> result =
                    ImageSplitter.split(
                            image,
                            width,
                            height,
                            mode
                    );

            splitCache.put(key, result);

            return result;
        }
    }






    // =====================================================
    // GUARDADO / CARGA ASÍNCRONA AMORTIGUADA
    // =====================================================

    private int saveTask = -1;

    public void queueSave() {
        if (saveTask != -1) {
            Bukkit.getScheduler().cancelTask(saveTask);
        }

        saveTask = Bukkit.getScheduler().runTaskLater(plugin, () -> {
            saveTask = -1;

            String yamlContent = buildYamlString();
            File file = new File(plugin.getDataFolder(), "ads.yml");

            Bukkit.getScheduler().runTaskAsynchronously(plugin, () -> {
                try {
                    com.google.common.io.Files.createParentDirs(file);
                    try (java.io.FileOutputStream out = new java.io.FileOutputStream(file);
                         java.io.OutputStreamWriter writer = new java.io.OutputStreamWriter(out, java.nio.charset.StandardCharsets.UTF_8)) {
                        writer.write(yamlContent);
                    }
                } catch (Exception e) {
                    plugin.getLogger().severe("No se pudo escribir ads.yml asíncronamente: " + e.getMessage());
                }
            });
        }, 20L).getTaskId();
    }

    private String buildYamlString() {
        org.bukkit.configuration.file.YamlConfiguration config = new org.bukkit.configuration.file.YamlConfiguration();

        for (AdDisplay display : displays.values()) {
            String path = "displays." + display.getId();

            config.set(path + ".pos1", display.getPos1());
            config.set(path + ".pos2", display.getPos2());
            config.set(path + ".facing", display.getFacing().name());
            config.set(path + ".images", display.getImages());
            config.set(path + ".interval", display.getInterval());
            config.set(path + ".category", display.getCategory());
            config.set(path + ".price", display.getPricePerMinute());
            config.set(path + ".buyable", display.isBuyable());
            config.set(path + ".cooldown-display", display.getCooldownRaw());
            config.set(path + ".resize-mode", display.getResizeMode().name());

            var btns = display.getButtons();
            if (btns != null) {
                for (Map.Entry<String, ButtonConfig> entry : btns.entrySet()) {
                    String key = entry.getKey().toLowerCase();
                    ButtonConfig btn = entry.getValue();
                    String bPath = path + ".ad-buttons." + key;

                    config.set(bPath + ".material", btn.material != null ? btn.material.name() : "ARROW");
                    config.set(bPath + ".model", btn.model);
                    config.set(bPath + ".offset-x", btn.ox);
                    config.set(bPath + ".offset-y", btn.oy);
                    config.set(bPath + ".offset-z", btn.oz);

                    if (btn.action != null) {
                        config.set(bPath + ".action", btn.action);
                    }
                    if (btn.zoneW > 0 && btn.zoneH > 0) {
                        config.set(bPath + ".zone-x", btn.zoneX);
                        config.set(bPath + ".zone-y", btn.zoneY);
                        config.set(bPath + ".zone-w", btn.zoneW);
                        config.set(bPath + ".zone-h", btn.zoneH);
                        config.set(bPath + ".visible", btn.visible);
                    }
                }
            }
        }
        return config.saveToString();
    }

    public void saveDisplays() {
        // Redirigir de manera unificada a la cola amortiguada de alto rendimiento
        if (Bukkit.isPrimaryThread()) {
            queueSave();
        } else {
            Bukkit.getScheduler().runTask(plugin, this::queueSave);
        }
    }

    public void loadDisplays() {
        File file = new File(plugin.getDataFolder(), "ads.yml");
        if (!file.exists()) return;

        var config = org.bukkit.configuration.file.YamlConfiguration.loadConfiguration(file);
        displays.clear();
        chunkEntityCache.clear();

        var section = config.getConfigurationSection("displays");
        if (section == null) return;

        for (String id : section.getKeys(false)) {
            String path = "displays." + id;

            Location pos1 = config.getLocation(path + ".pos1");
            Location pos2 = config.getLocation(path + ".pos2");
            if (pos1 == null || pos2 == null) continue;

            BlockFace face;
            try {
                face = BlockFace.valueOf(config.getString(path + ".facing", "NORTH"));
            } catch (Exception e) {
                face = BlockFace.NORTH;
            }

            List<String> images = config.getStringList(path + ".images");
            String interval = config.getString(path + ".interval", "5s");
            String category = config.getString(path + ".category", "default");

            ResizeMode resizeMode;
            try {
                resizeMode = ResizeMode.valueOf(config.getString(path + ".resize-mode", "SMART").toUpperCase());
            } catch (Exception e) {
                resizeMode = ResizeMode.SMART;
            }

            AdDisplay display = new AdDisplay(id, pos1, pos2, face);

            String rawCooldown = config.getString(path + ".cooldown-display");
            if (rawCooldown == null || rawCooldown.isBlank()) rawCooldown = "5m";

            long cooldownMillis = TimeParser.parse(rawCooldown);
            if (cooldownMillis <= 0) {
                cooldownMillis = 5 * 60 * 1000L;
                rawCooldown = "5m";
            }

            display.setCooldownMillis(cooldownMillis);
            display.setCooldownRaw(rawCooldown);
            display.setImages(images);
            display.setInterval(interval);
            display.setCategory(category);
            display.setResizeMode(resizeMode);
            display.setPricePerMinute(config.getDouble(path + ".price", 10.0));
            display.setBuyable(config.getBoolean(path + ".buyable", true));

            display.getButtons().clear();
            var btnSec = config.getConfigurationSection(path + ".ad-buttons");

            if (btnSec != null) {
                for (String key : btnSec.getKeys(false)) {
                    String bPath = path + ".ad-buttons." + key;
                    ButtonConfig btn = new ButtonConfig();
                    String mat = config.getString(bPath + ".material", "ARROW");

                    try {
                        btn.material = Material.valueOf(mat);
                    } catch (Exception e) {
                        btn.material = Material.ARROW;
                    }

                    btn.model = config.getInt(bPath + ".model", 1000);
                    btn.ox = config.getDouble(bPath + ".offset-x", 0);
                    btn.oy = config.getDouble(bPath + ".offset-y", 0);
                    btn.oz = config.getDouble(bPath + ".offset-z", 0);

                    btn.action = config.getString(bPath + ".action");
                    btn.zoneX = config.getInt(bPath + ".zone-x", 0);
                    btn.zoneY = config.getInt(bPath + ".zone-y", 0);
                    btn.zoneW = config.getInt(bPath + ".zone-w", 0);
                    btn.zoneH = config.getInt(bPath + ".zone-h", 0);
                    btn.visible = config.getBoolean(bPath + ".visible", true);

                    display.getButtons().put(key.toLowerCase(), btn);
                }
            }

            displays.put(id.toLowerCase(), display);
        }
    }

    public void renderAll() {
        for (AdDisplay display : displays.values()) {
            if (display.getImages() == null || display.getImages().isEmpty()) {
                continue;
            }

            int[] size = getDisplaySize(display);
            if (size == null) {
                continue;
            }

            // 🔥 Siempre existe la posibilidad de no-render:
            // si el display ya tiene renderizada exactamente esta imagen
            // con el mismo tamaño/cara, NO lo volvemos a recorrer.
            String signature =
                    buildRenderSignature(display, size[0], size[1]);

            if (signature.equals(renderedSignature.get(display.getId()))) {
                continue;
            }

            renderDisplay(display);
        }
    }

    /*
     * Devuelve el ancho/alto (en mapas 128x128) que ocupa el display.
     */
    private int[] getDisplaySize(AdDisplay display) {

        Location pos1 = display.getPos1();
        Location pos2 = display.getPos2();

        if (pos1 == null || pos2 == null) {
            return null;
        }

        int minX = Math.min(pos1.getBlockX(), pos2.getBlockX());
        int maxX = Math.max(pos1.getBlockX(), pos2.getBlockX());
        int minY = Math.min(pos1.getBlockY(), pos2.getBlockY());
        int maxY = Math.max(pos1.getBlockY(), pos2.getBlockY());
        int minZ = Math.min(pos1.getBlockZ(), pos2.getBlockZ());
        int maxZ = Math.max(pos1.getBlockZ(), pos2.getBlockZ());

        boolean wallOnX = minX != maxX;

        int width = wallOnX ? (maxX - minX) + 1 : (maxZ - minZ) + 1;
        int height = (maxY - minY) + 1;

        return new int[]{width, height};
    }

    /*
     * Firma del render actual de un display (imagen + tamaño + cara + mundo).
     */
    private String buildRenderSignature(AdDisplay display, int width, int height) {

        String worldName =
                display.getPos1() != null
                        && display.getPos1().getWorld() != null
                        ? display.getPos1().getWorld().getName()
                        : "";

        String current =
                display.getCurrentImage();

        return (current == null ? "" : current)
                + "|" + width + "x" + height
                + "|" + display.getFacing().name()
                + "|" + worldName;
    }

    public void invalidateImage(
            String imageName
    ) {

        BufferedImage image =
                imageCache.remove(imageName);

        if (image != null) {
            image.flush();
        }

        splitCache.entrySet().removeIf(entry -> {

            boolean match =
                    entry.getKey()
                            .startsWith(
                                    imageName + ":"
                            );

            if (match) {

                List<BufferedImage> parts =
                        entry.getValue();

                if (parts != null) {

                    parts.forEach(
                            BufferedImage::flush
                    );
                }
            }

            return match;
        });

        // 🔥 Liberar también MapViews/Items/Renderers ligados a esta imagen
        MapFactory.removeAllForImage(imageName);

        // Invalidar firmas para forzar un re-render la próxima vez
        for (AdDisplay display : displays.values()) {
            if (imageName.equalsIgnoreCase(display.getCurrentImage())) {
                renderedSignature.remove(display.getId());
            }
        }
    }



    public void shutdown() {

        pageIndicator.removeAll();

        clearAllFrames();

        pendingSpawns.clear();

        imageCache.values().forEach(
                BufferedImage::flush
        );

        splitCache.values().forEach(list ->
                list.forEach(
                        BufferedImage::flush
                )
        );

        imageCache.clear();

        splitCache.clear();

        chunkEntityCache.values().forEach(Map::clear);

        chunkEntityCache.clear();

        renderedSignature.clear();

        imageExecutor.shutdown();

        try {

            if (!imageExecutor.awaitTermination(
                    5,
                    java.util.concurrent.TimeUnit.SECONDS
            )) {

                imageExecutor.shutdownNow();
            }

        } catch (InterruptedException e) {

            imageExecutor.shutdownNow();

            Thread.currentThread().interrupt();
        }

        MapFactory.clearCache();

        saveDisplaysImmediately();
    }

    // =====================================================
// AGREGA ESTO
// =====================================================

    public void handleChunkLoad(Chunk chunk) {

        String key =
                chunk.getWorld().getName()
                        + ":"
                        + chunk.getX()
                        + ":"
                        + chunk.getZ();

        ConcurrentHashMap<UUID, GlowItemFrame> map =
                chunkEntityCache.computeIfAbsent(
                        key,
                        k -> new ConcurrentHashMap<>()
                );

        for (Entity entity : chunk.getEntities()) {

            if (!(entity instanceof GlowItemFrame frame)) {
                continue;
            }

            map.put(
                    frame.getUniqueId(),
                    frame
            );
        }
    }

    // =====================================================
    // 🔥 REPARACIÓN DE PÓSTERS TRAS REINICIO
    // Los renderers de los mapas NO se guardan en disco: al reiniciar
    // el servidor los pósters colocados pierden su renderer y el mapa
    // puede quedar en negro. Aquí se re-registra el renderer de cada
    // frame de póster cuando su chunk se carga.
    // =====================================================

    private static class PosterFrameTask {
        final UUID frameId;
        final int tileIndex;
        final String imageName;
        final int width;
        final int height;
        final ResizeMode mode;
        final String cacheKey;

        PosterFrameTask(UUID frameId, int tileIndex, String imageName,
                        int width, int height, ResizeMode mode, String cacheKey) {
            this.frameId = frameId;
            this.tileIndex = tileIndex;
            this.imageName = imageName;
            this.width = width;
            this.height = height;
            this.mode = mode;
            this.cacheKey = cacheKey;
        }
    }

    public void repairPosterFramesInChunk(Chunk chunk) {

        if (chunk == null) {
            return;
        }

        String chunkKey =
                chunk.getWorld().getName()
                        + ":"
                        + chunk.getX()
                        + ":"
                        + chunk.getZ();

        ConcurrentHashMap<UUID, GlowItemFrame> cache =
                chunkEntityCache.computeIfAbsent(
                        chunkKey,
                        k -> new ConcurrentHashMap<>()
                );

        List<GlowItemFrame> posterFrames = new ArrayList<>();
        Map<String, List<GlowItemFrame>> byPoster = new HashMap<>();

        for (Entity entity : chunk.getEntities()) {

            if (!(entity instanceof GlowItemFrame frame)) {
                continue;
            }

            cache.putIfAbsent(frame.getUniqueId(), frame);

            String posterId = frame.getPersistentDataContainer()
                    .get(posterIdKey, PersistentDataType.STRING);

            if (posterId == null) {
                continue;
            }

            posterFrames.add(frame);
            byPoster.computeIfAbsent(posterId, k -> new ArrayList<>()).add(frame);
        }

        if (posterFrames.isEmpty()) {
            return;
        }

        List<PosterFrameTask> tasks = new ArrayList<>();

        for (GlowItemFrame frame : posterFrames) {

            PersistentDataContainer pdc = frame.getPersistentDataContainer();

            String image = pdc.get(posterImageKey, PersistentDataType.STRING);
            Integer w = pdc.get(posterWidthKey, PersistentDataType.INTEGER);
            Integer h = pdc.get(posterHeightKey, PersistentDataType.INTEGER);
            String modeName = pdc.get(posterModeKey, PersistentDataType.STRING);

            if (image == null || w == null || h == null) {
                continue;
            }

            ResizeMode mode = ResizeMode.SMART;

            try {
                if (modeName != null) {
                    mode = ResizeMode.valueOf(modeName);
                }
            } catch (Exception ignored) {
            }

            Integer index = resolvePosterIndex(frame, w, h);

            if (index == null) {
                continue;
            }

            String cacheKey =
                    chunk.getWorld().getName() + ":" +
                            image + ":" +
                            mode.name() + ":" +
                            w + "x" + h + ":" +
                            index;

            tasks.add(
                    new PosterFrameTask(
                            frame.getUniqueId(),
                            index,
                            image,
                            w,
                            h,
                            mode,
                            cacheKey
                    )
            );
        }

        if (tasks.isEmpty()) {
            return;
        }

        CompletableFuture.supplyAsync(() -> {

            Map<UUID, BufferedImage> parts = new HashMap<>();

            for (PosterFrameTask task : tasks) {

                BufferedImage part =
                        getSplitPart(
                                task.imageName,
                                task.width,
                                task.height,
                                task.mode,
                                task.tileIndex
                        );

                if (part != null) {
                    parts.put(task.frameId, part);
                }
            }

            return parts;

        }, imageExecutor).thenAccept(imageParts -> {

            Bukkit.getScheduler().runTask(plugin, () -> {

                for (PosterFrameTask task : tasks) {

                    Entity entity = chunk.getWorld().getEntity(task.frameId);

                    if (!(entity instanceof GlowItemFrame frame)
                            || !frame.isValid()) {
                        continue;
                    }

                    BufferedImage part = imageParts.get(task.frameId);

                    if (part == null) {
                        continue;
                    }

                    attachPosterRenderer(
                            frame,
                            task.cacheKey,
                            part
                    );
                }
            });
        });
    }

    /*
     * Índice (tile) de un frame dentro de la rejilla del póster.
     * Prioriza la cacheKey guardada; para pósters antiguos intenta
     * reconstruir la posición geométricamente a partir de los frames
     * del mismo póster que haya en el chunk.
     */
    private Integer resolvePosterIndex(
            GlowItemFrame frame,
            int width,
            int height
    ) {

        String cacheKey = getPosterCacheKeyFromFrame(frame);

        if (cacheKey != null) {

            int lastColon = cacheKey.lastIndexOf(':');

            if (lastColon > 0) {

                try {

                    int index = Integer.parseInt(cacheKey.substring(lastColon + 1));

                    if (index >= 0) {
                        return index;
                    }

                } catch (NumberFormatException ignored) {
                }
            }
        }

        // Fallback geométrico (pósters colocados antes de guardar la cacheKey)
        String posterId = frame.getPersistentDataContainer()
                .get(posterIdKey, PersistentDataType.STRING);

        if (posterId == null) {
            return null;
        }

        List<GlowItemFrame> group = new ArrayList<>();

        for (ConcurrentHashMap<UUID, GlowItemFrame> map : chunkEntityCache.values()) {

            for (GlowItemFrame gf : map.values()) {

                if (gf == null || !gf.isValid()) {
                    continue;
                }

                if (posterId.equals(
                        gf.getPersistentDataContainer()
                                .get(posterIdKey, PersistentDataType.STRING))) {
                    group.add(gf);
                }
            }
        }

        return recoverIndexGeometric(frame, group, width, height);
    }

    /*
     * Reconstruye la posición (fila x columna) de un frame por geometría.
     * Orden: filas de arriba a abajo (y descendente) y, dentro de cada
     * fila, de izquierda a derecha según la cara a la que mira el frame.
     */
    private Integer recoverIndexGeometric(
            GlowItemFrame frame,
            List<GlowItemFrame> group,
            int width,
            int height
    ) {

        if (group == null || group.isEmpty()) {
            return null;
        }

        BlockFace facing = frame.getFacing();

        List<Integer> ys = group.stream()
                .map(f -> f.getLocation().getBlockY())
                .distinct()
                .sorted(Comparator.reverseOrder())
                .toList();

        int frameY = frame.getLocation().getBlockY();

        int row = ys.indexOf(frameY);

        if (row < 0) {
            return null;
        }

        Comparator<GlowItemFrame> byCol = switch (facing) {

            case NORTH -> Comparator.comparingInt(f -> -f.getLocation().getBlockX());
            case SOUTH -> Comparator.comparingInt(f -> f.getLocation().getBlockX());
            case EAST -> Comparator.comparingInt(f -> -f.getLocation().getBlockZ());
            case WEST -> Comparator.comparingInt(f -> f.getLocation().getBlockZ());
            default -> null;
        };

        if (byCol == null) {
            return null;
        }

        List<GlowItemFrame> sameRow = new ArrayList<>();

        for (GlowItemFrame f : group) {

            if (f.getLocation().getBlockY() == frameY) {
                sameRow.add(f);
            }
        }

        sameRow.sort(byCol);

        int col = -1;

        for (int i = 0; i < sameRow.size(); i++) {

            if (sameRow.get(i).getUniqueId().equals(frame.getUniqueId())) {
                col = i;
                break;
            }
        }

        if (col < 0) {
            return null;
        }

        int index = (row * width) + col;

        if (index >= width * height) {
            return null;
        }

        return index;
    }

    /*
     * Obtiene el tile (BufferedImage 128x128) de una imagen ya dividida,
     * cargándolo desde caché si no estuviera preparado.
     */
    private BufferedImage getSplitPart(
            String imageName,
            int width,
            int height,
            ResizeMode mode,
            int index
    ) {

        if (imageName == null) {
            return null;
        }

        String splitKey =
                imageName + ":" +
                        width + "x" + height + ":" +
                        mode.name();

        List<BufferedImage> parts = splitCache.get(splitKey);

        if (parts == null) {

            BufferedImage original = loadImageCached(imageName);

            if (original == null) {
                return null;
            }

            parts = getSplitCached(
                    splitKey,
                    original,
                    width,
                    height,
                    mode
            );
        }

        if (index < 0 || index >= parts.size()) {
            return null;
        }

        return parts.get(index);
    }

    /*
     * Re-registra el renderer del mapa de un frame (conservando el id
     * del MapView) para que el póster vuelva a pintarse tras un reinicio.
     */
    private void attachPosterRenderer(
            GlowItemFrame frame,
            String cacheKey,
            BufferedImage part
    ) {

        ItemStack map = frame.getItem();

        if (map == null || map.getType() != Material.FILLED_MAP) {

            frame.setItem(
                    MapFactory.createMap(frame.getWorld(), part, cacheKey),
                    false
            );

            return;
        }

        ItemMeta meta = map.getItemMeta();

        if (meta instanceof MapMeta mm && mm.hasMapView()) {

            MapView view = mm.getMapView();

            view.getRenderers().clear();

            view.addRenderer(
                    MapFactory.getRenderer(cacheKey, part)
            );

            frame.setItem(map, false);
        }
    }

    public void clearAllFrames() {
        for (AdDisplay display : displays.values()) {
            clearFrames(display);
            clearButtons(display);
        }
        chunkEntityCache.clear();
    }


    public void removeDisplay(String id) {

        AdDisplay display =
                getDisplay(id);

        if (display != null) {

            pageIndicator.remove(display.getId());

            clearFrames(display);

            clearButtons(display);

            pendingSpawns.removeIf(
                    key -> key.startsWith(
                            display.getId() + ":"
                    )
            );

            String currentImage =
                    display.getCurrentImage();

            if (currentImage != null) {

                BufferedImage original =
                        imageCache.remove(
                                currentImage
                        );

                if (original != null) {
                    original.flush();
                }

                splitCache.entrySet().removeIf(entry -> {

                    boolean match =
                            entry.getKey()
                                    .startsWith(
                                            currentImage + ":"
                                    );

                    if (match) {

                        List<BufferedImage> parts =
                                entry.getValue();

                        if (parts != null) {

                            parts.forEach(
                                    BufferedImage::flush
                            );
                        }
                    }

                    return match;
                });

                MapFactory.removeAllForImage(currentImage);
            }

            renderedSignature.remove(display.getId());
        }

        displays.remove(id.toLowerCase());

        queueSave();
    }


// =====================================================
// REEMPLAZA reload()
// =====================================================

    public void reload() {

        clearAllFrames();

        pendingSpawns.clear();

        imageCache.values()
                .forEach(BufferedImage::flush);

        splitCache.values()
                .forEach(list ->
                        list.forEach(
                                BufferedImage::flush
                        )
                );

        imageCache.clear();

        splitCache.clear();

        chunkEntityCache.clear();

        renderedSignature.clear();

        MapFactory.clearCache();

        loadDisplays();

        Bukkit.getScheduler().runTaskLater(
                plugin,
                this::renderAll,
                20L
        );
    }

    // =====================================================
    // GETTERS & SETTERS
    // =====================================================

    public void register(AdDisplay display) {
        displays.put(display.getId().toLowerCase(), display);
        queueSave(); // 🔥 Optimizado
    }


    private void cacheEntity(
            String chunkKey,
            GlowItemFrame frame
    ) {

        chunkEntityCache
                .computeIfAbsent(
                        chunkKey,
                        k -> new ConcurrentHashMap<>()
                )
                .put(frame.getUniqueId(), frame);
    }

    private void uncacheEntity(
            String chunkKey,
            UUID uuid
    ) {

        Map<UUID, GlowItemFrame> map =
                chunkEntityCache.get(chunkKey);

        if (map != null) {

            map.remove(uuid);

            if (map.isEmpty()) {
                chunkEntityCache.remove(chunkKey);
            }
        }
    }

    private Entity findEntityByUUID(
            String chunkKey,
            UUID uuid
    ) {

        Map<UUID, GlowItemFrame> map =
                chunkEntityCache.get(chunkKey);

        if (map == null) {
            return null;
        }

        GlowItemFrame frame = map.get(uuid);

        if (frame == null || !frame.isValid()) {
            return null;
        }

        return frame;
    }

    public AdDisplay getDisplay(String id) {
        return displays.get(id.toLowerCase());
    }

    public Collection<AdDisplay> getDisplays() {
        return displays.values();
    }

    public NamespacedKey getAdButtonKey() {
        return adButtonKey;
    }

    public Set<String> getCategories() {
        return categories;
    }

    public void addCategory(String category) {
        categories.add(category.toLowerCase());
    }

    public String getCategoryPermission(String category) {
        return "qsutils.ads.category." + category.toLowerCase();
    }

    public List<String> getCategories(Player player) {
        return displays.values().stream()
                .map(AdDisplay::getCategory)
                .filter(Objects::nonNull)
                .map(String::toLowerCase)
                .distinct()
                .filter(cat -> {
                    String perm = categoryPermissions.get(cat);
                    if (perm == null) return true;
                    return player.hasPermission(perm);
                })
                .sorted()
                .toList();
    }

    public void setChatInput(Player player, String type) {
        chatInput.put(player.getUniqueId(), type);
    }

    public void clearChatInput(Player player) {
        this.chatInput.remove(player.getUniqueId());
    }

    public String getChatInput(Player player) {
        return chatInput.get(player.getUniqueId());
    }
}