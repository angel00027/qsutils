package org.qs.qsutils.nameplate;

import net.kyori.adventure.bossbar.BossBar;
import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.NamespacedKey;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.scheduler.BukkitTask;
import org.qs.qsutils.holomenu.HoloText;

import java.io.File;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.*;

/**
 * Bossbars personalizadas (bossbars.yml): textos que van rotando, con placeholders,
 * progreso fijo o por placeholder y, opcionalmente, una placa de imagen detrás del texto.
 */
public class BossbarManager implements Listener {

    private final JavaPlugin plugin;
    private final NamespacedKey hiddenKey;
    private final List<BarDef> defs = new ArrayList<>();
    private final Map<UUID, Map<String, BarState>> states = new HashMap<>();
    private FileConfiguration cfg;
    private BukkitTask task;
    private int interval;

    record Line(int duration, String text) {
    }

    record Element(String text, String permission) {
    }

    record BarDef(String id, BossBar.Color color, BossBar.Overlay overlay, String progress,
                  String permission, Set<String> worlds, String style, List<Line> lines,
                  List<Element> elements, String boxStyle, int gap, String bedrockSeparator) {
    }

    static final class BarState {
        final BossBar bar;
        int index;
        int left;
        String lastTitle;

        BarState(BossBar bar) {
            this.bar = bar;
        }
    }

    public BossbarManager(JavaPlugin plugin) {
        this.plugin = plugin;
        this.hiddenKey = new NamespacedKey(plugin, "bossbars_hidden");
    }

    public void load() {
        File f = new File(plugin.getDataFolder(), "bossbars.yml");
        if (!f.exists()) plugin.saveResource("bossbars.yml", false);
        cfg = YamlConfiguration.loadConfiguration(f);
        var def = plugin.getResource("bossbars.yml");
        if (def != null) cfg.setDefaults(YamlConfiguration.loadConfiguration(new InputStreamReader(def, StandardCharsets.UTF_8)));

        hideAll();
        if (task != null) task.cancel();
        task = null;
        defs.clear();
        if (!cfg.getBoolean("activado", true)) return;

        interval = Math.max(1, cfg.getInt("intervalo-ticks", 10));
        Map<String, String> names = new HashMap<>();
        ConfigurationSection wn = cfg.getConfigurationSection("nombres-mundos");
        if (wn != null) for (String k : wn.getKeys(false)) names.put(k.toLowerCase(Locale.ROOT), wn.getString(k, k));
        HudText.worldNames = names;
        ConfigurationSection bars = cfg.getConfigurationSection("bossbars");
        if (bars != null) {
            for (String id : bars.getKeys(false)) {
                ConfigurationSection s = bars.getConfigurationSection(id);
                if (s == null) continue;
                List<Line> lines = new ArrayList<>();
                for (Map<?, ?> m : s.getMapList("textos")) {
                    Object d = m.get("duracion");
                    Object t = m.get("texto");
                    lines.add(new Line(d instanceof Number n ? n.intValue() : 100, t == null ? "" : t.toString()));
                }
                if (lines.isEmpty() && s.isString("texto")) lines.add(new Line(-1, s.getString("texto")));
                List<Element> elements = new ArrayList<>();
                for (Object o : s.getList("elementos", List.of())) {
                    if (o instanceof Map<?, ?> m) {
                        Object t = m.get("texto");
                        Object perm = m.get("permiso");
                        if (t != null) elements.add(new Element(t.toString(), perm == null ? "" : perm.toString()));
                    } else if (o != null) elements.add(new Element(o.toString(), ""));
                }
                if (lines.isEmpty() && elements.isEmpty()) continue;
                if (lines.isEmpty()) lines.add(new Line(-1, ""));
                Set<String> worlds = new HashSet<>();
                for (String w : s.getStringList("mundos")) worlds.add(w.toLowerCase(Locale.ROOT));
                defs.add(new BarDef(id,
                        enumOr(BossBar.Color.class, s.getString("color"), BossBar.Color.YELLOW),
                        overlay(s.getString("estilo-barra", "PROGRESS")),
                        s.getString("progreso", "1"),
                        s.getString("permiso", ""),
                        worlds,
                        s.getString("placa", ""),
                        lines, elements,
                        s.getString("estilo-cajas", "hud"),
                        s.getInt("separacion", 4),
                        s.getString("separador-bedrock", " &8| ")));
            }
        }
        task = Bukkit.getScheduler().runTaskTimer(plugin, this::tick, 20L, interval);
        plugin.getLogger().info("[Bossbars] " + defs.size() + " bossbars cargadas");
    }

    public FileConfiguration config() {
        return cfg;
    }

    /** Color de bossbar que se vuelve transparente en el pack ("" = ninguno). */
    public static String invisibleColor(org.bukkit.configuration.Configuration c) {
        if (c == null) return "";
        if (c.isSet("pack.barra-invisible")) {
            String v = c.getString("pack.barra-invisible", "");
            return v == null || v.equalsIgnoreCase("false") || v.equalsIgnoreCase("ninguna") ? "" : v;
        }
        return c.getBoolean("pack.barra-blanca-invisible", false) ? "WHITE" : "";
    }

    public void shutdown() {
        if (task != null) task.cancel();
        task = null;
        hideAll();
    }

