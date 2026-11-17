package org.qs.qsutils.nameplate;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.serializer.gson.GsonComponentSerializer;
import org.bukkit.Bukkit;
import org.bukkit.Color;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.NamespacedKey;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Display;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import org.bukkit.entity.TextDisplay;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.*;
import org.bukkit.metadata.MetadataValue;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.scheduler.BukkitTask;
import org.bukkit.scoreboard.Scoreboard;
import org.bukkit.scoreboard.Team;
import org.bukkit.util.Transformation;
import org.joml.AxisAngle4f;
import org.joml.Vector3f;
import org.qs.qsutils.holomenu.HoloText;

import java.io.File;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.*;

/**
 * Placas de nombre personalizadas: un TextDisplay montado sobre cada jugador.
 * Java ve la placa con imagen (fuente qsutils:np del pack de QSTexturs o Nexo); Bedrock ve el mismo texto sin imagen.
 * El nombre normal se oculta con un equipo del scoreboard (NAME_TAG_VISIBILITY = NEVER).
 */
public class NameplateManager implements Listener {

    private static final String TEAM = "qsu_nameplate";

    private final JavaPlugin plugin;
    private final NamespacedKey styleKey;
    private final NamespacedKey markKey;
    private final Map<UUID, Plate> plates = new HashMap<>();
    private final Map<UUID, Long> previews = new HashMap<>();
    private FileConfiguration cfg;
    private BukkitTask task;
    private int tick;

    private boolean enabled;
    private String format;
    private List<String> above;
    private String defaultStyle;
    private boolean hideVanilla;
    private boolean showSelf;
    private int textInterval;
    private float offsetY;
    private int plainBackground;
    private boolean shadow;
    private int previewSeconds;

    /** Displays de un jugador: [0] = Java (con imagen), [1] = Bedrock (texto). Líneas extra en [2]/[3]. */
    private static final class Plate {
        final TextDisplay[] d = new TextDisplay[4];
        final String[] last = new String[4];
        boolean sneaking;
    }

    public NameplateManager(JavaPlugin plugin) {
        this.plugin = plugin;
        this.styleKey = new NamespacedKey(plugin, "nameplate");
        this.markKey = new NamespacedKey(plugin, "nameplate_display");
    }

    // =====================================================================
    // Carga
    // =====================================================================

    public void load() {
        File f = new File(plugin.getDataFolder(), "nameplates.yml");
        if (!f.exists()) plugin.saveResource("nameplates.yml", false);
        cfg = YamlConfiguration.loadConfiguration(f);
        var def = plugin.getResource("nameplates.yml");
        if (def != null) cfg.setDefaults(YamlConfiguration.loadConfiguration(new InputStreamReader(def, StandardCharsets.UTF_8)));

        enabled = cfg.getBoolean("activado", true);
        format = cfg.getString("formato", "%player_name%");
        above = cfg.getStringList("lineas-arriba");
        defaultStyle = cfg.getString("placa-por-defecto", "");
        hideVanilla = cfg.getBoolean("ocultar-nombre-normal", true);
        showSelf = cfg.getBoolean("verse-a-si-mismo", false);
        textInterval = Math.max(1, cfg.getInt("actualizar-texto-ticks", 20));
        offsetY = (float) cfg.getDouble("altura", 0.25);
        plainBackground = parseArgb(cfg.getString("fondo-sin-placa", "64,0,0,0"));
        shadow = cfg.getBoolean("sombra-texto", true);
        previewSeconds = cfg.getInt("segundos-vista-previa", 5);

        removeAll();
        if (task != null) task.cancel();
        task = null;
        if (!enabled) {
            for (Player p : Bukkit.getOnlinePlayers()) unhideVanilla(p);
            return;
        }
        task = Bukkit.getScheduler().runTaskTimer(plugin, this::tick, 20L, 2L);
    }

    public FileConfiguration config() {
        return cfg;
    }

    public void shutdown() {
        if (task != null) task.cancel();
        task = null;
        removeAll();
        for (Player p : Bukkit.getOnlinePlayers()) unhideVanilla(p);
    }

    // =====================================================================
    // Estilo elegido por cada jugador (guardado en el propio jugador)
    // =====================================================================

    public String getStyleId(Player p) {
        String s = p.getPersistentDataContainer().get(styleKey, PersistentDataType.STRING);
        if (s == null) s = defaultStyle;
        if (s == null || s.isEmpty() || s.equals("none")) return null;
        NpFont.Style st = NpFont.style(s);
        if (st == null || !canUse(p, st)) return null;
        return st.id();
    }

    public void setStyle(Player p, String id) {
        if (id == null) p.getPersistentDataContainer().set(styleKey, PersistentDataType.STRING, "none");
        else p.getPersistentDataContainer().set(styleKey, PersistentDataType.STRING, id);
        Plate pl = plates.get(p.getUniqueId());
        if (pl != null) Arrays.fill(pl.last, null);
    }

    public boolean canUse(Player p, NpFont.Style s) {
        return s.permission().isEmpty() || p.hasPermission(s.permission()) || p.hasPermission("qsutils.nameplate.estilo.*");
    }

