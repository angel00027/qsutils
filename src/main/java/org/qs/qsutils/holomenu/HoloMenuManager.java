package org.qs.qsutils.holomenu;

import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.Color;
import org.bukkit.Location;
import org.bukkit.Sound;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Display;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Interaction;
import org.bukkit.entity.ItemDisplay;
import org.bukkit.entity.Player;
import org.bukkit.entity.TextDisplay;
import org.bukkit.inventory.ItemStack;
import org.bukkit.scheduler.BukkitTask;
import org.bukkit.util.Transformation;
import org.bukkit.util.Vector;
import org.joml.AxisAngle4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import org.qs.qsutils.Qsutils;
import org.qs.qsutils.action.ActionContext;
import org.qs.qsutils.action.ActionExecutor;
import org.qs.qsutils.holomenu.integration.HoloIntegration;
import org.qs.qsutils.holomenu.integration.HoloLook;

import java.io.File;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Menús holográficos 3D (estilo "panel flotante") hechos con Display entities.
 *  - Sólo los ve el jugador que los abre.
 *  - Botones con icono + nombre que se iluminan al mirarlos.
 *  - Tooltip en la actionbar, animación de apertura, páginas con ◀ ▶ y "Página X/Y".
 *  - Clic izquierdo o derecho para pulsar, agacharse para cerrar.
 */
public final class HoloMenuManager {

    // Tamaños base (en bloques) - se multiplican por "scale" del menú
    private static final double CELL = 0.62;
    private static final double GAP = 0.07;
    private static final double PAD = 0.16;
    private static final double SUB_H = 0.30;
    private static final double FOOT_H = 0.30;
    private static final double HEAD_H = 0.36;
    private static final double BORDER = 0.035;
    private static final double BTN_BORDER = 0.025;
    private static final double MIN_WIDTH = 3.0;
    private static final double SEC_HEAD = 0.30;   // alto de la cabecera de una sección de texto
    private static final double SEC_GAP = 0.10;    // separación entre secciones

    // Capas (separación hacia el jugador para evitar z-fighting)
    private static final double Z_PANEL_BORDER = 0.000;
    private static final double Z_PANEL = 0.004;
    private static final double Z_HEAD_BORDER = 0.008;
    private static final double Z_HEAD = 0.012;
    private static final double Z_BTN_BORDER = 0.010;
    private static final double Z_BTN = 0.014;
    private static final double Z_TEXT = 0.020;
    private static final double Z_ICON = 0.070;

    private static final Color TRANSPARENT = Color.fromARGB(0, 0, 0, 0);

    private final Qsutils plugin;
    private final Map<String, HoloMenu> menus = new LinkedHashMap<>();
    private final Map<String, HoloMenu.Theme> themes = new HashMap<>();
    private final Map<UUID, HoloSession> sessions = new ConcurrentHashMap<>();
    private final java.util.Set<UUID> previewMobs = ConcurrentHashMap.newKeySet();
    private final Map<String, HoloIntegration> integrations = new LinkedHashMap<>();
    // Registrado por addons (API): sobrevive a /holomenu reload
    private final Map<String, Owned<HoloIntegration>> externalIntegrations = new LinkedHashMap<>();
    private final Map<String, Owned<ConfigurationSection>> externalMenus = new LinkedHashMap<>();
    private final java.util.Set<String> externalMenuIds = new java.util.HashSet<>();
    private BukkitTask ticker;
    private ConfigurationSection integrationConfig;
    private int liveRefreshTicks;
    private BedrockForms bedrock;      // sólo si Floodgate está activo
    private String bedrockMode = "form";

    // Ajustes globales
    private double distance;
    private double closeDistance;
    private int timeoutTicks;
    private boolean sneakToClose;
    private boolean iconFlip;
    private double floorMargin = 0.15;   // espacio mínimo entre el borde de abajo del panel y el suelo
    private boolean textureFlip = true;   // fondos con textura: girarlos para ver su cara delantera
    private final Map<String, java.util.Optional<ItemStack>> textureCache = new HashMap<>();
    private double heightOffset;
    private String hint;
    private String pageFormat;
    private String dotActive;
    private String dotInactive;
    private String prevLabel;
    private String nextLabel;
    private String closeLabel;
    private String closeLabelShort;
    private String backLabel;
    private String backLabelShort;
    private String openSound;
    private String hoverSound;
    private String clickSound;
    private String pageSound;
    private String closeSound;
    private String denySound;

    // Valores por defecto de la vista previa (settings.preview)
    private double pvWidth, pvHeight, pvGap, pvOffsetY, pvTitleScale, pvDescScale, pvRotate, pvMaxDistance;
    private boolean pvStayOpen, pvRight;

    public HoloMenuManager(Qsutils plugin) {
        this.plugin = plugin;
    }

    // =====================================================================
    // CARGA
    // =====================================================================

    public void load() {
        File file = new File(plugin.getDataFolder(), "holomenus.yml");
        if (!file.exists()) {
            plugin.saveResource("holomenus.yml", false);
        }
        YamlConfiguration cfg = YamlConfiguration.loadConfiguration(file);

        // Menús en archivos sueltos: plugins/qsutils/holomenus/*.yml (se suman a los de holomenus.yml)
        File dir = new File(plugin.getDataFolder(), HoloMenuFiles.FOLDER);
        if (!dir.exists() && dir.mkdirs() && !cfg.isConfigurationSection("menus.modelos")) {
            try {
                plugin.saveResource(HoloMenuFiles.FOLDER + "/modelos.yml", false);
            } catch (Throwable ignored) {
            }
        }
        int fromFolder = HoloMenuFiles.merge(cfg, plugin.getDataFolder(), plugin.getLogger());

        ConfigurationSection st = cfg.getConfigurationSection("settings");
        if (st == null) st = cfg.createSection("settings");
        distance = st.getDouble("distance", 2.8);
        closeDistance = st.getDouble("close-distance", 6.0);
        timeoutTicks = st.getInt("timeout-seconds", 120) * 20;
        sneakToClose = st.getBoolean("sneak-to-close", true);
        iconFlip = st.getBoolean("icon-flip", false);
        textureFlip = st.getBoolean("texture-flip", true);
        textureCache.clear();
        ModelSize.clear();
        heightOffset = st.getDouble("height-offset", -0.15);
        floorMargin = st.getDouble("floor-margin", 0.15);
        hint = st.getString("hint", "&7Mira un botón y haz &fclic&7 · &fagáchate&7 para salir");
        pageFormat = st.getString("page-format", "&7Página &f{page}&7/&f{pages}");
        dotActive = st.getString("dot-active", "&#FF9A2E●");
        dotInactive = st.getString("dot-inactive", "&8●");
        prevLabel = st.getString("prev-label", "&f◀");
        nextLabel = st.getString("next-label", "&f▶");
        closeLabel = st.getString("close-label", "&c✖ &fCerrar");
        closeLabelShort = st.getString("close-label-short", "&c✖");
        backLabel = st.getString("back-label", "&e↩ &fVolver");
        backLabelShort = st.getString("back-label-short", "&e↩");
        openSound = st.getString("sounds.open", "BLOCK_AMETHYST_BLOCK_RESONATE:0.8:1.6");
        hoverSound = st.getString("sounds.hover", "UI_BUTTON_CLICK:0.15:2.0");
        clickSound = st.getString("sounds.click", "UI_BUTTON_CLICK:0.6:1.2");
        pageSound = st.getString("sounds.page", "ITEM_BOOK_PAGE_TURN:0.8:1.0");
        closeSound = st.getString("sounds.close", "BLOCK_AMETHYST_BLOCK_STEP:0.8:0.8");
        denySound = st.getString("sounds.deny", "BLOCK_NOTE_BLOCK_BASS:0.7:0.6");

        pvWidth = Math.max(0.5, st.getDouble("preview.width", 1.9));
        pvHeight = st.getDouble("preview.height", -1);
        pvGap = st.getDouble("preview.gap", 0.10);
        pvOffsetY = st.getDouble("preview.offset-y", 0);
        pvRight = "right".equalsIgnoreCase(st.getString("preview.side", "left"));
        pvTitleScale = st.getDouble("preview.title-scale", 0.62);
        pvDescScale = st.getDouble("preview.description-scale", 0.42);
        pvRotate = st.getDouble("preview.rotate", 1.5);
        pvStayOpen = st.getBoolean("preview.stay-open", true);
        pvMaxDistance = st.getDouble("preview.max-distance", 32);

        themes.clear();
        ConfigurationSection th = cfg.getConfigurationSection("themes");
        if (th != null) {
            for (String key : th.getKeys(false)) {
                {
                    HoloMenu.Theme t = HoloMenu.Theme.parse(th.getConfigurationSection(key));
                    t.name = key.toLowerCase();
                    themes.put(t.name, t);
                }
            }
        }

        liveRefreshTicks = Math.max(5, st.getInt("live-refresh-ticks", 20));

        menus.clear();
        externalMenuIds.clear();
        // Menús de addons primero: si el admin define el mismo id en el YAML, gana el YAML
        for (Map.Entry<String, Owned<ConfigurationSection>> e : externalMenus.entrySet()) {
            try {
                menus.put(e.getKey(), parseMenu(e.getKey(), e.getValue().value()));
                externalMenuIds.add(e.getKey());
            } catch (Throwable t) {
                plugin.getLogger().warning("Menú 3D '" + e.getKey() + "' de " + e.getValue().owner().getName() + " no válido: " + t);
            }
        }
        ConfigurationSection ms = cfg.getConfigurationSection("menus");
        if (ms != null) {
            for (String id : ms.getKeys(false)) {
                ConfigurationSection s = ms.getConfigurationSection(id);
                if (s == null) continue;
                HoloMenu m = parseMenu(id, s);
                menus.put(m.id, m);
                externalMenuIds.remove(m.id);
            }
        }

        integrationConfig = cfg.getConfigurationSection("integrations");
        if (integrationConfig == null) integrationConfig = cfg.createSection("integrations");
        loadIntegrations();

        ConfigurationSection bs = cfg.getConfigurationSection("bedrock");
        bedrockMode = bs == null ? "form" : bs.getString("mode", "form").toLowerCase();
        // genera el pack de Bedrock (temas + iconos de Nexo y de plugins/qsutils/icons)
        BedrockPack.build(plugin, cfg, false);
        if (Bukkit.getPluginManager().isPluginEnabled("floodgate")) {
            try {
                if (bedrock == null) bedrock = new BedrockForms(this);
                bedrock.configure(bs);
            } catch (Throwable t) {
                bedrock = null;
                plugin.getLogger().warning("Formularios de Bedrock desactivados: " + t);
            }
        }

        if (ticker == null) {
            ticker = Bukkit.getScheduler().runTaskTimer(plugin, this::tick, 1L, 1L);
        }
        plugin.getLogger().info("Menús 3D cargados: " + menus.size()
                + (fromFolder > 0 ? " (" + fromFolder + " de la carpeta " + HoloMenuFiles.FOLDER + "/)" : ""));
    }