    public boolean toggle(Player p) {
        var pdc = p.getPersistentDataContainer();
        boolean hidden = pdc.has(hiddenKey, PersistentDataType.BYTE);
        if (hidden) pdc.remove(hiddenKey);
        else pdc.set(hiddenKey, PersistentDataType.BYTE, (byte) 1);
        return hidden; // true = ahora se ven
    }

    private void tick() {
        for (Player p : Bukkit.getOnlinePlayers()) {
            Map<String, BarState> mine = states.computeIfAbsent(p.getUniqueId(), k -> new LinkedHashMap<>());
            boolean off = p.getPersistentDataContainer().has(hiddenKey, PersistentDataType.BYTE);
            boolean bedrock = BedrockCheck.isBedrock(p);
            for (BarDef d : defs) {
                boolean show = !off
                        && (d.permission().isEmpty() || p.hasPermission(d.permission()))
                        && (d.worlds().isEmpty() || d.worlds().contains(p.getWorld().getName().toLowerCase(Locale.ROOT)));
                BarState st = mine.get(d.id());
                if (!show) {
                    if (st != null) {
                        p.hideBossBar(st.bar);
                        mine.remove(d.id());
                    }
                    continue;
                }
                if (st == null) {
                    st = new BarState(BossBar.bossBar(Component.empty(), 1f, d.color(), d.overlay()));
                    st.left = d.lines().get(0).duration();
                    mine.put(d.id(), st);
                    p.showBossBar(st.bar);
                } else if (st.left >= 0) {
                    st.left -= interval;
                    if (st.left <= 0) {
                        st.index = (st.index + 1) % d.lines().size();
                        st.left = d.lines().get(st.index).duration();
                    }
                }
                try {
                    update(p, d, st, bedrock);
                } catch (Exception e) {
                    plugin.getLogger().warning("[Bossbars] " + d.id() + ": " + e.getMessage());
                }
            }
        }
    }

    private void update(Player p, BarDef d, BarState st, boolean bedrock) {
        String raw;
        NpFont.Style s = null;
        if (!d.elements().isEmpty()) {
            raw = hudLine(p, d, bedrock);
        } else {
            Line line = d.lines().get(Math.min(st.index, d.lines().size() - 1));
            raw = line.text();
            s = NpFont.style(d.style());
        }
        String resolved = HudText.resolve(raw, p);
        String key = resolved + "|" + (s == null ? "" : s.id()) + bedrock;
        if (!key.equals(st.lastTitle)) {
            st.lastTitle = key;
            Component text = HudText.parseResolved(resolved, bedrock);
            if (s != null && !bedrock) text = NpFont.framed(s, text);
            st.bar.name(text);
        }
        st.bar.progress(progress(p, d.progress()));
    }

    /** Une los elementos: cada uno en su caja (Java) o separados por texto (Bedrock). */
    private String hudLine(Player p, BarDef d, boolean bedrock) {
        StringBuilder sb = new StringBuilder();
        boolean box = NpFont.style(d.boxStyle()) != null;
        for (Element e : d.elements()) {
            if (!e.permission().isEmpty() && !p.hasPermission(e.permission())) continue;
            if (bedrock) {
                if (sb.length() > 0) sb.append("&r").append(d.bedrockSeparator()).append("&r");
                sb.append(e.text());
            } else {
                if (sb.length() > 0) sb.append(box ? "<espacio:" + d.gap() + ">" : "  ");
                sb.append(box ? "<placa:" + d.boxStyle() + ">" + e.text() + "</placa>" : e.text());
            }
        }
        return sb.toString();
    }

    private float progress(Player p, String expr) {
        String v = HoloText.placeholders(expr, p).trim();
        try {
            double num;
            int slash = v.indexOf('/');
            if (slash > 0) {
                num = Double.parseDouble(v.substring(0, slash).trim().replace(',', '.'))
                        / Double.parseDouble(v.substring(slash + 1).trim().replace(',', '.'));
            } else {
                num = Double.parseDouble(v.replace("%", "").replace(',', '.'));
                if (num > 1) num /= 100.0;
            }
            if (Double.isNaN(num)) return 1f;
            return (float) Math.max(0, Math.min(1, num));
        } catch (Exception e) {
            return 1f;
        }
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent e) {
        states.remove(e.getPlayer().getUniqueId());
    }

    private void hideAll() {
        for (Map.Entry<UUID, Map<String, BarState>> en : states.entrySet()) {
            Player p = Bukkit.getPlayer(en.getKey());
            if (p == null) continue;
            for (BarState st : en.getValue().values()) p.hideBossBar(st.bar);
        }
        states.clear();
    }

    private static BossBar.Overlay overlay(String s) {
        if (s == null) return BossBar.Overlay.PROGRESS;
        return switch (s.toUpperCase(Locale.ROOT).replace("SEGMENTED_", "NOTCHED_")) {
            case "NOTCHED_6" -> BossBar.Overlay.NOTCHED_6;
            case "NOTCHED_10" -> BossBar.Overlay.NOTCHED_10;
            case "NOTCHED_12" -> BossBar.Overlay.NOTCHED_12;
            case "NOTCHED_20" -> BossBar.Overlay.NOTCHED_20;
            default -> BossBar.Overlay.PROGRESS;
        };
    }

    private static <E extends Enum<E>> E enumOr(Class<E> c, String s, E def) {
        if (s == null) return def;
        try {
            return Enum.valueOf(c, s.toUpperCase(Locale.ROOT));
        } catch (Exception e) {
            return def;
        }
    }
}
