package org.qs.qsutils.ads;

import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.qs.qsutils.Qsutils;

import java.io.File;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;

/*
 * Guarda la configuración por imagen de póster (nombre, descripción,
 * tamaño por defecto y modo de ajuste) en el archivo poster-images.yml.
 * Es el backend del editor de imágenes (/ads images), separado del
 * editor de displays (/ads editor).
 */
public class PosterImageManager {

    private final Qsutils plugin;
    private final File dataFile;
    private final YamlConfiguration snap = new YamlConfiguration();
    private final Map<String, ImageMeta> metas = new ConcurrentHashMap<>();

    public PosterImageManager(Qsutils plugin) {
        this.plugin = plugin;
        this.dataFile = new File(plugin.getDataFolder(), "poster-images.yml");
    }

    public static class ImageMeta {
        public String name;
        public List<String> description;
        public Integer width;
        public Integer height;
        public String mode;
    }

    // =====================================================
    // CARGA / GUARDADO
    // =====================================================
    public void load() {

        metas.clear();

        if (!dataFile.exists()) return;

        try {

            YamlConfiguration config = YamlConfiguration.loadConfiguration(dataFile);

            ConfigurationSection sec = config.getConfigurationSection("images");

            if (sec == null) return;

            for (String key : sec.getKeys(false)) {

                ImageMeta meta = new ImageMeta();

                meta.name = sec.getString(key + ".name");

                List<String> desc = sec.getStringList(key + ".description");

                if (desc != null && !desc.isEmpty()) {
                    meta.description = desc;
                }

                String sizeRaw = sec.getString(key + ".size");

                if (sizeRaw != null) {

                    int[] size = AdManager.parseSize(sizeRaw);

                    if (size != null) {
                        meta.width = size[0];
                        meta.height = size[1];
                    }
                }

                meta.mode = sec.getString(key + ".resize-mode");

                metas.put(normalize(key), meta);
            }

        } catch (Exception e) {

            plugin.getLogger().severe(
                    "No se pudo cargar poster-images.yml: " + e.getMessage()
            );
        }
    }

    public void save() {

        try {

            snap.set("images", null);

            for (Map.Entry<String, ImageMeta> entry : metas.entrySet()) {

                String path = "images." + entry.getKey();
                ImageMeta m = entry.getValue();

                if (m == null) {
                    continue;
                }

                if (m.name != null && !m.name.isBlank()) {
                    snap.set(path + ".name", m.name);
                } else {
                    snap.set(path + ".name", null);
                }

                if (m.description != null && !m.description.isEmpty()) {
                    snap.set(path + ".description", m.description);
                } else {
                    snap.set(path + ".description", null);
                }

                if (m.width != null && m.height != null) {
                    snap.set(path + ".size", m.width + "x" + m.height);
                } else {
                    snap.set(path + ".size", null);
                }

                if (m.mode != null) {
                    snap.set(path + ".resize-mode", m.mode);
                } else {
                    snap.set(path + ".resize-mode", null);
                }

                if (m.name == null
                        && (m.description == null || m.description.isEmpty())
                        && m.width == null
                        && m.mode == null) {
                    snap.set("images." + entry.getKey(), null);
                }
            }

            File parent = dataFile.getParentFile();

            if (parent != null && !parent.exists()) {
                parent.mkdirs();
            }

            snap.save(dataFile);

        } catch (Exception e) {

            plugin.getLogger().severe(
                    "No se pudo guardar poster-images.yml: " + e.getMessage()
            );
        }
    }

    // =====================================================
    // LECTURA / ESCRITURA DE METADATOS
    // =====================================================
    private String normalize(String fileName) {
        return fileName.toLowerCase(Locale.ROOT);
    }

    public ImageMeta getMeta(String imageName) {

        if (imageName == null) return null;

        return metas.get(normalize(imageName));
    }

    private ImageMeta getOrCreate(String imageName) {

        return metas.computeIfAbsent(
                normalize(imageName),
                k -> new ImageMeta()
        );
    }

    public String getName(String imageName) {

        ImageMeta meta = getMeta(imageName);

        return meta != null ? meta.name : null;
    }

    public List<String> getDescription(String imageName) {

        ImageMeta meta = getMeta(imageName);

        return meta != null ? meta.description : null;
    }