    /** Lee un menú (o una plantilla de panel generado) de una sección del YAML. */
    public HoloMenu parseMenu(String id, ConfigurationSection s) {
        HoloMenu m = new HoloMenu();
        m.id = id.toLowerCase();
        if (s.isConfigurationSection("theme")) {
            m.theme = HoloMenu.Theme.parse(s.getConfigurationSection("theme")); // colores en el propio menú
        } else {
            m.theme = themes.getOrDefault(s.getString("theme", "default").toLowerCase(), new HoloMenu.Theme());
        }
        parseSections(m, s);
        m.title = s.getString("title", m.title);
        m.titleIcon = HoloIcon.parse(s, "title-icon");
        m.subtitle = s.getString("subtitle", "");
        m.columns = Math.max(1, s.getInt("columns", 5));
        // con secciones de texto se permite rows: 0 (sin botones)
        m.rows = Math.max(m.sections.isEmpty() ? 1 : 0, s.getInt("rows", m.sections.isEmpty() ? 2 : 0));
        m.scale = Math.max(0.3, s.getDouble("scale", 1.0));
        m.distance = s.getDouble("distance", -1);
        m.permission = s.getString("permission");
        m.back = s.getString("back");
        m.hint = s.getString("hint");
        m.bedrockCommand = s.getString("bedrock-command");
        m.bedrockForm = s.getBoolean("bedrock-form", true);
        m.openActions = s.getStringList("open-actions");
        m.source = s.getString("source");
        m.sourceOptions = s.getConfigurationSection("source-options");
        m.preview = HoloPreview.parse(s, "preview");
        m.previewRight = "right".equalsIgnoreCase(s.getString("preview-side", pvRight ? "right" : "left"));
        m.previewWidth = Math.max(0.5, s.getDouble("preview-width", pvWidth));
        m.previewHeight = s.getDouble("preview-height", pvHeight);
        m.previewGap = s.getDouble("preview-gap", pvGap);
        m.previewOffsetY = s.getDouble("preview-offset-y", pvOffsetY);
        m.stayOpen = s.contains("stay-open") ? s.getBoolean("stay-open") : null;
        m.previewControls = s.getBoolean("preview-controls", false);

        ConfigurationSection bs = s.getConfigurationSection("buttons");
        if (bs != null) {
            for (String bid : bs.getKeys(false)) {
                ConfigurationSection b = bs.getConfigurationSection(bid);
                if (b != null) m.buttons.add(HoloMenu.Button.parse(bid, b));
            }
        }
        return m;
    }

    /**
     * sections:
     *   - title: "Descripción"
     *     text: "Texto largo..."      (o una lista de líneas)
     * También vale como sección con claves (sections: { desc: { title: ..., text: ... } }).
     */
    private static void parseSections(HoloMenu m, ConfigurationSection s) {
        m.textScale = s.getDouble("text-scale", m.textScale);
        m.textWidth = s.getDouble("text-width", m.textWidth);
        if (s.isList("sections")) {
            for (Map<?, ?> map : s.getMapList("sections")) {
                Object t = map.get("title"), x = map.get("text");
                m.sections.add(new HoloMenu.Section(t == null ? "" : String.valueOf(t), joinText(x)));
            }
        } else if (s.isConfigurationSection("sections")) {
            ConfigurationSection ss = s.getConfigurationSection("sections");
            for (String k : ss.getKeys(false)) {
                ConfigurationSection one = ss.getConfigurationSection(k);
                if (one == null) continue;
                Object x = one.isList("text") ? one.getStringList("text") : one.getString("text", "");
                m.sections.add(new HoloMenu.Section(one.getString("title", ""), joinText(x)));
            }
        }
    }

    private static String joinText(Object x) {
        if (x == null) return "";
        if (x instanceof List<?> l) {
            StringBuilder sb = new StringBuilder();
            for (Object o : l) {
                if (sb.length() > 0) sb.append('\n');
                sb.append(o);
            }
            return sb.toString();
        }
        return String.valueOf(x);
    }

    /** Parte un texto (con códigos de color) en líneas que quepan en maxWidth bloques a esa escala. */
    static String wrap(String raw, double maxWidth, double scale) {
        if (raw == null || raw.isEmpty()) return "";
        StringBuilder out = new StringBuilder();
        String[] paragraphs = raw.split("\n", -1);
        for (int pi = 0; pi < paragraphs.length; pi++) {
            if (pi > 0) out.append('\n');
            String[] words = paragraphs[pi].split(" ");
            double lineW = 0;
            boolean first = true;
            for (String w : words) {
                double ww = HoloText.estimateWidth(stripCodes(w), false) * scale;
                double space = first ? 0 : 0.1 * scale; // espacio = 4 px
                if (!first && lineW + space + ww > maxWidth) {
                    out.append('\n');
                    lineW = 0;
                    space = 0;
                } else if (!first) {
                    out.append(' ');
                }
                out.append(w);
                lineW += space + ww;
                first = false;
            }
        }
        return out.toString();
    }

    private static String stripCodes(String s) {
        return s.replaceAll("(?i)[&§]#[0-9a-f]{6}|(?i)[&§][0-9a-fk-or]|<[^>]{1,40}>", "");
    }

    // =====================================================================
    // INTEGRACIONES (QsKit, QsCrates, QsPets)
    // =====================================================================

    private void loadIntegrations() {
        integrations.clear();
        tryIntegration("Qskit", "qskit", "org.qs.qsutils.holomenu.integration.KitIntegration");
        tryIntegration("QsCrates", "qscrates", "org.qs.qsutils.holomenu.integration.CrateIntegration");
        tryIntegration("QsPets", "qspets", "org.qs.qsutils.holomenu.integration.PetIntegration");
        tryIntegration("QsClan", "qsclan", "org.qs.qsutils.holomenu.integration.ClanIntegration");
        tryIntegration("qsjobs", "qsjobs", "org.qs.qsutils.holomenu.integration.JobIntegration");
        tryIntegration("QsCosmetics", "qscosmetics", "org.qs.qsutils.holomenu.integration.CosmeticIntegration");
        tryIntegration("QsRecompensas", "qsrecompensas", "org.qs.qsutils.holomenu.integration.RewardIntegration");
        if (Bukkit.getPluginManager().isPluginEnabled("ProtectionStones")) {
            tryIntegration("QsProteccion", "qsproteccion", "org.qs.qsutils.holomenu.integration.ProtectionIntegration");
        }
        // Addons (API): se vuelven a añadir tras cada reload con su sección de config nueva
        for (Owned<HoloIntegration> o : externalIntegrations.values()) {
            attachExternal(o.value());
        }
        if (!integrations.isEmpty()) {
            plugin.getLogger().info("Menús 3D conectados con: " + String.join(", ", integrations.keySet()));
        }
    }

    private void tryIntegration(String pluginName, String id, String className) {
        if (!Bukkit.getPluginManager().isPluginEnabled(pluginName)) return;
        if (!integrationConfig.getBoolean(id + ".enabled", true)) return;
        try {
            ConfigurationSection sec = integrationConfig.getConfigurationSection(id);
            if (sec == null) sec = integrationConfig.createSection(id);
            HoloIntegration in = (HoloIntegration) Class.forName(className)
                    .getConstructor(HoloMenuManager.class, ConfigurationSection.class)
                    .newInstance(this, sec);
            integrations.put(in.id(), in);
        } catch (Throwable t) {
            plugin.getLogger().warning("No se pudo conectar los menús 3D con " + pluginName + ": " + t);
        }
    }

    // =====================================================================
    // API PARA ADDONS (ver org.qs.qsutils.api.HoloMenuAPI)
    // =====================================================================

    /** Integración o menú que pertenece a un plugin (se quita sola cuando ese plugin se apaga). */
    private record Owned<T>(org.bukkit.plugin.Plugin owner, T value) {
    }

    private void attachExternal(HoloIntegration in) {
        String id = in.id().toLowerCase();
        if (!integrationConfig.getBoolean(id + ".enabled", true)) return;
        ConfigurationSection sec = integrationConfig.getConfigurationSection(id);
        if (sec == null) sec = integrationConfig.createSection(id);
        try {
            in.reload(sec);
        } catch (Throwable t) {
            plugin.getLogger().warning("Error recargando la integración " + id + ": " + t);
        }
        if (integrations.containsKey(id)) {
            plugin.getLogger().warning("La integración '" + id + "' de un addon reemplaza a la de qsutils.");
        }
        integrations.put(id, in);
    }

    /**
     * Registra una integración de otro plugin. Sobrevive a /holomenu reload y se quita sola
     * cuando el plugin dueño se desactiva.
     */
    public void registerIntegration(org.bukkit.plugin.Plugin owner, HoloIntegration in) {
        if (owner == null || in == null || in.id() == null || in.prefix() == null) {
            throw new IllegalArgumentException("owner, id() y prefix() son obligatorios");
        }
        String id = in.id().toLowerCase();
        externalIntegrations.put(id, new Owned<>(owner, in));
        if (integrationConfig != null) attachExternal(in);
        plugin.getLogger().info("Menús 3D: integración '" + id + "' registrada por " + owner.getName());
    }

    public boolean unregisterIntegration(String id) {
        if (id == null) return false;
        Owned<HoloIntegration> o = externalIntegrations.remove(id.toLowerCase());
        if (o == null) return false;
        integrations.remove(id.toLowerCase(), o.value());
        return true;
    }

    /**
     * Registra un menú 3D desde código, con el mismo formato que un menú de holomenus.yml.
     * Si el admin pone un menú con el mismo id en el YAML, gana el del YAML.
     */
    public void registerMenu(org.bukkit.plugin.Plugin owner, String id, ConfigurationSection section) {
        if (owner == null || id == null || id.isBlank() || section == null) {
            throw new IllegalArgumentException("owner, id y section son obligatorios");
        }
        String key = id.toLowerCase();
        externalMenus.put(key, new Owned<>(owner, section));
        if (!menus.containsKey(key) || externalMenuIds.contains(key)) {
            menus.put(key, parseMenu(key, section));
            externalMenuIds.add(key);
        }
    }

    public boolean unregisterMenu(String id) {
        if (id == null) return false;
        String key = id.toLowerCase();
        if (externalMenus.remove(key) == null) return false;
        if (externalMenuIds.remove(key)) menus.remove(key);
        return true;
    }

    /** Quita todo lo que registró ese plugin (se llama solo al desactivarse). */
    public void unregisterAll(org.bukkit.plugin.Plugin owner) {
        new ArrayList<>(externalIntegrations.entrySet()).stream()
                .filter(e -> e.getValue().owner().equals(owner))
                .forEach(e -> unregisterIntegration(e.getKey()));
        new ArrayList<>(externalMenus.entrySet()).stream()
                .filter(e -> e.getValue().owner().equals(owner))
                .forEach(e -> unregisterMenu(e.getKey()));
    }

    public HoloIntegration getIntegration(String idOrPrefix) {
        if (idOrPrefix == null) return null;
        HoloIntegration in = integrations.get(idOrPrefix.toLowerCase());
        return in != null ? in : integrationByPrefix(idOrPrefix);
    }

    public Collection<String> getIntegrationIds() {
        return java.util.Collections.unmodifiableSet(integrations.keySet());
    }

    /** Tema de holomenus.yml por nombre (o el por defecto). */
    public HoloMenu.Theme getTheme(String name) {
        return name == null ? new HoloMenu.Theme() : themes.getOrDefault(name.toLowerCase(), new HoloMenu.Theme());
    }

