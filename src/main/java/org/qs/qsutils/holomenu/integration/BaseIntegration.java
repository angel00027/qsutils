package org.qs.qsutils.holomenu.integration;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextDecoration;
import org.bukkit.Material;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.inventory.ItemFlag;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.qs.qsutils.holomenu.HoloMenu;
import org.qs.qsutils.holomenu.HoloMenuManager;

import java.util.Map;

/**
 * Utilidades comunes de las integraciones (textos con {placeholders}, paneles desde plantilla,
 * glow, tiempos, dinero...). Los addons pueden extenderla:
 * <pre>
 * public class MiIntegracion extends BaseIntegration {
 *     public MiIntegracion() { super(HoloMenuAPI.manager()); }
 *     ...
 * }
 * </pre>
 * {@link #cfg} es la sección {@code integrations.<id>} de holomenus.yml y se actualiza sola en cada reload.
 */
public abstract class BaseIntegration implements HoloIntegration {

    protected final HoloMenuManager manager;
    protected ConfigurationSection cfg;

    protected BaseIntegration(HoloMenuManager manager, ConfigurationSection cfg) {
        this.manager = manager;
        this.cfg = cfg == null ? new YamlConfiguration() : cfg;
    }

    /** Para addons: la sección de la config llega después con {@link #reload}. */
    protected BaseIntegration(HoloMenuManager manager) {
        this(manager, null);
    }

    @Override
    public void reload(ConfigurationSection config) {
        if (config != null) this.cfg = config;
    }

    /** Texto de la config con {placeholders}. */
    protected String text(String path, String def, Map<String, String> ph) {
        String s = cfg.getString(path, def);
        if (s == null) return null;
        for (Map.Entry<String, String> e : ph.entrySet()) {
            s = s.replace("{" + e.getKey() + "}", e.getValue() == null ? "" : e.getValue());
        }
        return s;
    }

    /** Panel generado a partir de "integrations.<id>.<path>" (con valores por defecto). */
    protected HoloMenu template(String path, String id, Map<String, String> ph, Map<String, Object> defaults) {
        ConfigurationSection sec = cfg.getConfigurationSection(path);
        YamlConfiguration y = new YamlConfiguration();
        defaults.forEach(y::set);
        if (sec != null) {
            for (String k : sec.getKeys(true)) {
                if (!sec.isConfigurationSection(k)) y.set(k, sec.get(k));
            }
        }
        for (String k : new String[]{"title", "subtitle", "hint"}) {
            String v = y.getString(k);
            if (v == null) continue;
            for (Map.Entry<String, String> e : ph.entrySet()) v = v.replace("{" + e.getKey() + "}", e.getValue());
            y.set(k, v);
        }
        return manager.parseMenu(id, y);
    }

    protected static HoloMenu.Button button(String id, String live, String... actions) {
        HoloMenu.Button b = new HoloMenu.Button();
        b.id = id;
        b.name = id;
        b.live = live;
        b.actions = new java.util.ArrayList<>(java.util.List.of(actions));
        return b;
    }

    protected static ItemStack glow(ItemStack item) {
        if (item == null) return null;
        ItemMeta meta = item.getItemMeta();
        if (meta == null) return item;
        meta.addEnchant(Enchantment.UNBREAKING, 1, true);
        meta.addItemFlags(ItemFlag.HIDE_ENCHANTS);
        item.setItemMeta(meta);
        return item;
    }

    protected static Material material(String name, Material def) {
        if (name == null) return def;
        Material m = Material.matchMaterial(name.trim());
        return m == null || !m.isItem() ? def : m;
    }

    /** Nombre del item tal y como se ve en el juego (nombre propio o traducido). */
    protected static Component itemName(ItemStack item) {
        ItemMeta meta = item.getItemMeta();
        if (meta != null && meta.hasDisplayName()) {
            Component dn = meta.displayName();
            if (dn != null) return dn.decoration(TextDecoration.ITALIC, TextDecoration.State.NOT_SET);
        }
        return Component.translatable(item.translationKey()).color(NamedTextColor.WHITE);
    }

    /** 3725 -> "1h 2m", 75 -> "1m 15s". */
    protected static String time(long seconds) {
        if (seconds <= 0) return "0s";
        long d = seconds / 86400, h = (seconds % 86400) / 3600, m = (seconds % 3600) / 60, s = seconds % 60;
        if (d > 0) return d + "d " + h + "h";
        if (h > 0) return h + "h " + m + "m";
        if (m > 0) return m + "m " + s + "s";
        return s + "s";
    }

    protected static String money(double v) {
        if (v == Math.floor(v) && Math.abs(v) < 1e12) return String.valueOf((long) v);
        return String.format(java.util.Locale.ROOT, "%.2f", v);
    }

    protected static ItemStack withModel(Material mat, int customModelData) {
        ItemStack it = new ItemStack(mat == null || !mat.isItem() || mat.isAir() ? Material.PAPER : mat);
        if (customModelData > 0) {
            ItemMeta meta = it.getItemMeta();
            if (meta != null) {
                meta.setCustomModelData(customModelData);
                it.setItemMeta(meta);
            }
        }
        return it;
    }

    protected static String pretty(String id) {
        if (id == null || id.isEmpty()) return "";
        String n = id.replace('_', ' ').replace('-', ' ');
        return Character.toUpperCase(n.charAt(0)) + n.substring(1);
    }
}
