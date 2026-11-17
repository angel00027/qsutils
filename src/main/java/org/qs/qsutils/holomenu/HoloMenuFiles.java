package org.qs.qsutils.holomenu;

import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.configuration.file.YamlConfiguration;

import java.io.File;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.logging.Logger;

/**
 * Menús repartidos en archivos: plugins/qsutils/holomenus/**.yml
 *
 * Cada archivo puede llevar uno o varios menús, de dos formas:
 *   mi_menu:            |   menus:
 *     title: ...        |     mi_menu:
 *     buttons: ...      |       title: ...
 *
 * Se añaden a los "menus:" de holomenus.yml (que sigue valiendo para ajustes, temas e
 * integraciones). Si un menú está en los dos sitios, gana el de la carpeta.
 */
public final class HoloMenuFiles {

    public static final String FOLDER = "holomenus";

    private HoloMenuFiles() {
    }

    /** @return cuántos menús se han leído de la carpeta */
    public static int merge(FileConfiguration cfg, File dataFolder, Logger log) {
        File dir = new File(dataFolder, FOLDER);
        if (!dir.isDirectory()) return 0;
        List<File> files = new ArrayList<>();
        collect(dir, files);
        int count = 0;
        for (File f : files) {
            YamlConfiguration y = new YamlConfiguration();
            try {
                y.load(f);
            } catch (Exception e) {
                if (log != null) log.warning("Menú 3D no cargado, " + FOLDER + "/" + dir.toPath().relativize(f.toPath())
                        + " tiene un error de YAML: " + e.getMessage());
                continue;
            }
            ConfigurationSection root = y.isConfigurationSection("menus") ? y.getConfigurationSection("menus") : y;
            for (String id : root.getKeys(false)) {
                ConfigurationSection menu = root.getConfigurationSection(id);
                if (menu == null) continue;
                String path = "menus." + id;
                if (cfg.isConfigurationSection(path) && log != null) {
                    log.warning("El menú 3D '" + id + "' está repetido: se usa el de " + FOLDER + "/"
                            + dir.toPath().relativize(f.toPath()));
                }
                cfg.set(path, null);
                cfg.createSection(path, deep(menu));
                count++;
            }
        }
        return count;
    }

    private static void collect(File dir, List<File> out) {
        File[] list = dir.listFiles();
        if (list == null) return;
        Arrays.sort(list);
        for (File f : list) {
            if (f.isDirectory()) collect(f, out);
            else if (f.getName().toLowerCase().endsWith(".yml")) out.add(f);
        }
    }

    private static Map<String, Object> deep(ConfigurationSection s) {
        Map<String, Object> m = new LinkedHashMap<>();
        for (String k : s.getKeys(false)) {
            Object v = s.get(k);
            m.put(k, v instanceof ConfigurationSection cs ? deep(cs) : v);
        }
        return m;
    }
}