    /** Id del menú que tiene abierto el jugador (Java), o null. */
    public String getOpenMenuId(Player p) {
        HoloSession s = sessions.get(p.getUniqueId());
        return s == null || s.closed ? null : s.menu.id;
    }

    /** Ejecuta acciones como si se pulsara un botón ([open], [close], [kit-claim], comandos...). */
    public void runActions(Player p, List<String> actions) {
        HoloSession s = sessions.get(p.getUniqueId());
        if (s != null && !s.closed) {
            runActions(s, actions);
            return;
        }
        if (actions == null) return;
        for (String raw : actions) {
            if (raw == null || raw.isBlank()) continue;
            String a = raw.trim();
            String low = a.toLowerCase();
            if (low.startsWith("[open]") || low.startsWith("[replace]")) {
                open(p, HoloText.placeholders(a.substring(a.indexOf(']') + 1).trim(), p));
            } else if (low.equals("[close]") || low.equals("[back]") || low.equals("[next]")
                    || low.equals("[prev]") || low.startsWith("[page]") || low.equals("[refresh]")) {
                // sin menú abierto no hacen nada
            } else if (!runIntegrationAction(p, a)) {
                runPlain(p, a);
            }
        }
    }

    /** @return true si un listener canceló la apertura */
    private boolean fireOpen(Player p, HoloMenu m, boolean bedrockPlayer) {
        org.qs.qsutils.api.event.HoloMenuOpenEvent ev =
                new org.qs.qsutils.api.event.HoloMenuOpenEvent(p, m, bedrockPlayer);
        Bukkit.getPluginManager().callEvent(ev);
        return ev.isCancelled();
    }

    /** @return true si un listener canceló el clic */
    boolean fireClick(Player p, HoloMenu m, HoloMenu.Button b, boolean bedrockPlayer) {
        org.qs.qsutils.api.event.HoloButtonClickEvent ev =
                new org.qs.qsutils.api.event.HoloButtonClickEvent(p, m, b, bedrockPlayer);
        Bukkit.getPluginManager().callEvent(ev);
        return ev.isCancelled();
    }

    private HoloIntegration integrationByPrefix(String prefix) {
        for (HoloIntegration in : integrations.values()) {
            if (in.prefix().equalsIgnoreCase(prefix) || in.id().equalsIgnoreCase(prefix)) return in;
        }
        return null;
    }

    public Qsutils getPlugin() {
        return plugin;
    }

    /** Menú normal ("principal") o generado ("kit:vip", "crate:legendaria"). */
    public HoloMenu resolveMenu(Player player, String id) {
        if (id == null) return null;
        int c = id.indexOf(':');
        if (c > 0) {
            HoloIntegration in = integrationByPrefix(id.substring(0, c));
            if (in == null) return null;
            HoloMenu m;
            try {
                m = in.menu(player, id.substring(c + 1));
            } catch (Throwable t) {
                plugin.getLogger().warning("Error generando el panel " + id + ": " + t);
                return null;
            }
            if (m != null) {
                m.id = id.toLowerCase();
                m.generated = true;
            }
            return m;
        }
        return getMenu(id);
    }

    private HoloLook look(Player p, String live) {
        if (live == null) return null;
        int c = live.indexOf(':');
        if (c <= 0) return null;
        HoloIntegration in = integrationByPrefix(live.substring(0, c));
        if (in == null) return null;
        try {
            return in.look(p, live.substring(c + 1));
        } catch (Throwable t) {
            return null;
        }
    }

    public void reload() {
        closeAll();
        load();
    }

    public void shutdown() {
        closeAll();
        if (ticker != null) {
            ticker.cancel();
            ticker = null;
        }
    }

    public Collection<String> getMenuIds() {
        return menus.keySet();
    }

    public HoloMenu getMenu(String id) {
        return id == null ? null : menus.get(id.toLowerCase());
    }

    public boolean isSneakToClose() {
        return sneakToClose;
    }

    public boolean hasSession(Player p) {
        return sessions.containsKey(p.getUniqueId());
    }

    // =====================================================================
    // ABRIR / CERRAR
    // =====================================================================

    public boolean open(Player player, String menuId) {
        HoloMenu menu = resolveMenu(player, menuId);
        if (menu == null) return false;
        if (fireOpen(player, menu, isBedrock(player))) return true;

        if (isBedrock(player)) {
            if (bedrock != null && menu.bedrockForm && !bedrockMode.equals("command")) {
                if (menu.permission != null && !player.hasPermission(menu.permission)) {
                    player.sendMessage(HoloText.parse("&cNo tienes permiso para abrir este menú", player));
                    return true;
                }
                bedrock.open(player, menu);
                runPlainActions(player, menu.openActions);
                return true;
            }
            if (menu.bedrockCommand != null && !menu.bedrockCommand.isBlank()) {
                String cmd = HoloText.placeholders(menu.bedrockCommand, player);
                if (cmd.startsWith("/")) cmd = cmd.substring(1);
                player.performCommand(cmd);
            } else {
                player.sendMessage(HoloText.parse("&cEste menú 3D no está disponible en Bedrock.", player));
            }
            return true;
        }

        close(player, false);

        HoloSession s = new HoloSession(player);
        s.menu = menu;
        s.page = 0;
        s.world = player.getWorld();
        s.origin = player.getLocation().clone();
        s.openedTick = Bukkit.getCurrentTick();

        double dist = menu.distance > 0 ? menu.distance : distance;
        Location eye = player.getEyeLocation();
        Vector forward = eye.getDirection().setY(0);
        if (forward.lengthSquared() < 1.0E-4) {
            double yawRad = Math.toRadians(eye.getYaw());
            forward = new Vector(-Math.sin(yawRad), 0, Math.cos(yawRad));
        }
        forward.normalize();
        s.center = eye.toVector().add(forward.clone().multiply(dist)).add(new Vector(0, heightOffset, 0));
        s.baseY = s.center.getY();
        s.normal = forward.clone().multiply(-1);
        s.right = new Vector(-forward.getZ(), 0, forward.getX()); // forward x up
        s.yaw = Location.normalizeYaw((float) Math.toDegrees(Math.atan2(-s.normal.getX(), s.normal.getZ())));

        sessions.put(player.getUniqueId(), s);
        buildAll(s, true);
        play(player, openSound);
        runPlainActions(s, menu.openActions);
        return true;
    }

    public void close(Player player, boolean sound) {
        if (bedrock != null) bedrock.markClosed(player);
        HoloSession s = sessions.remove(player.getUniqueId());
        if (s == null) return;
        s.closed = true;
        clear(s.staticEntities);
        clear(s.dynamicEntities);
        clearPreview(s);
        if (s.clicker != null && s.clicker.isValid()) s.clicker.remove();
        s.hits.clear();
        if (sound && player.isOnline()) {
            play(player, closeSound);
            player.sendActionBar(Component.empty());
        }
    }

    public void closeAll() {
        for (HoloSession s : new ArrayList<>(sessions.values())) {
            close(s.player, false);
        }
    }

    private void clear(List<Display> list) {
        for (Display d : list) {
            if (d != null && d.isValid()) d.remove();
        }
        list.clear();
    }

    // =====================================================================
    // RENDER
    // =====================================================================

    private final class Builder {
        final HoloSession s;
        final List<Display> target;
        final boolean animate;
        final TreeMap<Integer, List<Object[]>> anim = new TreeMap<>();
        int order;

        Builder(HoloSession s, List<Display> target, boolean animate) {
            this.s = s;
            this.target = target;
            this.animate = animate;
        }

        Location at(double u, double v, double d) {
            Vector p = s.center.clone()
                    .add(s.right.clone().multiply(u))
                    .add(new Vector(0, v, 0))
                    .add(s.normal.clone().multiply(d));
            Location loc = p.toLocation(s.world);
            loc.setYaw(s.yaw);
            loc.setPitch(0);
            return loc;
        }

        <T extends Display> T spawn(Class<T> type, Location loc, Transformation fin, int delay,
                                    java.util.function.Consumer<T> setup) {
            T e = s.world.spawn(loc, type, d -> {
                d.setPersistent(false);
                d.setVisibleByDefault(false);
                d.setBillboard(Display.Billboard.FIXED);
                d.setBrightness(new Display.Brightness(15, 15));
                d.setViewRange(0.6f);
                d.setTransformation(animate ? tiny(fin) : fin);
                setup.accept(d);
            });
            s.player.showEntity(plugin, e);
            target.add(e);
            if (animate) anim.computeIfAbsent(delay, k -> new ArrayList<>()).add(new Object[]{e, fin});
            return e;
        }

        /** Rectángulo de color (con esquinas recortadas si corner > 0). */
        List<TextDisplay> rect(double u, double v, double w, double h, double d, Color color, double corner, int delay) {
            List<TextDisplay> out = new ArrayList<>();
            double c = Math.min(corner, Math.min(w, h) / 4);
            if (c <= 0.004) {
                out.add(rectPart(u, v, w, h, d, color, delay));
            } else {
                out.add(rectPart(u, v, w, h - 2 * c, d, color, delay));
                out.add(rectPart(u, v, w - 2 * c, h, d, color, delay));
            }
            return out;
        }

        private TextDisplay rectPart(double u, double v, double w, double h, double d, Color color, int delay) {
            // Un TextDisplay con " " mide 0.125 x 0.25 bloques (fondo de 5x10 px a 1/40)
            float sx = (float) (w / 0.125);
            float sy = (float) (h / 0.25);
            Transformation fin = new Transformation(
                    new Vector3f(-0.0125f * sx, (float) (-h / 2), 0f),
                    new Quaternionf(), new Vector3f(sx, sy, 1f), new Quaternionf());
            return spawn(TextDisplay.class, at(u, v, d), fin, delay, t -> {
                t.text(Component.text(" "));
                t.setBackgroundColor(color);
                t.setShadowed(false);
                t.setLineWidth(200);
            });
        }

        TextDisplay text(double u, double v, double d, String raw, double scale, double maxWidth, int delay) {
            Component comp = HoloText.parse(raw, s.player);
            Transformation fin = textTransform(raw, s.player, scale, maxWidth);
            return spawn(TextDisplay.class, at(u, v, d), fin, delay, t -> {
                t.text(comp);
                t.setBackgroundColor(TRANSPARENT);
                t.setDefaultBackground(false);
                t.setShadowed(s.menu.theme.shadow);
                t.setAlignment(TextDisplay.TextAlignment.CENTER);
                t.setLineWidth(2000);
            });
        }

        /** Texto alineado a la izquierda empezando en uLeft (sin encoger). */
        TextDisplay textLeft(double uLeft, double v, double d, String raw, double scale, int delay) {
            Component comp = HoloText.parse(raw, s.player);
            double w = HoloText.estimateWidth(HoloText.plain(raw, s.player), false) * scale;
            Transformation fin = textTransform(raw, s.player, scale, 0);
            return spawn(TextDisplay.class, at(uLeft + w / 2, v, d), fin, delay, t -> {
                t.text(comp);
                t.setBackgroundColor(TRANSPARENT);
                t.setDefaultBackground(false);
                t.setShadowed(s.menu.theme.shadow);
                t.setAlignment(TextDisplay.TextAlignment.LEFT);
                t.setLineWidth(2000);
            });
        }

