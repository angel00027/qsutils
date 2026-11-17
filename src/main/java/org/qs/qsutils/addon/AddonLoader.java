package org.qs.qsutils.addon;

import org.bukkit.Bukkit;
import org.bukkit.plugin.Plugin;
import org.bukkit.plugin.PluginDescriptionFile;
import org.bukkit.plugin.PluginManager;
import org.bukkit.plugin.java.JavaPlugin;

import java.io.File;
import java.io.InputStream;
import java.lang.reflect.Field;
import java.util.*;
import java.util.jar.JarEntry;
import java.util.jar.JarFile;
import java.util.logging.Level;

/**
 * Carga addons desde {@code plugins/qsutils/addons/*.jar}.
 * <p>
 * Un addon es un plugin normal de Bukkit/Paper (con su {@code plugin.yml}) que, en vez de ir en
 * {@code plugins/}, va dentro de la carpeta de qsutils. qsutils lo carga y lo activa al arrancar
 * (Paper llama a su {@code onLoad()} y {@code onEnable()}) y lo apaga antes de apagarse él.
 * Su carpeta de datos (config, etc.) queda en {@code plugins/qsutils/addons/<Nombre>/}.
 */
public final class AddonLoader {

    private final JavaPlugin plugin;
    private final File folder;
    private final List<Plugin> loaded = new ArrayList<>();

    public AddonLoader(JavaPlugin plugin) {
        this.plugin = plugin;
        this.folder = new File(plugin.getDataFolder(), "addons");
    }

    public File folder() {
        return folder;
    }

    public List<Plugin> loaded() {
        return Collections.unmodifiableList(loaded);
    }

    public void loadAll() {
        if (!folder.exists() && !folder.mkdirs()) return;
        File[] jars = folder.listFiles((d, n) -> n.toLowerCase(Locale.ROOT).endsWith(".jar"));
        if (jars == null || jars.length == 0) return;
        Arrays.sort(jars, Comparator.comparing(File::getName, String.CASE_INSENSITIVE_ORDER));

        PluginManager pm = Bukkit.getPluginManager();
        for (File jar : jars) {
            String name = jar.getName();
            try {
                PluginDescriptionFile desc = describe(jar);
                if (desc == null) {
                    plugin.getLogger().warning("[Addons] " + name + " no tiene plugin.yml; se ignora");
                    continue;
                }
                name = desc.getName();
                if (pm.getPlugin(desc.getName()) != null) {
                    plugin.getLogger().warning("[Addons] " + desc.getName()
                            + " ya está cargado (¿también está en plugins/?). Se ignora la copia de addons/");
                    continue;
                }
                Plugin p = pm.loadPlugin(jar);   // Paper llama a onLoad()
                if (p == null) {
                    plugin.getLogger().warning("[Addons] No se pudo cargar " + jar.getName());
                    continue;
                }
                moveDataFolder(p);
                pm.enablePlugin(p);
                if (p.isEnabled()) {
                    loaded.add(p);
                    plugin.getLogger().info("[Addons] Activado " + p.getName() + " v" + desc.getVersion());
                } else {
                    plugin.getLogger().warning("[Addons] " + p.getName() + " no se pudo activar (mira el log)");
                }
            } catch (Throwable t) {
                plugin.getLogger().log(Level.WARNING, "[Addons] Error cargando " + name + ": " + t.getMessage(), t);
            }
        }
        if (!loaded.isEmpty() && !Bukkit.getOnlinePlayers().isEmpty()) syncCommands();
    }

    public void disableAll() {
        PluginManager pm = Bukkit.getPluginManager();
        for (int i = loaded.size() - 1; i >= 0; i--) {
            Plugin p = loaded.get(i);
            try {
                if (p.isEnabled()) pm.disablePlugin(p);
            } catch (Throwable t) {
                plugin.getLogger().warning("[Addons] Error apagando " + p.getName() + ": " + t);
            }
        }
        loaded.clear();
    }

    private static PluginDescriptionFile describe(File jar) throws Exception {
        try (JarFile jf = new JarFile(jar)) {
            JarEntry e = jf.getJarEntry("plugin.yml");
            if (e == null) return null;
            try (InputStream in = jf.getInputStream(e)) {
                return new PluginDescriptionFile(in);
            }
        }
    }

    /** Paper pone los datos en plugins/<Nombre>; los movemos a plugins/qsutils/addons/<Nombre>. */
    private void moveDataFolder(Plugin p) {
        if (!(p instanceof JavaPlugin jp)) return;
        File legacy = jp.getDataFolder();
        File target = new File(folder, p.getName());
        // Si el admin ya tenía datos en plugins/<Nombre>, se respetan
        if (legacy.isDirectory() && !legacy.getAbsoluteFile().getParentFile().equals(folder.getAbsoluteFile())) {
            String[] content = legacy.list();
            if (content != null && content.length > 0) return;
        }
        try {
            Field df = JavaPlugin.class.getDeclaredField("dataFolder");
            Field cf = JavaPlugin.class.getDeclaredField("configFile");
            df.setAccessible(true);
            cf.setAccessible(true);
            df.set(jp, target);
            cf.set(jp, new File(target, "config.yml"));
        } catch (Throwable t) {
            plugin.getLogger().fine("[Addons] No se pudo mover la carpeta de " + p.getName() + ": " + t);
        }
    }

    /** Envía los comandos nuevos a los jugadores conectados (solo importa si se cargan con el servidor ya en marcha). */
    private void syncCommands() {
        try {
            Bukkit.getServer().getClass().getMethod("syncCommands").invoke(Bukkit.getServer());
        } catch (Throwable ignored) { }
    }
}