    /** Muestra su propia placa al jugador unos segundos. */
    public void preview(Player p) {
        previews.put(p.getUniqueId(), System.currentTimeMillis() + previewSeconds * 1000L);
        Plate pl = plates.get(p.getUniqueId());
        if (pl != null) refreshVisibility(p, pl);
    }

    // =====================================================================
    // Texto
    // =====================================================================

    /** Componente de la placa tal como lo vería un jugador de Java (también se usa en el menú). */
    public Component render(Player p, String styleId, boolean bedrock) {
        Component text = HudText.parse(format, p, bedrock);
        NpFont.Style s = NpFont.style(styleId);
        if (s == null || bedrock) return text;
        if (!s.textColor().isEmpty()) {
            String plain = net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer.plainText()
                    .serialize(HudText.parse(format, p, true));
            text = HudText.parseResolved(s.textColor() + plain, false);
        }
        return NpFont.framed(s, text);
    }

    private void tick() {
        tick += 2;
        boolean updateText = tick % textInterval < 2;
        long now = System.currentTimeMillis();
        for (Player p : Bukkit.getOnlinePlayers()) {
            try {
                tickPlayer(p, updateText, now);
            } catch (Exception e) {
                plugin.getLogger().warning("[Nameplates] " + p.getName() + ": " + e.getMessage());
            }
        }
        // los que terminaron la vista previa
        Iterator<Map.Entry<UUID, Long>> it = previews.entrySet().iterator();
        while (it.hasNext()) {
            var e = it.next();
            if (e.getValue() < now) {
                it.remove();
                Player p = Bukkit.getPlayer(e.getKey());
                Plate pl = plates.get(e.getKey());
                if (p != null && pl != null) refreshVisibility(p, pl);
            }
        }
    }

    private void tickPlayer(Player p, boolean updateText, long now) {
        if (hideVanilla && updateText) hideVanilla(p);
        Plate pl = plates.computeIfAbsent(p.getUniqueId(), k -> new Plate());
        boolean hidden = shouldHide(p);
        String styleId = getStyleId(p);
        boolean hasAbove = !above.isEmpty();

        boolean respawned = false;
        for (int i = 0; i < 4; i++) {
            if (i >= 2 && !hasAbove) {
                remove(pl, i);
                continue;
            }
            TextDisplay d = pl.d[i];
            if (d == null || !d.isValid() || d.getWorld() != p.getWorld()) {
                remove(pl, i);
                d = spawn(p, i >= 2 ? offsetY + 0.35f : offsetY);
                pl.d[i] = d;
                respawned = true;
            }
            if (!p.getPassengers().contains(d) && !p.isDead()) {
                if (d.getLocation().distanceSquared(p.getLocation()) > 4) d.teleport(p.getLocation());
                p.addPassenger(d);
            }
        }
        if (respawned) refreshVisibility(p, pl);

        boolean sneak = p.isSneaking();
        if (sneak != pl.sneaking) {
            pl.sneaking = sneak;
            for (TextDisplay d : pl.d) {
                if (d == null) continue;
                d.setTextOpacity(sneak ? (byte) 100 : (byte) -1);
                d.setSeeThrough(false);
            }
        }

        if (!updateText && !respawned) return;
        for (int i = 0; i < 4; i++) {
            TextDisplay d = pl.d[i];
            if (d == null) continue;
            boolean bedrock = i % 2 == 1;
            Component c;
            if (hidden) c = Component.empty();
            else if (i == 1 && hasAbove) {
                // Geyser no aplica la altura de los TextDisplay: en Bedrock las líneas de arriba van en la misma placa
                c = HudText.parse(String.join("\n", above), p, true).append(Component.newline())
                        .append(render(p, styleId, true));
            } else if (i < 2) c = render(p, styleId, bedrock);
            else if (bedrock) c = Component.empty();
            else c = HudText.parse(String.join("\n", above), p, bedrock);
            String json = GsonComponentSerializer.gson().serialize(c);
            if (json.equals(pl.last[i])) continue;
            pl.last[i] = json;
            d.text(c);
            boolean image = i == 0 && styleId != null;
            d.setBackgroundColor(Color.fromARGB(image ? 0 : plainBackground));
            d.setShadowed(shadow && !image);
        }
    }

    private boolean shouldHide(Player p) {
        if (p.isDead() || p.getGameMode() == GameMode.SPECTATOR) return true;
        if (p.hasPotionEffect(PotionEffectType.INVISIBILITY)) return true;
        for (MetadataValue v : p.getMetadata("vanished")) if (v.asBoolean()) return true;
        return false;
    }

    private TextDisplay spawn(Player p, float y) {
        Location loc = p.getLocation();
        return p.getWorld().spawn(loc, TextDisplay.class, d -> {
            d.setPersistent(false);
            d.setVisibleByDefault(false);
            d.setBillboard(Display.Billboard.CENTER);
            d.setLineWidth(1024);
            d.setSeeThrough(false);
            d.setShadowed(shadow);
            d.setDefaultBackground(false);
            d.setBackgroundColor(Color.fromARGB(plainBackground));
            d.setViewRange(cfg.getInt("distancia-vista", 1) * 1.0f);
            d.setTeleportDuration(1);
            d.setTransformation(new Transformation(new Vector3f(0, y, 0),
                    new AxisAngle4f(), new Vector3f(1, 1, 1), new AxisAngle4f()));
            d.getPersistentDataContainer().set(markKey, PersistentDataType.BYTE, (byte) 1);
            d.text(Component.empty());
        });
    }