        /** Item de QSTexturs estirado a w x h (pieza de un fondo con textura), mirando al jugador. */
        void sprite(double u, double v, double d, ItemStack stack, double w, double h, int delay) {
            Quaternionf rot = textureFlip ? new Quaternionf(new AxisAngle4f((float) Math.PI, 0, 1, 0)) : new Quaternionf();
            Transformation fin = new Transformation(new Vector3f(), rot,
                    new Vector3f((float) w, (float) h, 0.04f), new Quaternionf());
            spawn(ItemDisplay.class, at(u, v, d), fin, delay, i -> {
                i.setItemStack(stack);
                i.setItemDisplayTransform(ItemDisplay.ItemDisplayTransform.GUI);
            });
        }

        /** Fondo de 9 piezas (esquinas fijas, bordes y centro estirados). false si falta alguna textura. */
        boolean nine(String base, double u, double v, double w, double h, double d, double border, int delay) {
            if (base == null) return false;
            String[] suf = {"_esq_si", "_borde_s", "_esq_sd", "_borde_iz", "_centro", "_borde_de", "_esq_ii", "_borde_i", "_esq_id"};
            ItemStack[] it = new ItemStack[9];
            for (int i = 0; i < 9; i++) {
                it[i] = texture(base + suf[i]);
                if (it[i] == null) return false;
            }
            double b = Math.min(border, Math.min(w, h) / 3);
            double[] xs = {u - w / 2 + b / 2, u, u + w / 2 - b / 2}, ws = {b, w - 2 * b, b};
            double[] ys = {v + h / 2 - b / 2, v, v - h / 2 + b / 2}, hs = {b, h - 2 * b, b};
            for (int r = 0; r < 3; r++) {
                for (int c = 0; c < 3; c++) {
                    // las piezas se solapan un poco para que no se vean rendijas
                    double ow = c == 1 ? 0.004 : 0, oh = r == 1 ? 0.004 : 0;
                    sprite(xs[c], ys[r], d + (r == 1 && c == 1 ? 0 : 0.0015), it[r * 3 + c], ws[c] + ow, hs[r] + oh, delay);
                }
            }
            return true;
        }

        /** Cinta de 3 piezas (punta izquierda, centro estirado, punta derecha). false si falta alguna textura. */
        boolean ribbon(String base, double u, double v, double w, double h, double d, int delay) {
            if (base == null) return false;
            ItemStack l = texture(base + "_iz"), m = texture(base + "_centro"), r = texture(base + "_de");
            if (l == null || m == null || r == null) return false;
            double e = Math.min(h * 0.7, w / 3);
            sprite(u - w / 2 + e / 2, v, d + 0.0015, l, e, h, delay);
            sprite(u, v, d, m, w - 2 * e + 0.004, h, delay);
            sprite(u + w / 2 - e / 2, v, d + 0.0015, r, e, h, delay);
            return true;
        }

        ItemDisplay item(double u, double v, double d, ItemStack stack, double size, int delay) {
            Transformation fin = iconTransform(size, 0);
            return spawn(ItemDisplay.class, at(u, v, d), fin, delay, i -> {
                i.setItemStack(stack);
                i.setItemDisplayTransform(ItemDisplay.ItemDisplayTransform.GUI);
            });
        }

        void startAnimations() {
            if (!animate) return;
            for (Map.Entry<Integer, List<Object[]>> e : anim.entrySet()) {
                List<Object[]> group = e.getValue();
                Bukkit.getScheduler().runTaskLater(plugin, () -> {
                    if (s.closed) return;
                    for (Object[] o : group) {
                        Display d = (Display) o[0];
                        if (!d.isValid()) continue;
                        d.setInterpolationDelay(0);
                        d.setInterpolationDuration(5);
                        d.setTransformation((Transformation) o[1]);
                    }
                }, 2L + e.getKey());
            }
        }
    }

    /** Item de QSTexturs para un fondo con textura (en caché; null si no existe). */
    private ItemStack texture(String id) {
        return textureCache.computeIfAbsent(id, k -> java.util.Optional.ofNullable(
                org.qs.qsutils.util.QsTexturs.enabled() ? org.qs.qsutils.util.QsTexturs.item(k) : null)).orElse(null);
    }

    private Transformation iconTransform(double size, double forward) {
        Quaternionf rot = iconFlip
                ? new Quaternionf(new AxisAngle4f((float) Math.PI, 0, 1, 0))
                : new Quaternionf();
        float f = (float) size;
        return new Transformation(new Vector3f(0, 0, (float) forward), rot, new Vector3f(f, f, f), new Quaternionf());
    }

    private static Transformation tiny(Transformation t) {
        Vector3f tr = new Vector3f(t.getTranslation()).mul(0.02f);
        Vector3f sc = new Vector3f(t.getScale()).mul(0.02f);
        return new Transformation(tr, t.getLeftRotation(), sc, t.getRightRotation());
    }

    private record Layout(double s, double gridW, double gridH, double pw, double ph,
                          double cell, double gap, double pad, double textH, List<String> wrapped) {
    }

    private Layout layout(HoloMenu m) {
        double s = m.scale;
        double cell = CELL * s, gap = GAP * s, pad = PAD * s;
        double gridW = m.columns * cell + (m.columns - 1) * gap;
        double gridH = m.rows > 0 ? m.rows * cell + (m.rows - 1) * gap : 0;
        double pw = Math.max(gridW + 2 * pad, MIN_WIDTH * s);
        if (m.textWidth > 0) pw = Math.max(pw, m.textWidth * s + 2 * pad);
        double textH = 0;
        List<String> wrapped = new ArrayList<>();
        if (!m.sections.isEmpty()) {
            double ts = m.textScale * s, areaW = pw - 2 * pad - 0.1 * s;
            for (HoloMenu.Section sec : m.sections) {
                if (sec.title != null && !sec.title.isBlank()) textH += SEC_HEAD * s + 0.06 * s;
                String w = wrap(sec.text, areaW, ts);
                wrapped.add(w);
                if (!w.isEmpty()) textH += w.split("\n", -1).length * 0.25 * ts;
                textH += SEC_GAP * s;
            }
            textH -= SEC_GAP * s;
        }
        double ph = pad + SUB_H * s + textH + (textH > 0 && m.rows > 0 ? gap : 0) + gridH + gap + FOOT_H * s + pad;
        return new Layout(s, gridW, gridH, pw, ph, cell, gap, pad, textH, wrapped);
    }

    private void buildAll(HoloSession s, boolean animate) {
        clear(s.staticEntities);
        clear(s.dynamicEntities);
        s.hits.clear();
        s.hovered = null;

        HoloMenu m = s.menu;
        List<HoloMenu.Button> all = new ArrayList<>();
        if (m.source != null) {
            HoloIntegration in = integrations.get(m.source.toLowerCase());
            if (in == null) in = integrationByPrefix(m.source);
            if (in != null) {
                try {
                    all.addAll(in.source(s.player, m.sourceOptions));
                } catch (Throwable t) {
                    plugin.getLogger().warning("Error generando botones de " + m.source + ": " + t);
                }
            }
        }
        all.addAll(m.buttons);
        s.pages = m.paginate(all, b -> !(b.hideWithoutPermission && !allowed(s.player, b.permission)));
        s.page = Math.max(0, Math.min(s.page, s.pages.size() - 1));

        Layout L = layout(m);
        // Que el panel (ni el de vista previa) se meta en el suelo: si es muy alto, se sube
        double halfDown = L.ph() / 2 + BORDER * L.s();
        if (m.previewHeight > 0) {
            halfDown = Math.max(halfDown, m.previewHeight * L.s() / 2 + BORDER * L.s() - m.previewOffsetY * L.s());
        }
        s.center.setY(Math.max(s.baseY, s.origin.getY() + floorMargin + halfDown));
        HoloMenu.Theme t = m.theme;
        Builder b = new Builder(s, s.staticEntities, animate);
        double sc = L.s;
        double bd = BORDER * sc;

        // Panel principal (borde + fondo)
        if (!b.nine(t.panelTexture, 0, 0, L.pw + 2 * bd, L.ph + 2 * bd, Z_PANEL, t.panelBorder * sc, 0)) {
            b.rect(0, 0, L.pw + 2 * bd, L.ph + 2 * bd, Z_PANEL_BORDER, t.border, t.corner * sc * 1.6, 0);
            b.rect(0, 0, L.pw, L.ph, Z_PANEL, t.background, t.corner * sc, 0);
        }

        // Pestaña del título
        String titlePlain = HoloText.plain(m.title, s.player);
        boolean bold = m.title.contains("&l") || m.title.contains("<b");
        double titleScale = 0.95 * sc;
        double titleW = HoloText.estimateWidth(titlePlain, bold) * titleScale;
        double iconW = m.titleIcon != null ? 0.42 * sc : 0;
        double headW = Math.min(L.pw - 0.2 * sc, Math.max(L.pw * 0.45, titleW + iconW + 0.45 * sc));
        double headH = HEAD_H * sc;
        double headV = L.ph / 2 + headH / 2 - 0.02 * sc;
        if (!b.ribbon(t.ribbonTexture, 0, headV, headW + 2 * bd + 0.3 * sc, headH + 2 * bd, Z_HEAD, 1)) {
            b.rect(0, headV, headW + 2 * bd, headH + 2 * bd, Z_HEAD_BORDER, t.border, t.corner * sc * 1.4, 1);
            b.rect(0, headV, headW, headH, Z_HEAD, t.header, t.corner * sc, 1);
        }
        double titleU = iconW / 2;
        b.text(titleU, headV, Z_TEXT, m.title, titleScale, headW - iconW - 0.2 * sc, 2);
        if (m.titleIcon != null) {
            double iconU = titleU - Math.min(titleW, headW - iconW - 0.2 * sc) / 2 - 0.22 * sc;
            b.item(iconU, headV, Z_ICON, m.titleIcon.build(s.player), 0.30 * sc * m.titleIcon.scale, 2);
        }

        // Subtítulo
        if (m.subtitle != null && !m.subtitle.isBlank()) {
            double subV = L.ph / 2 - L.pad - SUB_H * sc / 2;
            b.text(0, subV, Z_TEXT, m.subtitle, 0.75 * sc, L.pw - 0.3 * sc, 2);
        }

        // Secciones de texto (cabecera + cuerpo alineado a la izquierda)
        if (!m.sections.isEmpty()) {
            double y = L.ph / 2 - L.pad - SUB_H * sc;
            double areaW = L.pw - 2 * L.pad - 0.1 * sc;
            double left = -areaW / 2;
            double ts = m.textScale * sc;
            for (int i = 0; i < m.sections.size(); i++) {
                HoloMenu.Section sec = m.sections.get(i);
                if (sec.title != null && !sec.title.isBlank()) {
                    double hh = SEC_HEAD * sc, hs = 0.55 * sc;
                    boolean sb = sec.title.contains("&l") || sec.title.contains("<b");
                    double tw = Math.min(areaW, HoloText.estimateWidth(HoloText.plain(sec.title, s.player), sb) * hs + 0.6 * sc);
                    if (!b.ribbon(t.ribbonTexture, 0, y - hh / 2, tw + 2 * bd + 0.3 * sc, hh + 2 * bd, Z_HEAD, 2)) {
                        b.rect(0, y - hh / 2, tw + 2 * bd, hh + 2 * bd, Z_HEAD_BORDER, t.border, t.corner * sc, 2);
                        b.rect(0, y - hh / 2, tw, hh, Z_HEAD, t.header, t.corner * sc * 0.8, 2);
                    }
                    b.text(0, y - hh / 2, Z_TEXT, sec.title, hs, tw - 0.1 * sc, 2);
                    y -= hh + 0.06 * sc;
                }
                String body = L.wrapped().get(i);
                if (!body.isEmpty()) {
                    int lines = body.split("\n", -1).length;
                    double h = lines * 0.25 * ts;
                    String raw = labelText(body, false, t);
                    b.textLeft(left, y - h / 2, Z_TEXT, raw, ts, 3);
                    y -= h;
                }
                y -= SEC_GAP * sc;
            }
        }
        b.startAnimations();

        // Vista previa: se conserva mientras el panel siga siendo del mismo menú
        if (s.previewMenu != m) {
            HoloPreview first = m.preview;
            boolean panel = first != null;
            for (HoloMenu.Button x : all) {
                if (x.preview == null) continue;
                panel = true;
                if (first == null) first = x.preview;
                break;
            }
            s.previewMenu = m;
            s.previewPanel = panel;
            s.previewZoom = 1;
            s.previewPaused = false;
            buildPreview(s, first, animate);
        }

        buildDynamic(s, animate);
    }