    /*
     * Tamaño por defecto guardado, o null si no está configurado.
     */
    public int[] getStoredSize(String imageName) {

        ImageMeta meta = getMeta(imageName);

        if (meta != null && meta.width != null && meta.height != null) {
            return new int[]{meta.width, meta.height};
        }

        return null;
    }

    /*
     * Tamaño por defecto guardado, o el de config.yml (ad-items.default-size).
     */
    public int[] getDefaultSize(String imageName) {

        int[] stored = getStoredSize(imageName);

        if (stored != null) return stored;

        int[] fallback = AdManager.parseSize(
                plugin.getConfig().getString("ad-items.default-size", "2x2")
        );

        return fallback != null ? fallback : new int[]{1, 1};
    }

    public ResizeMode getMode(String imageName) {

        ImageMeta meta = getMeta(imageName);

        if (meta == null || meta.mode == null) return null;

        try {
            return ResizeMode.valueOf(meta.mode);
        } catch (Exception ignored) {
            return null;
        }
    }

    public void setName(String imageName, String name) {

        getOrCreate(imageName).name = name;
    }

    public void setDescription(String imageName, List<String> lines) {

        getOrCreate(imageName).description = lines;
    }

    public void setSize(String imageName, int width, int height) {

        ImageMeta meta = getOrCreate(imageName);

        meta.width = width;
        meta.height = height;
    }

    public void setMode(String imageName, ResizeMode mode) {

        getOrCreate(imageName).mode = mode.name();
    }

    public void resetMeta(String imageName) {

        metas.remove(normalize(imageName));
        save();
    }

    /*
     * Borra el archivo de imagen y su configuración.
     */
    public boolean removeImage(String imageName) {

        metas.remove(normalize(imageName));

        boolean deleted = false;

        try {

            File f = new File(getImagesFolder(), imageName);

            if (f.exists()) {
                deleted = f.delete();
            }

        } catch (Exception ignored) {
        }

        save();

        return deleted;
    }

    // =====================================================
    // ARCHIVOS DE IMAGEN
    // =====================================================
    public File getImagesFolder() {
        return new File(plugin.getDataFolder(), "images");
    }

    public boolean isImageFile(String name) {

        if (name == null) return false;

        String lower = name.toLowerCase(Locale.ROOT);

        return lower.endsWith(".png")
                || lower.endsWith(".jpg")
                || lower.endsWith(".jpeg")
                || lower.endsWith(".webp");
    }

    public List<String> getImageFiles() {

        List<String> files = new ArrayList<>();

        File folder = getImagesFolder();

        if (folder.exists()) {

            File[] list = folder.listFiles();

            if (list != null) {

                for (File f : list) {

                    if (f.isFile() && isImageFile(f.getName())) {
                        files.add(f.getName());
                    }
                }
            }
        }

        files.sort(String.CASE_INSENSITIVE_ORDER);

        return files;
    }

    /*
     * Busca un archivo por nombre (sin diferenciar mayúsculas).
     * Devuelve el nombre real del archivo o null.
     */
    public String findExistingFile(String input) {

        if (input == null) return null;

        String lower = input.toLowerCase(Locale.ROOT);

        for (String file : getImageFiles()) {

            if (file.toLowerCase(Locale.ROOT).equals(lower)) {
                return file;
            }
        }

        return null;
    }

    /*
     * Descarga una URL dentro de la carpeta images/ y devuelve el nombre
     * generado del archivo, o null si falla.
     */
    public CompletableFuture<String> downloadUrl(String url) {

        return CompletableFuture.supplyAsync(() -> {

            try {

                String ext = ".png";

                String fileName = url.substring(url.lastIndexOf('/') + 1);

                int query = fileName.indexOf('?');

                if (query >= 0) {
                    fileName = fileName.substring(0, query);
                }

                String lower = fileName.toLowerCase(Locale.ROOT);

                if (lower.endsWith(".jpg") || lower.endsWith(".jpeg")) {
                    ext = ".jpg";
                }

                String generated = "ad_" + UUID.randomUUID() + ext;

                File folder = getImagesFolder();

                if (!folder.exists()) {
                    folder.mkdirs();
                }

                java.net.URL u = new java.net.URL(url);

                try (java.io.InputStream in = u.openStream()) {
                    java.nio.file.Files.copy(
                            in,
                            new File(folder, generated).toPath(),
                            java.nio.file.StandardCopyOption.REPLACE_EXISTING
                    );
                }

                return generated;

            } catch (Exception e) {
                return null;
            }
        });
    }
}