    // =====================================================================
    // Quién ve qué
    // =====================================================================

    private void refreshVisibility(Player owner, Plate pl) {
        for (Player viewer : Bukkit.getOnlinePlayers()) show(viewer, owner, pl);
    }

    private void show(Player viewer, Player owner, Plate pl) {
        boolean bedrock = BedrockCheck.isBedrock(viewer);
        boolean self = viewer.equals(owner);
        boolean selfOk = !self || showSelf || previews.containsKey(owner.getUniqueId());
        for (int i = 0; i < 4; i++) {
            TextDisplay d = pl.d[i];
            if (d == null) continue;
            // [3] (líneas de arriba para Bedrock) no se usa: van dentro de [1]
            boolean want = selfOk && (i % 2 == 1) == bedrock && i != 3;
            if (want) viewer.showEntity(plugin, d);
            else viewer.hideEntity(plugin, d);
        }
    }

    @EventHandler
    public void onJoin(PlayerJoinEvent e) {
        Player viewer = e.getPlayer();
        Bukkit.getScheduler().runTaskLater(plugin, () -> {
            if (!viewer.isOnline()) return;
            for (Map.Entry<UUID, Plate> en : plates.entrySet()) {
                Player owner = Bukkit.getPlayer(en.getKey());
                if (owner != null) show(viewer, owner, en.getValue());
            }
        }, 10L);
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent e) {
        Plate pl = plates.remove(e.getPlayer().getUniqueId());
        if (pl != null) for (int i = 0; i < 4; i++) remove(pl, i);
        previews.remove(e.getPlayer().getUniqueId());
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onTeleport(PlayerTeleportEvent e) {
        Plate pl = plates.get(e.getPlayer().getUniqueId());
        if (pl == null) return;
        // otro mundo: se vuelven a crear en el siguiente tick
        if (e.getTo().getWorld() != e.getFrom().getWorld()) {
            for (int i = 0; i < 4; i++) remove(pl, i);
        }
    }

    @EventHandler
    public void onRespawn(PlayerRespawnEvent e) {
        Plate pl = plates.get(e.getPlayer().getUniqueId());
        if (pl != null) Arrays.fill(pl.last, null);
    }

    // =====================================================================
    // Nombre normal
    // =====================================================================

    private void hideVanilla(Player p) {
        Set<Scoreboard> boards = new HashSet<>();
        boards.add(Bukkit.getScoreboardManager().getMainScoreboard());
        for (Player v : Bukkit.getOnlinePlayers()) boards.add(v.getScoreboard());
        for (Scoreboard sb : boards) {
            Team t = sb.getEntryTeam(p.getName());
            if (t == null) {
                t = sb.getTeam(TEAM);
                if (t == null) t = sb.registerNewTeam(TEAM);
                t.addEntry(p.getName());
            }
            // si ya está en un equipo de otro plugin (colores del tab, etc.) solo se le oculta el nombre
            if (t.getOption(Team.Option.NAME_TAG_VISIBILITY) != Team.OptionStatus.NEVER) {
                t.setOption(Team.Option.NAME_TAG_VISIBILITY, Team.OptionStatus.NEVER);
            }
        }
    }

    private void unhideVanilla(Player p) {
        Set<Scoreboard> boards = new HashSet<>();
        boards.add(Bukkit.getScoreboardManager().getMainScoreboard());
        boards.add(p.getScoreboard());
        for (Scoreboard sb : boards) {
            Team t = sb.getTeam(TEAM);
            if (t != null && t.hasEntry(p.getName())) t.removeEntry(p.getName());
        }
    }

    // =====================================================================

    private void remove(Plate pl, int i) {
        if (pl.d[i] != null) {
            pl.d[i].remove();
            pl.d[i] = null;
        }
        pl.last[i] = null;
    }

    private void removeAll() {
        for (Plate pl : plates.values()) for (int i = 0; i < 4; i++) remove(pl, i);
        plates.clear();
        // restos de un reinicio brusco
        for (var w : Bukkit.getWorlds()) {
            for (Entity en : w.getEntitiesByClass(TextDisplay.class)) {
                if (en.getPersistentDataContainer().has(markKey, PersistentDataType.BYTE)) en.remove();
            }
        }
    }

    static int parseArgb(String s) {
        try {
            String[] p = s.split(",");
            if (p.length == 4) {
                return Integer.parseInt(p[0].trim()) << 24 | Integer.parseInt(p[1].trim()) << 16
                        | Integer.parseInt(p[2].trim()) << 8 | Integer.parseInt(p[3].trim());
            }
        } catch (Exception ignored) {
        }
        return 0x40000000;
    }
}