    // =====================================================================
    // VISTA PREVIA (mob vanilla o modelo de BetterModel / ModelEngine + descripción)
    // =====================================================================

    private void clearPreview(HoloSession s) {
        clear(s.previewEntities);
        if (s.previewMob != null) {
            previewMobs.remove(s.previewMob.getUniqueId());
            if (s.previewMob.isValid()) s.previewMob.remove();
            s.previewMob = null;
        }
        if (s.previewModel != null) {
            try {
                if (s.previewModel instanceof HoloMegBridge.Handle h) HoloMegBridge.close(h);
                else HoloModelBridge.close(s.previewModel);
            } catch (Throwable ignored) {
            }
            s.previewModel = null;
        }
        s.previewLoc = null;
    }

    private void buildPreview(HoloSession s, HoloPreview pv, boolean animate) {
        clearPreview(s);
        s.preview = pv;
        s.previewAngle = 0;
        if (!s.previewPanel) return;

        HoloMenu m = s.menu;
        HoloMenu.Theme t = m.theme;
        Layout L = layout(m);
        double sc = L.s;
        double bd = BORDER * sc;
        double w = m.previewWidth * sc, h = m.previewHeight > 0 ? m.previewHeight * sc : L.ph;
        double pu = (m.previewRight ? 1 : -1) * (L.pw / 2 + 2 * bd + m.previewGap * sc + w / 2);
        double pv0 = m.previewOffsetY * sc;
        Builder b = new Builder(s, s.previewEntities, animate);

        if (!b.nine(t.panelTexture, pu, pv0, w + 2 * bd, h + 2 * bd, Z_PANEL, t.panelBorder * sc, 0)) {
            b.rect(pu, pv0, w + 2 * bd, h + 2 * bd, Z_PANEL_BORDER, t.border, t.corner * sc * 1.6, 0);
            b.rect(pu, pv0, w, h, Z_PANEL, t.background, t.corner * sc, 0);
        }

        double top = pv0 + h / 2 - L.pad, bottom = pv0 - h / 2 + L.pad;
        if (pv != null) {
            if (pv.title != null && !pv.title.isBlank()) {
                double ts = (Double.isNaN(pv.titleScale) ? pvTitleScale : pv.titleScale) * sc;
                b.text(pu, top - 0.21 * ts, Z_TEXT, pv.title, ts, w - 0.2 * sc, 1);
                top -= 0.48 * ts;
            }
            if (pv.description != null && !pv.description.isBlank()) {
                int lines = pv.description.split("\n", -1).length;
                double ds = (Double.isNaN(pv.descriptionScale) ? pvDescScale : pv.descriptionScale) * sc;
                double dh = lines * 0.25 * ds;
                b.text(pu, bottom + dh / 2, Z_TEXT, pv.description, ds, w - 0.2 * sc, 2);
                bottom += dh + 0.08 * sc;
            }
            double areaH = Math.max(0.3, top - bottom), areaW = w - 2 * L.pad;
            String error = null;
            if (pv.entity != null) {
                error = spawnMob(s, b, pv, pu, bottom, areaW, areaH, sc);
            } else if (pv.model != null && !pv.model.isBlank()) {
                error = spawnModel(s, b, pv, pu, bottom, areaW, areaH, sc);
            } else if (pv.item != null) {
                double size = Math.min(areaW, areaH) * 0.75 * pv.scale * s.previewZoom;
                b.item(pu + pv.offsetX * sc, bottom + areaH / 2 + pv.offsetY * sc, Z_ICON,
                        pv.item.build(s.player), size, 2);
            }
            if (error != null) b.text(pu, (top + bottom) / 2, Z_TEXT, error, 0.4 * sc, w - 0.2 * sc, 2);
        }
        b.startAnimations();
    }

    /** Mob quieto, mudo, invulnerable y oculto para todos (luego se enseña solo a un jugador). */
    private static <T extends Entity> Entity createMob(Location loc, Class<T> cls, HoloPreview pv) {
        return loc.getWorld().spawn(loc, cls, false, ent -> {
            ent.setPersistent(false);
            ent.setVisibleByDefault(false);
            ent.setSilent(true);
            ent.setInvulnerable(true);
            ent.setGravity(false);
            if (ent instanceof org.bukkit.entity.LivingEntity le) {
                le.setAI(false);
                le.setCollidable(false);
                le.setCanPickupItems(false);
                le.setRemoveWhenFarAway(false);
            }
            if (ent instanceof org.bukkit.entity.Ageable age) {
                if (pv.baby) age.setBaby();
                else age.setAdult();
            }
        });
    }

    /** Escala el mob para que quepa en el hueco; devuelve la escala aplicada (1 si no se pudo). */
    private static double fitScale(Entity e, HoloPreview pv, double areaW, double areaH) {
        double eh = Math.max(0.1, e.getHeight()), ew = Math.max(0.1, e.getWidth());
        double fit = (pv.fit ? Math.min(areaH * 0.9 / eh, areaW * 0.85 / ew) : 1.0) * pv.scale;
        fit = Math.max(0.0625, Math.min(16, fit));
        if (!(e instanceof org.bukkit.entity.LivingEntity le)) return 1;
        try {
            org.bukkit.attribute.Attribute attr = org.bukkit.Registry.ATTRIBUTE.get(org.bukkit.NamespacedKey.minecraft("scale"));
            if (attr == null) attr = org.bukkit.Registry.ATTRIBUTE.get(org.bukkit.NamespacedKey.minecraft("generic.scale"));
            org.bukkit.attribute.AttributeInstance in = attr == null ? null : le.getAttribute(attr);
            if (in == null) return 1;
            in.setBaseValue(fit);
            return in.getValue();
        } catch (Throwable t) {
            return 1;
        }
    }

    /**
     * Prueba sin jugador las vistas previas de un menú: hace aparecer cada mob y cada modelo
     * un instante en el spawn del mundo principal, mide, escala y lo quita. Para /holomenu probar.
     */
    public List<String> probar(String menuId) {
        List<String> out = new ArrayList<>();
        HoloMenu m = getMenu(menuId);
        if (m == null) {
            out.add("No existe el menú " + menuId);
            return out;
        }
        Map<String, HoloPreview> previews = new LinkedHashMap<>();
        if (m.preview != null) previews.put("(menú)", m.preview);
        for (HoloMenu.Button b : m.buttons) if (b.preview != null) previews.put(b.id, b.preview);
        if (previews.isEmpty()) {
            out.add("El menú " + m.id + " no tiene ninguna vista previa");
            return out;
        }
        Layout L = layout(m);
        double areaW = m.previewWidth * L.s - 2 * L.pad;
        double areaH = (m.previewHeight > 0 ? m.previewHeight * L.s : L.ph) - 2 * L.pad - 0.30 * L.s - 0.40 * L.s;
        out.add("Menú " + m.id + ": panel " + fmt(L.pw) + "x" + fmt(L.ph) + ", hueco del modelo "
                + fmt(areaW) + "x" + fmt(areaH) + " bloques");
        Location loc = Bukkit.getWorlds().get(0).getSpawnLocation().add(0.5, 3, 0.5);
        for (Map.Entry<String, HoloPreview> en : previews.entrySet()) {
            HoloPreview pv = en.getValue();
            String head = en.getKey() + " -> ";
            try {
                if (pv.entity != null) {
                    Class<? extends Entity> cls = pv.entity.getEntityClass();
                    Entity e = cls == null ? null : createMob(loc, cls, pv);
                    if (e == null || !e.isValid()) {
                        out.add(head + pv.entity + ": FALLA, no apareció (¿protección o mob no permitido?)");
                        if (e != null) e.remove();
                        continue;
                    }
                    double h0 = e.getHeight(), w0 = e.getWidth();
                    double fit = fitScale(e, pv, areaW, areaH);
                    out.add(head + pv.entity + ": OK, mide " + fmt(w0) + "x" + fmt(h0) + ", escala " + fmt(fit)
                            + " -> " + fmt(e.getWidth()) + "x" + fmt(e.getHeight())
                            + (e.isVisibleByDefault() ? ", ¡VISIBLE PARA TODOS!" : ", oculto para los demás"));
                    e.remove();
                } else if (pv.model != null && !pv.model.isBlank()) {
                    String engine = modelEngine(pv);
                    double maxH = pv.fit ? areaH * 0.9 : Double.MAX_VALUE;
                    out.add(head + "modelo " + pv.model + ": " + switch (engine) {
                        case "bettermodel" -> HoloModelBridge.probe(loc, pv.model, pv.animation, maxH, pv.scale);
                        case "modelengine" -> HoloMegBridge.probe(pv.model, pv.animation, maxH, pv.scale);
                        default -> "FALLA, " + engine;
                    });
                } else {
                    out.add(head + "FALLA, ni 'entity' ni 'model' válidos (¿nombre de mob mal escrito?)");
                }
            } catch (Throwable t) {
                out.add(head + "ERROR " + t);
            }
        }
        return out;
    }

    private static String fmt(double d) {
        return String.format(java.util.Locale.ROOT, "%.2f", d);
    }

    /** @return texto de error, o null si el mob apareció. */
    private String spawnMob(HoloSession s, Builder b, HoloPreview pv, double pu, double feetV,
                            double areaW, double areaH, double sc) {
        Class<? extends Entity> cls = pv.entity.getEntityClass();
        if (cls == null) return "&cNo se puede mostrar\n&7" + pv.entity.name();
        Entity e;
        try {
            e = createMob(b.at(pu, feetV, 0.4 * sc), cls, pv);
        } catch (Throwable t) {
            return "&cNo se puede mostrar\n&7" + pv.entity.name();
        }
        if (e == null || !e.isValid()) return "&cAquí no pueden\n&caparecer mobs";

        double eh = Math.max(0.1, e.getHeight()), ew = Math.max(0.1, e.getWidth());
        double fit = fitScale(e, pv, areaW, areaH);
        Location loc = b.at(pu + pv.offsetX * sc, feetV + (0.02 + pv.offsetY) * sc,
                ew * fit / 2 + (0.12 + pv.offsetZ) * sc);
        loc.setYaw(s.yaw + (float) pv.yaw);
        e.teleport(loc);
        if (e instanceof org.bukkit.entity.LivingEntity le) le.setBodyYaw(loc.getYaw());
        previewMobs.add(e.getUniqueId());
        s.player.showEntity(plugin, e);
        s.previewMob = e;
        s.previewLoc = loc;
        return null;
    }

