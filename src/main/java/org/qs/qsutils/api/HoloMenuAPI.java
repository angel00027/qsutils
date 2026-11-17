package org.qs.qsutils.api;

import org.bukkit.Bukkit;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.plugin.Plugin;
import org.qs.qsutils.Qsutils;
import org.qs.qsutils.holomenu.HoloMenu;
import org.qs.qsutils.holomenu.HoloMenuManager;
import org.qs.qsutils.holomenu.integration.HoloIntegration;

import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.Collection;
import java.util.List;

/**
 * Punto de entrada para addons de los menús 3D de qsutils.
 *
 * <pre>
 * // plugin.yml del addon:  depend: [qsutils]   (o softdepend)
 * HoloMenuAPI.registerIntegration(this, new MiIntegracion());
 * HoloMenuAPI.registerMenu(this, "mi_menu", seccionYaml);
 * HoloMenuAPI.open(player, "mi_menu");
 * </pre>
 *
 * Todo se debe llamar desde el hilo principal del servidor.
 * Lo registrado sobrevive a /holomenu reload y se borra solo cuando el addon se desactiva.
 */
public final class HoloMenuAPI {

    private HoloMenuAPI() {
    }

    /** true si qsutils está activo y los menús 3D cargados. */
    public static boolean isAvailable() {
        Plugin p = Bukkit.getPluginManager().getPlugin("qsutils");
        return p instanceof Qsutils q && q.isEnabled() && q.getHoloMenuManager() != null;
    }

    /** Acceso directo al gestor (para cosas avanzadas o para extender BaseIntegration). */
    public static HoloMenuManager manager() {
        Plugin p = Bukkit.getPluginManager().getPlugin("qsutils");
        if (!(p instanceof Qsutils q) || q.getHoloMenuManager() == null) {
            throw new IllegalStateException("qsutils (menús 3D) no está cargado");
        }
        return q.getHoloMenuManager();
    }

    // ---------------- integraciones ----------------

    public static void registerIntegration(Plugin owner, HoloIntegration integration) {
        manager().registerIntegration(owner, integration);
    }

    public static boolean unregisterIntegration(String id) {
        return manager().unregisterIntegration(id);
    }

    public static Collection<String> getIntegrationIds() {
        return manager().getIntegrationIds();
    }

    // ---------------- menús ----------------

    /** Registra un menú con el mismo formato que holomenus.yml (title, theme, buttons...). */
    public static void registerMenu(Plugin owner, String id, ConfigurationSection section) {
        manager().registerMenu(owner, id, section);
    }

    /**
     * Registra todos los menús de un .yml que va dentro del jar del addon
     * (formato "menus: { id: {...} }" o directamente "id: {...}").
     * @return cuántos menús se registraron
     */
    public static int registerMenusFromResource(Plugin owner, String resourcePath) {
        InputStream in = owner.getResource(resourcePath);
        if (in == null) throw new IllegalArgumentException("No existe el recurso " + resourcePath);
        YamlConfiguration y = YamlConfiguration.loadConfiguration(new InputStreamReader(in, StandardCharsets.UTF_8));
        ConfigurationSection root = y.isConfigurationSection("menus") ? y.getConfigurationSection("menus") : y;
        int n = 0;
        for (String id : root.getKeys(false)) {
            ConfigurationSection s = root.getConfigurationSection(id);
            if (s == null) continue;
            registerMenu(owner, id, s);
            n++;
        }
        return n;
    }

    public static boolean unregisterMenu(String id) {
        return manager().unregisterMenu(id);
    }

    public static HoloMenu getMenu(String id) {
        return manager().getMenu(id);
    }

    public static Collection<String> getMenuIds() {
        return manager().getMenuIds();
    }

    /** Lee un menú suelto desde una sección YAML sin registrarlo (útil en HoloIntegration#menu). */
    public static HoloMenu parseMenu(String id, ConfigurationSection section) {
        return manager().parseMenu(id, section);
    }

    // ---------------- jugadores ----------------

    /** Abre un menú ("principal") o un panel generado ("kit:vip"). Java = 3D, Bedrock = formulario. */
    public static boolean open(Player player, String menuId) {
        return manager().open(player, menuId);
    }

    public static void close(Player player) {
        manager().close(player, true);
    }

    public static boolean hasOpen(Player player) {
        return manager().hasSession(player);
    }

    /** Id del menú 3D abierto (solo Java), o null. */
    public static String getOpenMenuId(Player player) {
        return manager().getOpenMenuId(player);
    }

    /** Vuelve a pedir el aspecto de los botones "live" del menú abierto (tras cambiar algo). */
    public static void refresh(Player player) {
        manager().refreshLive(player);
    }

    /** Ejecuta acciones de menú: "[open] x", "[close]", "[kit-claim] vip", "[console] ...". */
    public static void runActions(Player player, List<String> actions) {
        manager().runActions(player, actions);
    }
}