    private String spawnModel(HoloSession s, Builder b, HoloPreview pv, double pu, double feetV,
                              double areaW, double areaH, double sc) {
        String engine = modelEngine(pv);
        if (!engine.equals("bettermodel") && !engine.equals("modelengine")) return "&c" + engine;
        try {
            double maxH = pv.fit ? areaH * 0.9 : Double.MAX_VALUE;
            double userScale = pv.scale;
            // Con el .bbmodel se mide el modelo entero (alas, cola...) y se ajusta por alto y por ancho
            ModelSize.Size size = pv.fit ? ModelSize.of(pv.model) : null;
            if (size != null && size.height() > 0.05) {
                double fit = Math.min(areaH * 0.9 / size.height(), areaW * 1.1 / Math.max(0.05, size.width()));
                userScale = Math.min(1.0, fit) * pv.scale;
                maxH = Double.MAX_VALUE;
            }
            userScale *= s.previewZoom;
            // centrado en vertical dentro del hueco (si cabe); offset-y lo mueve a mano
            double lift = 0;
            if (size != null) {
                double modelH = size.height() * userScale;
                if (modelH < areaH) lift = (areaH - modelH) / 2;
            }
            Location loc = b.at(pu + pv.offsetX * sc, feetV + lift + (0.02 + pv.offsetY) * sc, (0.45 + pv.offsetZ) * sc);
            loc.setYaw(s.yaw + (float) pv.yaw);
            Object tracker = engine.equals("modelengine")
                    ? HoloMegBridge.spawn(s.player, loc, pv.model, pv.animation, maxH, userScale)
                    : HoloModelBridge.spawn(s.player, loc, pv.model, pv.animation, maxH, userScale);
            if (tracker == null) return "&cModelo no encontrado\n&7" + pv.model;
            s.previewModel = tracker;
            s.previewLoc = loc;
            return null;
        } catch (Throwable t) {
            plugin.getLogger().warning("No se pudo mostrar el modelo " + pv.model + ": " + t);
            return "&cError con el modelo\n&7" + pv.model;
        }
    }

    /**
     * Motor del modelo de una vista previa: "bettermodel", "modelengine" o un texto de error.
     * Con engine: auto se usa BetterModel si tiene ese modelo; si no, ModelEngine.
     */
    private static String modelEngine(HoloPreview pv) {
        boolean bm = Bukkit.getPluginManager().isPluginEnabled("BetterModel");
        boolean meg = Bukkit.getPluginManager().isPluginEnabled("ModelEngine");
        switch (pv.engine == null ? "auto" : pv.engine) {
            case "bettermodel", "bm" -> {
                return bm ? "bettermodel" : "Falta BetterModel";
            }
            case "modelengine", "meg" -> {
                return meg ? "modelengine" : "Falta ModelEngine";
            }
            default -> {
                if (bm) {
                    try {
                        if (HoloModelBridge.exists(pv.model)) return "bettermodel";
                    } catch (Throwable ignored) {
                    }
                }
                if (meg) {
                    try {
                        if (HoloMegBridge.exists(pv.model)) return "modelengine";
                    } catch (Throwable ignored) {
                    }
                }
                if (!bm && !meg) return "Falta BetterModel o ModelEngine";
                return "Modelo no encontrado";
            }
        }
    }

    /** Gira el mob / modelo de la vista previa. */
    private void tickPreview(HoloSession s, int now) {
        HoloPreview pv = s.preview;
        if (pv == null || s.previewLoc == null) return;
        if (s.previewMob != null) {
            if (!s.previewMob.isValid()) {
                previewMobs.remove(s.previewMob.getUniqueId());
                s.previewMob = null;
                return;
            }
            if (s.previewMob.getFireTicks() > 0) s.previewMob.setFireTicks(0);
        }
        double rotate = Double.isNaN(pv.rotate) ? pvRotate : pv.rotate;
        if (rotate == 0 || s.previewPaused) return;
        s.previewAngle = (s.previewAngle + rotate) % 360;
        if (s.previewMob == null && now % 2 != 0) return;
        applyPreviewYaw(s);
    }

    /** Aplica previewAngle al mob / modelo de la vista previa. */
    private void applyPreviewYaw(HoloSession s) {
        HoloPreview pv = s.preview;
        if (pv == null || s.previewLoc == null) return;
        float yaw = Location.normalizeYaw(s.yaw + (float) (pv.yaw + s.previewAngle));
        if (s.previewMob != null) {
            s.previewMob.setRotation(yaw, 0);
            if (s.previewMob instanceof org.bukkit.entity.LivingEntity le) le.setBodyYaw(yaw);
        } else if (s.previewModel != null) {
            Location loc = s.previewLoc.clone();
            loc.setYaw(yaw);
            try {
                if (s.previewModel instanceof HoloMegBridge.Handle h) HoloMegBridge.move(h, loc);
                else HoloModelBridge.move(s.previewModel, loc);
            } catch (Throwable ignored) {
            }
        }
    }

    /** Mob de una vista previa: no se le puede pegar, montar, comerciar ni fijar como objetivo. */
    public boolean isPreviewMob(Entity e) {
        return e != null && previewMobs.contains(e.getUniqueId());
    }

    private void buildDynamic(HoloSession s, boolean animate) {
        clear(s.dynamicEntities);
        s.hits.clear();
        s.hovered = null;

        HoloMenu m = s.menu;
        HoloMenu.Theme t = m.theme;
        Layout L = layout(m);
        double sc = L.s;
        Builder b = new Builder(s, s.dynamicEntities, animate);

        // ---------------- Rejilla de botones ----------------
        double gridTop = L.ph / 2 - L.pad - SUB_H * sc - (L.textH() > 0 ? L.textH() + L.gap : 0);
        double gridLeft = -L.gridW / 2;
        List<HoloMenu.Button> buttons = s.pages.isEmpty() ? List.of() : s.pages.get(s.page);
        int i = 0;
        for (HoloMenu.Button btn : buttons) {
            int span = Math.min(btn.span, m.columns);
            double w = span * L.cell + (span - 1) * L.gap;
            double h = L.cell;
            double u = gridLeft + btn.layoutCol * (L.cell + L.gap) + w / 2;
            double v = gridTop - btn.layoutRow * (L.cell + L.gap) - h / 2;
            boolean ok = allowed(s.player, btn.permission);
            String tip = ok ? btn.tooltip
                    : (btn.noPermissionTooltip != null ? btn.noPermissionTooltip : "&cNo tienes permiso para esto");
            int delay = 2 + i / 2;
            ItemStack stack = btn.stack != null ? btn.stack : (btn.icon != null ? btn.icon.build(s.player) : null);
            double iconScale = btn.icon != null ? btn.icon.scale : 1.0;
            String label = btn.name;
            boolean disabled = !ok, dim = false;
            Component tipC = btn.tooltipC;
            HoloLook look = ok ? look(s.player, btn.live) : null;
            if (look != null) {
                if (look.icon() != null) stack = look.icon();
                if (look.label() != null) label = look.label();
                if (look.tooltip() != null) tip = look.tooltip();
                if (look.tooltipC() != null) tipC = look.tooltipC();
                disabled = look.disabled();
                dim = look.dim();
            }
            HoloSession.Hit hit = button(b, s, u, v, w, h, stack, iconScale, label, disabled, tip, delay, dim);
            hit.button = btn;
            hit.tooltipC = tipC;
            if (look != null) {
                hit.live = btn.live;
                hit.liveSig = look.signature();
            }
            i++;
        }

        // ---------------- Pie: páginas / volver / cerrar ----------------
        double footV = -L.ph / 2 + L.pad + FOOT_H * sc / 2;
        double footH = FOOT_H * sc;
        int pages = Math.max(1, s.pages.size());
        int fd = 3 + buttons.size() / 2;

        double sideRoom = L.pw / 2 - L.pad - (pages > 1 ? 0.80 * sc : 0);
        boolean compact = sideRoom < 0.85 * sc + 0.05 * sc;
        double sideW = compact ? 0.36 * sc : 0.85 * sc;

        if (pages > 1) {
            String dots = buildDots(s.page, pages);
            String txt = pageFormat.replace("{page}", String.valueOf(s.page + 1))
                    .replace("{pages}", String.valueOf(pages)) + "\n" + dots;
            b.text(0, footV, Z_TEXT, txt, 0.5 * sc, 1.0 * sc, fd);

            double arrowW = 0.36 * sc;
            HoloSession.Hit prev = button(b, s, -0.62 * sc, footV, arrowW, footH, null, 1, prevLabel,
                    s.page == 0, "&7Página anterior", fd, false);
            prev.system = "prev";
            HoloSession.Hit next = button(b, s, 0.62 * sc, footV, arrowW, footH, null, 1, nextLabel,
                    s.page >= pages - 1, "&7Página siguiente", fd, false);
            next.system = "next";
        }

        if (!s.history.isEmpty() || (m.back != null && getMenu(m.back) != null)) {
            double u = -L.pw / 2 + L.pad + sideW / 2;
            HoloSession.Hit back = button(b, s, u, footV, sideW, footH, null, 1,
                    compact ? backLabelShort : backLabel, false, "&7Volver al menú anterior", fd, false);
            back.system = "back";
        }
        double cu = L.pw / 2 - L.pad - sideW / 2;
        HoloSession.Hit close = button(b, s, cu, footV, sideW, footH, null, 1,
                compact ? closeLabelShort : closeLabel, false, "&7Cerrar el menú", fd, false);
        close.system = "close";
        previewControls(s, b, L);

        b.startAnimations();
    }

    // ---------------- Vista previa: animación, giro y zoom ----------------

    private void playPreviewAnimation(HoloSession s, String anim) {
        boolean ok = false;
        try {
            if (s.previewModel instanceof HoloMegBridge.Handle h) ok = HoloMegBridge.playOnce(h, anim);
            else if (s.previewModel != null) ok = HoloModelBridge.playOnce(s.previewModel, anim);
        } catch (Throwable ignored) {
        }
        if (!ok) s.player.sendActionBar(HoloText.parse("&7Este modelo no tiene la animación &f" + anim, s.player));
    }

    private void rotatePreview(HoloSession s, double degrees) {
        s.previewPaused = true;
        s.previewAngle = (s.previewAngle + degrees) % 360;
        applyPreviewYaw(s);
    }

    private void zoomPreview(HoloSession s, double factor) {
        if (s.preview == null) return;
        double z = Math.max(0.3, Math.min(3.0, s.previewZoom * factor));
        if (z == s.previewZoom) return;
        s.previewZoom = z;
        double angle = s.previewAngle;
        buildPreview(s, s.preview, false);
        s.previewAngle = angle;
        applyPreviewYaw(s);
    }

    private static double parseDouble(String t, double def) {
        try {
            return Double.parseDouble(t.trim());
        } catch (Exception e) {
            return def;
        }
    }

    /** Botones ◀ ▶ + - en el lado interior del panel de vista previa (preview-controls: true). */
    private void previewControls(HoloSession s, Builder b, Layout L) {
        HoloMenu m = s.menu;
        HoloPreview pv = s.preview;
        if (!m.previewControls || !s.previewPanel || pv == null
                || (pv.model == null && pv.entity == null && pv.item == null)) return;
        double sc = L.s();
        double bd = BORDER * sc;
        double w = m.previewWidth * sc, h = m.previewHeight > 0 ? m.previewHeight * sc : L.ph();
        double side = m.previewRight ? 1 : -1;
        double pu = side * (L.pw() / 2 + 2 * bd + m.previewGap * sc + w / 2);
        double pv0 = m.previewOffsetY * sc;
        double bw = 0.24 * sc, gap = 0.05 * sc;
        double u = pu - side * (w / 2 - L.pad() * 0.7 - bw / 2);
        double top = pv0 + h / 2 - L.pad() - bw / 2;
        String[][] ctl = {{"pv-rotl", "◀", "&7Girar"}, {"pv-rotr", "▶", "&7Girar"},
                {"pv-zin", "+", "&7Acercar"}, {"pv-zout", "-", "&7Alejar"}};
        for (int i = 0; i < ctl.length; i++) {
            if (pv.item != null && pv.model == null && pv.entity == null && i < 2) continue; // un item no gira
            HoloSession.Hit hit = button(b, s, u, top - i * (bw + gap), bw, bw, null, 1, ctl[i][1], false, ctl[i][2], 3, false);
            hit.system = ctl[i][0];
        }
    }

    private String buildDots(int page, int pages) {
        if (pages > 12) return "";
        StringBuilder sb = new StringBuilder();
        for (int p = 0; p < pages; p++) {
            if (p > 0) sb.append(' ');
            sb.append(p == page ? dotActive : dotInactive);
        }
        return sb.toString();
    }

    private HoloSession.Hit button(Builder b, HoloSession s, double u, double v, double w, double h,
                                   ItemStack icon, double iconScale, String label, boolean disabled,
                                   String tooltip, int delay, boolean dim) {
        HoloMenu.Theme t = s.menu.theme;
        double sc = s.menu.scale;
        double bb = BTN_BORDER * sc;
        HoloSession.Hit hit = new HoloSession.Hit();
        hit.u = u;
        hit.v = v;
        hit.w = w;
        hit.h = h;
        hit.disabled = disabled;
        hit.dim = dim;
        hit.tooltip = tooltip;

        boolean grey = disabled || dim;
        hit.border.addAll(b.rect(u, v, w, h, Z_BTN_BORDER, grey ? t.disabled : t.buttonBorder, t.corner * sc, delay));
        hit.fill.addAll(b.rect(u, v, w - 2 * bb, h - 2 * bb, Z_BTN, grey ? t.disabled : t.button, t.corner * sc * 0.8, delay));

        String text = labelText(label, disabled, t);

        if (icon != null) {
            double size = Math.min(h * 0.48, w * 0.6) * iconScale;
            hit.icon = b.item(u, v + h * 0.10, Z_ICON, icon, size, delay);
            hit.iconNormal = iconTransform(size, 0);
            hit.labelScale = 0.42 * sc;
            hit.labelMaxW = w - 0.08 * sc;
            if (!text.isEmpty()) {
                hit.label = b.text(u, v - h / 2 + 0.105 * sc, Z_TEXT, text, hit.labelScale, hit.labelMaxW, delay);
            }
        } else if (!text.isEmpty()) {
            hit.labelScale = Math.min(0.62 * sc, (h - 0.06 * sc) / 0.25);
            hit.labelMaxW = w - 0.08 * sc;
            hit.label = b.text(u, v, Z_TEXT, text, hit.labelScale, hit.labelMaxW, delay);
        }
        hit.labelRaw = text;
        s.hits.add(hit);
        return hit;
    }

    private static String labelText(String label, boolean disabled, HoloMenu.Theme t) {
        String text = (label == null ? "" : label);
        if (!text.isEmpty() && !text.startsWith("&") && !text.startsWith("<") && !text.startsWith("§")) {
            text = (disabled ? "&8" : t.text) + text;
        }
        return text;
    }

    /** Transformación de un texto centrado que cabe en maxWidth. */
    private static Transformation textTransform(String raw, Player p, double scale, double maxWidth) {
        String plain = HoloText.plain(raw, p);
        boolean bold = raw.contains("&l") || raw.contains("<b") || raw.contains("<bold");
        double width = HoloText.estimateWidth(plain, bold);
        double sc = scale;
        if (maxWidth > 0 && width * sc > maxWidth) sc = maxWidth / width;
        int lines = Math.max(1, plain.split("\n", -1).length);
        float fs = (float) sc;
        float height = (float) ((lines * 10 - 1) * 0.025 * sc);
        return new Transformation(
                new Vector3f(-0.0125f * fs, -height / 2f, 0f),
                new Quaternionf(), new Vector3f(fs, fs, fs), new Quaternionf());
    }

    /**
     * Vuelve a leer el estado de los botones "live" (kits, cajas, mascotas) y los actualiza.
     * Si sólo cambia el texto/icono se actualiza en sitio; si cambia si se puede pulsar se redibuja.
     */
    public void refreshLive(Player p) {
        HoloSession s = sessions.get(p.getUniqueId());
        if (s != null && !s.closed) refreshLive(s);
    }

    private void refreshLive(HoloSession s) {
        HoloMenu.Theme t = s.menu.theme;
        boolean rebuild = false;
        for (HoloSession.Hit h : s.hits) {
            if (h.live == null) continue;
            HoloLook look = look(s.player, h.live);
            if (look == null) continue;
            String sig = look.signature();
            if (sig.equals(h.liveSig)) continue;
            h.liveSig = sig;
            if (look.disabled() != h.disabled || look.dim() != h.dim
                    || (look.icon() == null) != (h.icon == null)) {
                rebuild = true;
                break;
            }
            if (look.tooltip() != null) h.tooltip = look.tooltip();
            if (look.tooltipC() != null) h.tooltipC = look.tooltipC();
            if (look.icon() != null && h.icon != null && h.icon.isValid()) h.icon.setItemStack(look.icon());
            if (look.label() != null && h.label != null && h.label.isValid()) {
                String text = labelText(look.label(), h.disabled, t);
                if (!text.equals(h.labelRaw)) {
                    h.labelRaw = text;
                    h.label.text(HoloText.parse(text, s.player));
                    h.label.setTransformation(textTransform(text, s.player, h.labelScale, h.labelMaxW));
                }
            }
            if (h == s.hovered) s.lastActionbarTick = -1000;
        }
        if (rebuild) {
            int page = s.page;
            buildAll(s, false);
            if (s.page != page) {
                s.page = Math.max(0, Math.min(page, s.pages.size() - 1));
                buildDynamic(s, false);
            }
        }
    }

    private void scheduleRefresh(HoloSession s) {
        for (long d : new long[]{3L, 12L, 30L}) {
            Bukkit.getScheduler().runTaskLater(plugin, () -> {
                if (!s.closed && sessions.get(s.player.getUniqueId()) == s) refreshLive(s);
            }, d);
        }
    }

    // =====================================================================
    // TICK: hover, tooltip, cierre automático
    // =====================================================================

    private void tick() {
        if (sessions.isEmpty()) return;
        int now = Bukkit.getCurrentTick();

        for (HoloSession s : new ArrayList<>(sessions.values())) {
            Player p = s.player;
            if (!p.isOnline() || p.isDead() || p.getWorld() != s.world) {
                close(p, false);
                continue;
            }
            // Con vista previa (o stay-open: true) el menú no se cierra solo: solo al agacharse,
            // con el botón Cerrar o si el jugador se va muy lejos.
            boolean stay = s.menu.stayOpen != null ? s.menu.stayOpen : (s.previewPanel && pvStayOpen);
            double maxDist = stay ? Math.max(closeDistance, pvMaxDistance) : closeDistance;
            if (p.getLocation().distanceSquared(s.origin) > maxDist * maxDist) {
                close(p, true);
                continue;
            }
            if (!stay && timeoutTicks > 0 && now - s.openedTick > timeoutTicks) {
                close(p, true);
                continue;
            }

            if (now - s.lastLiveTick >= liveRefreshTicks) {
                s.lastLiveTick = now;
                for (HoloSession.Hit h : s.hits) {
                    if (h.live != null) {
                        refreshLive(s);
                        break;
                    }
                }
                if (s.closed) continue;
            }

            tickPreview(s, now);

            HoloSession.Hit hit = raycast(s);
            if (hit != s.hovered) {
                setHover(s, s.hovered, false);
                setHover(s, hit, true);
                s.hovered = hit;
                if (hit != null && hit.button != null && hit.button.preview != null
                        && hit.button.preview != s.preview) {
                    buildPreview(s, hit.button.preview, false);
                }
                if (hit != null) play(p, hoverSound);
                s.lastActionbarTick = -1000;
            }
            if (now - s.lastActionbarTick >= 30) {
                s.lastActionbarTick = now;
                String bar;
                if (s.hovered != null && s.hovered.tooltipC != null) {
                    p.sendActionBar(s.hovered.tooltipC);
                    continue;
                }
                if (s.hovered != null && s.hovered.tooltip != null && !s.hovered.tooltip.isBlank()) {
                    bar = s.hovered.tooltip;
                } else {
                    bar = s.menu.hint != null ? s.menu.hint : hint;
                }
                p.sendActionBar(HoloText.parse(bar, p));
            }
        }
    }

    private HoloSession.Hit raycast(HoloSession s) {
        Location eye = s.player.getEyeLocation();
        Vector e = eye.toVector();
        Vector d = eye.getDirection();
        double denom = d.dot(s.normal);
        if (denom > -1.0E-4) return null; // mirando hacia otro lado
        double tt = s.center.clone().subtract(e).dot(s.normal) / denom;
        if (tt <= 0 || tt > 12) return null;
        Vector hitPoint = e.add(d.multiply(tt));
        Vector rel = hitPoint.subtract(s.center);
        double u = rel.dot(s.right);
        double v = rel.getY();
        for (HoloSession.Hit h : s.hits) {
            if (h.contains(u, v)) return h;
        }
        return null;
    }

    private void setHover(HoloSession s, HoloSession.Hit h, boolean on) {
        if (h == null) return;
        HoloMenu.Theme t = s.menu.theme;
        if (!h.disabled && !h.dim) {
            for (TextDisplay d : h.fill) if (d.isValid()) d.setBackgroundColor(on ? t.buttonHover : t.button);
            for (TextDisplay d : h.border) if (d.isValid()) d.setBackgroundColor(on ? t.buttonHoverBorder : t.buttonBorder);
        }
        if (h.icon != null && h.icon.isValid() && h.iconNormal != null) {
            float base = h.iconNormal.getScale().x();
            Transformation tr = on && !h.disabled
                    ? iconTransform(base * 1.28, 0.05 * s.menu.scale)
                    : h.iconNormal;
            h.icon.setInterpolationDelay(0);
            h.icon.setInterpolationDuration(3);
            h.icon.setTransformation(tr);
        }
        if (on) moveClicker(s, h);
    }

    /** Una Interaction invisible que sigue al botón mirado para captar el clic derecho con la mano vacía. */
    private void moveClicker(HoloSession s, HoloSession.Hit h) {
        Vector p = s.center.clone()
                .add(s.right.clone().multiply(h.u))
                .add(new Vector(0, h.v - h.h / 2, 0))
                .add(s.normal.clone().multiply(0.02));
        Location loc = p.toLocation(s.world);
        float size = (float) Math.max(0.2, Math.min(h.w, h.h));
        if (s.clicker == null || !s.clicker.isValid()) {
            s.clicker = s.world.spawn(loc, Interaction.class, i -> {
                i.setPersistent(false);
                i.setVisibleByDefault(false);
                i.setResponsive(true);
                i.setInteractionWidth(size);
                i.setInteractionHeight((float) h.h);
            });
            s.player.showEntity(plugin, s.clicker);
        } else {
            s.clicker.teleport(loc);
            s.clicker.setInteractionWidth(size);
            s.clicker.setInteractionHeight((float) h.h);
        }
    }

    public boolean isClicker(Player p, Entity e) {
        HoloSession s = sessions.get(p.getUniqueId());
        return s != null && s.clicker != null && s.clicker.equals(e);
    }

    /** @return true si el jugador está mirando un botón (el evento debe cancelarse). */
    public boolean isHovering(Player p) {
        HoloSession s = sessions.get(p.getUniqueId());
        return s != null && s.hovered != null;
    }

    // =====================================================================
    // CLIC
    // =====================================================================

    /** @return true si el clic lo ha consumido el menú. */
    public boolean click(Player p) {
        HoloSession s = sessions.get(p.getUniqueId());
        if (s == null) return false;
        HoloSession.Hit h = raycast(s);
        if (h == null) return false;

        int now = Bukkit.getCurrentTick();
        if (now - s.lastClickTick < 4) return true; // anti doble-clic (swing + interact)
        s.lastClickTick = now;

        if (h.disabled) {
            play(p, denySound);
            p.sendActionBar(HoloText.parse(h.tooltip, p));
            return true;
        }
        play(p, clickSound);

        if (h.system != null) {
            switch (h.system) {
                case "prev" -> changePage(s, s.page - 1);
                case "next" -> changePage(s, s.page + 1);
                case "back" -> back(s);
                case "close" -> close(p, true);
                case "pv-rotl" -> rotatePreview(s, -45);
                case "pv-rotr" -> rotatePreview(s, 45);
                case "pv-zin" -> zoomPreview(s, 1.25);
                case "pv-zout" -> zoomPreview(s, 0.8);
                default -> {
                }
            }
            return true;
        }
        if (h.button != null) {
            if (fireClick(p, s.menu, h.button, false)) return true;
            runActions(s, h.button.actions);
            if (!s.closed) scheduleRefresh(s);
        }
        return true;
    }

    private void changePage(HoloSession s, int page) {
        int max = Math.max(1, s.pages.size()) - 1;
        int np = Math.max(0, Math.min(max, page));
        if (np == s.page) return;
        s.page = np;
        play(s.player, pageSound);
        buildDynamic(s, true);
    }

    private void back(HoloSession s) {
        String[] prev = s.history.pollLast();
        if (prev == null && s.menu.back != null) prev = new String[]{s.menu.back, "0"};
        if (prev == null) {
            close(s.player, true);
            return;
        }
        HoloMenu m = resolveMenu(s.player, prev[0]);
        if (m == null) {
            close(s.player, true);
            return;
        }
        s.menu = m;
        s.page = parseInt(prev[1]);
        play(s.player, pageSound);
        buildAll(s, true);
    }

    private void openInside(HoloSession s, String id, boolean pushHistory) {
        HoloMenu m = resolveMenu(s.player, id);
        if (m == null) {
            s.player.sendMessage(HoloText.parse("&cMenú 3D no encontrado: &f" + id, s.player));
            return;
        }
        if (m.permission != null && !s.player.hasPermission(m.permission)) {
            play(s.player, denySound);
            s.player.sendActionBar(HoloText.parse("&cNo tienes permiso para abrir este menú", s.player));
            return;
        }
        if (fireOpen(s.player, m, false)) return;
        if (pushHistory) s.history.addLast(new String[]{s.menu.id, String.valueOf(s.page)});
        s.menu = m;
        s.page = 0;
        buildAll(s, true);
        runPlainActions(s, m.openActions);
    }

    private void runActions(HoloSession s, List<String> actions) {
        if (actions == null) return;
        Player p = s.player;
        for (String raw : actions) {
            if (raw == null || raw.isBlank()) continue;
            if (s.closed) {
                // el menú se cerró con [close]: el resto de acciones se ejecutan igual
                if (!runIntegrationAction(p, raw.trim())) runPlain(p, raw);
                continue;
            }
            String a = raw.trim();
            String low = a.toLowerCase();
            if (low.equals("[close]")) {
                close(p, true);
            } else if (low.equals("[next]")) {
                changePage(s, s.page + 1);
            } else if (low.equals("[prev]")) {
                changePage(s, s.page - 1);
            } else if (low.startsWith("[page]")) {
                changePage(s, parseInt(a.substring(6).trim()) - 1);
            } else if (low.equals("[back]")) {
                back(s);
            } else if (low.startsWith("[open]")) {
                openInside(s, HoloText.placeholders(a.substring(6).trim(), p), true);
            } else if (low.startsWith("[preview-anim]")) {
                playPreviewAnimation(s, a.substring(14).trim());
            } else if (low.startsWith("[preview-rotate]")) {
                rotatePreview(s, parseDouble(a.substring(16).trim(), 45));
            } else if (low.startsWith("[preview-zoom]")) {
                zoomPreview(s, parseDouble(a.substring(14).trim(), 1.25));
            } else if (low.startsWith("[replace]")) {
                // como [open] pero sin guardar el panel actual en el historial (pasar de página en una wiki)
                openInside(s, HoloText.placeholders(a.substring(9).trim(), p), false);
            } else if (low.equals("[refresh]")) {
                refreshLive(s);
            } else if (!runIntegrationAction(p, a)) {
                runPlain(p, a);
            }
        }
    }

    private void runPlainActions(HoloSession s, List<String> actions) {
        runPlainActions(s.player, actions);
    }

    private void runPlainActions(Player p, List<String> actions) {
        if (actions == null) return;
        for (String a : actions) runPlain(p, a);
    }

    /** "[kit-claim] vip", "[crate-open] legendaria", "[pet-toggle] <id>"... */
    private boolean runIntegrationAction(Player p, String a) {
        if (!a.startsWith("[")) return false;
        int end = a.indexOf(']');
        if (end < 0) return false;
        String tag = a.substring(1, end).toLowerCase();
        int dash = tag.indexOf('-');
        if (dash <= 0) return false;
        String arg = HoloText.placeholders(a.substring(end + 1).trim(), p);
        HoloIntegration in = integrationByPrefix(tag.substring(0, dash));
        try {
            if (in != null && in.action(p, tag, arg)) return true;
            // etiquetas que no llevan el prefijo de su integración ([mision-start] -> QsClan)
            for (HoloIntegration other : integrations.values()) {
                if (other != in && other.action(p, tag, arg)) return true;
            }
            return false;
        } catch (Throwable t) {
            plugin.getLogger().warning("Error en acción " + tag + ": " + t);
            return true;
        }
    }

    private void runPlain(Player p, String action) {
        String a = action.trim();
        if (!a.startsWith("[")) a = "[command] " + a;
        int end = a.indexOf(']');
        if (end > 0) {
            String type = a.substring(1, end).toLowerCase();
            String data = a.substring(end + 1).trim();
            if ((type.equals("command") || type.equals("console")) && data.startsWith("/")) {
                a = "[" + type + "] " + data.substring(1);
            }
        }
        ActionContext ctx = new ActionContext(plugin, p, p);
        ctx.addPlaceholder("%player%", p.getName());
        ActionExecutor.execute(ctx, List.of(a));
    }

    // =====================================================================
    // UTILIDADES
    // =====================================================================

    // ---------------- para los formularios de Bedrock ----------------

    /** Botones del menú: los automáticos (source) + los del YAML. */
    List<HoloMenu.Button> collectButtons(Player p, HoloMenu m) {
        List<HoloMenu.Button> all = new ArrayList<>();
        if (m.source != null) {
            HoloIntegration in = integrations.get(m.source.toLowerCase());
            if (in == null) in = integrationByPrefix(m.source);
            if (in != null) {
                try {
                    all.addAll(in.source(p, m.sourceOptions));
                } catch (Throwable t) {
                    plugin.getLogger().warning("Error generando botones de " + m.source + ": " + t);
                }
            }
        }
        all.addAll(m.buttons);
        return all;
    }

    HoloLook lookFor(Player p, String live) {
        return look(p, live);
    }

    boolean runIntegration(Player p, String action) {
        return runIntegrationAction(p, action);
    }

    void runPlainAction(Player p, String action) {
        runPlain(p, action);
    }

    void runOpenActions(Player p, HoloMenu m) {
        runPlainActions(p, m.openActions);
    }

    void playDeny(Player p) {
        play(p, denySound);
    }

    static boolean allowed(Player p, String perm) {
        return perm == null || perm.isBlank() || p.hasPermission(perm);
    }

    private static int parseInt(String s) {
        try {
            return Integer.parseInt(s.trim());
        } catch (Exception e) {
            return 0;
        }
    }

    @SuppressWarnings("deprecation")
    private void play(Player p, String spec) {
        if (spec == null || spec.isBlank() || spec.equalsIgnoreCase("none")) return;
        String[] parts = spec.split(":");
        float vol = 1f, pitch = 1f;
        String name = parts[0];
        int idx = 1;
        // admite "minecraft:ui.button.click:1:1"
        if (parts.length > 1 && parts[0].equalsIgnoreCase("minecraft")) {
            name = parts[0] + ":" + parts[1];
            idx = 2;
        }
        try {
            if (parts.length > idx) vol = Float.parseFloat(parts[idx]);
            if (parts.length > idx + 1) pitch = Float.parseFloat(parts[idx + 1]);
        } catch (NumberFormatException ignored) {
        }
        try {
            if (name.contains(".") || name.contains(":")) {
                p.playSound(p.getLocation(), name.toLowerCase(), vol, pitch);
            } else {
                p.playSound(p.getLocation(), Sound.valueOf(name.toUpperCase()), vol, pitch);
            }
        } catch (Throwable ignored) {
        }
    }

    private static boolean isBedrock(Player p) {
        if (!Bukkit.getPluginManager().isPluginEnabled("floodgate")) return false;
        try {
            Class<?> api = Class.forName("org.geysermc.floodgate.api.FloodgateApi");
            Object inst = api.getMethod("getInstance").invoke(null);
            return (boolean) api.getMethod("isFloodgatePlayer", UUID.class).invoke(inst, p.getUniqueId());
        } catch (Throwable t) {
            return false;
        }
    }
}
