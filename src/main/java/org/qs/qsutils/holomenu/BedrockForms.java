package org.qs.qsutils.holomenu;

import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.geysermc.cumulus.form.SimpleForm;
import org.geysermc.cumulus.util.FormImage;
import org.geysermc.floodgate.api.FloodgateApi;
import org.qs.qsutils.holomenu.integration.HoloLook;

import java.io.File;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Deque;
import java.util.List;
import java.util.Map;
import java.util.Properties;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Los mismos menús de holomenus.yml pero para jugadores de Bedrock (Geyser/Floodgate):
 * se envían como formulario. El título lleva una marca invisible ({@link #marker}) para que el
 * resource pack de Bedrock "QsHoloForms" lo dibuje como panel en cuadrícula (si no está, se ve
 * como un formulario normal con iconos).
 *
 * Sólo se carga si Floodgate está activo.
 */
final class BedrockForms {

    private static final LegacyComponentSerializer LEGACY = LegacyComponentSerializer.legacySection();

    private final HoloMenuManager mgr;
    private final Map<UUID, State> states = new ConcurrentHashMap<>();
    private final Properties icons = new Properties();

    String marker = "§q§s§q";
    String defaultIcon = "";
    String backLabel = "&e↩ &fVolver";
    String closeLabel = "&c✖ &fCerrar";
    String backIcon = "textures/ui/arrow_left";
    String closeIcon = "textures/ui/cancel";
    boolean secondLine = true;

    private static final class State {
        HoloMenu menu;
        final Deque<String> history = new ArrayDeque<>();
        boolean closed;
        int token;
    }

    BedrockForms(HoloMenuManager mgr) {
        this.mgr = mgr;
        try (InputStream in = mgr.getPlugin().getResource("bedrock/bedrock_icons.properties")) {
            if (in != null) icons.load(new InputStreamReader(in, StandardCharsets.UTF_8));
        } catch (Exception ignored) {
        }
    }

    /** Marca invisible con el tema del pack cuyo borde se parece más al del menú. */
    private String themeMarker(HoloMenu.Theme t) {
        if (t == null) return "";
        BedrockPack.Result pack = BedrockPack.last();
        String byName = t.name == null ? null : pack.themeLetters().get(t.name);
        if (byName != null) return "§t§" + byName + "§t";
        Map<String, int[]> packThemes = pack.letterBorders();
        if (t.border == null || packThemes.isEmpty()) return "";
        String best = null;
        long bestD = Long.MAX_VALUE;
        for (Map.Entry<String, int[]> e : packThemes.entrySet()) {
            int[] c = e.getValue();
            long dr = c[0] - t.border.getRed(), dg = c[1] - t.border.getGreen(), db = c[2] - t.border.getBlue();
            long d = dr * dr + dg * dg + db * db;
            if (d < bestD) {
                bestD = d;
                best = e.getKey();
            }
        }
        return "§t§" + best + "§t";
    }

    void configure(ConfigurationSection s) {
        if (s == null) return;
        marker = s.getString("marker", marker);
        defaultIcon = s.getString("default-icon", defaultIcon);
        backLabel = s.getString("back-label", backLabel);
        closeLabel = s.getString("close-label", closeLabel);
        backIcon = s.getString("back-icon", backIcon);
        closeIcon = s.getString("close-icon", closeIcon);
        secondLine = s.getBoolean("show-description", secondLine);
        ConfigurationSection ic = s.getConfigurationSection("icons");
        if (ic != null) {
            for (String k : ic.getKeys(false)) {
                String key = k.toLowerCase().startsWith("nexo.") ? k.toLowerCase() : k.toUpperCase();
                icons.setProperty(key, ic.getString(k, ""));
            }
        }
    }

    // =====================================================================

    void open(Player p, HoloMenu menu) {
        State st = new State();
        st.menu = menu;
        states.put(p.getUniqueId(), st);
        show(p, st);
    }

    void markClosed(Player p) {
        State st = states.remove(p.getUniqueId());
        if (st != null) st.closed = true;
    }

    void forget(UUID id) {
        states.remove(id);
    }

    private record Entry(HoloMenu.Button button, boolean disabled, String tooltip, String system) {
    }

    private void show(Player p, State st) {
        HoloMenu m = st.menu;
        List<HoloMenu.Button> pinned = new ArrayList<>();
        List<HoloMenu.Button> normal = new ArrayList<>();
        for (HoloMenu.Button b : mgr.collectButtons(p, m)) {
            if (b.hideWithoutPermission && !HoloMenuManager.allowed(p, b.permission)) continue;
            (b.pinned ? pinned : normal).add(b);
        }
        pinned.addAll(normal);

        List<Entry> entries = new ArrayList<>();
        SimpleForm.Builder f = SimpleForm.builder()
                .title(marker + themeMarker(m.theme) + "§r" + pct(legacy(m.title, p)))
                .content(formContent(m, p));

        for (HoloMenu.Button b : pinned) {
            boolean ok = HoloMenuManager.allowed(p, b.permission);
            String label = b.name;
            String tip = ok ? b.tooltip : (b.noPermissionTooltip != null ? b.noPermissionTooltip : "&cNo tienes permiso para esto");
            ItemStack stack = b.stack != null ? b.stack : (b.icon != null ? b.icon.build(p) : null);
            boolean disabled = !ok, dim = false;
            HoloLook look = ok ? mgr.lookFor(p, b.live) : null;
            if (look != null) {
                if (look.icon() != null) stack = look.icon();
                if (look.label() != null) label = look.label();
                if (look.tooltip() != null) tip = look.tooltip();
                disabled = look.disabled();
                dim = look.dim();
            }
            String text = buttonText(p, label, tip, disabled || dim);
            String img = b.bedrockIcon != null ? b.bedrockIcon : icon(stack);
            addButton(f, text, img);
            entries.add(new Entry(b, disabled, tip, null));
        }

        boolean canBack = !st.history.isEmpty() || (m.back != null && mgr.getMenu(m.back) != null);
        if (canBack) {
            addButton(f, legacy(backLabel, p), backIcon);
            entries.add(new Entry(null, false, null, "back"));
        }
        addButton(f, legacy(closeLabel, p), closeIcon);
        entries.add(new Entry(null, false, null, "close"));

        int token = ++st.token;
        UUID id = p.getUniqueId();
        f.validResultHandler(resp -> Bukkit.getScheduler().runTask(mgr.getPlugin(), () -> {
            Player pl = Bukkit.getPlayer(id);
            if (pl == null || st.closed || states.get(id) != st || st.token != token) return;
            int i = resp.clickedButtonId();
            if (i < 0 || i >= entries.size()) return;
            click(pl, st, entries.get(i));
        }));
        f.closedOrInvalidResultHandler(() -> Bukkit.getScheduler().runTask(mgr.getPlugin(), () -> {
            if (states.get(id) == st && st.token == token) markClosedState(id, st);
        }));
        FloodgateApi.getInstance().sendForm(id, f);
    }

    private void markClosedState(UUID id, State st) {
        st.closed = true;
        states.remove(id, st);
    }

    private void addButton(SimpleForm.Builder f, String text, String img) {
        text = pct(text);
        if (img == null || img.isBlank()) {
            f.button(text);
        } else if (img.startsWith("http://") || img.startsWith("https://")) {
            f.button(text, FormImage.Type.URL, img);
        } else {
            f.button(text, FormImage.Type.PATH, img);
        }
    }

    private void click(Player p, State st, Entry e) {
        if ("close".equals(e.system())) {
            markClosedState(p.getUniqueId(), st);
            return;
        }
        if ("back".equals(e.system())) {
            back(p, st);
            return;
        }
        if (e.disabled()) {
            mgr.playDeny(p);
            p.sendMessage(HoloText.parse(e.tooltip(), p));
            reshow(p, st);
            return;
        }
        if (mgr.fireClick(p, st.menu, e.button(), true)) {
            reshow(p, st);
            return;
        }
        boolean navigated = false, external = false;
        for (String raw : e.button().actions) {
            if (raw == null || raw.isBlank()) continue;
            String a = raw.trim();
            String low = a.toLowerCase();
            if (st.closed) {
                if (!mgr.runIntegration(p, a)) mgr.runPlainAction(p, a);
                continue;
            }
            if (low.equals("[close]")) {
                markClosedState(p.getUniqueId(), st);
            } else if (low.equals("[next]") || low.equals("[prev]") || low.startsWith("[page]") || low.equals("[refresh]")) {
                // en el formulario no hay páginas: todo sale en una lista
            } else if (low.equals("[back]")) {
                back(p, st);
                navigated = true;
            } else if (low.startsWith("[open]")) {
                navigated |= openInside(p, st, HoloText.placeholders(a.substring(6).trim(), p));
            } else if (mgr.runIntegration(p, a)) {
                // [kit-claim], [cos-toggle]...
            } else {
                if (!low.startsWith("[") || low.startsWith("[command]") || low.startsWith("[player]")) external = true;
                mgr.runPlainAction(p, a);
            }
        }
        // como en Java: el menú sigue abierto tras pulsar (salvo que abra otra cosa)
        if (!st.closed && !navigated && !external && states.get(p.getUniqueId()) == st) reshow(p, st);
    }

    private boolean openInside(Player p, State st, String id) {
        HoloMenu m = mgr.resolveMenu(p, id);
        if (m == null) {
            p.sendMessage(HoloText.parse("&cMenú no encontrado: &f" + id, p));
            return false;
        }
        if (m.permission != null && !p.hasPermission(m.permission)) {
            mgr.playDeny(p);
            p.sendMessage(HoloText.parse("&cNo tienes permiso para abrir este menú", p));
            return false;
        }
        st.history.addLast(st.menu.id);
        st.menu = m;
        mgr.runOpenActions(p, m);
        reshow(p, st);
        return true;
    }

    private void back(Player p, State st) {
        String prev = st.history.pollLast();
        if (prev == null) prev = st.menu.back;
        HoloMenu m = prev == null ? null : mgr.resolveMenu(p, prev);
        if (m == null) {
            markClosedState(p.getUniqueId(), st);
            return;
        }
        st.menu = m;
        reshow(p, st);
    }

    /** Un par de ticks de margen: Bedrock ignora un formulario que llega mientras se cierra el anterior. */
    private void reshow(Player p, State st) {
        int token = ++st.token;
        Bukkit.getScheduler().runTaskLater(mgr.getPlugin(), () -> {
            if (!p.isOnline() || st.closed || states.get(p.getUniqueId()) != st || st.token != token) return;
            show(p, st);
        }, 3L);
    }

    // =====================================================================
    // TEXTO E ICONOS
    // =====================================================================

    private String buttonText(Player p, String label, String tooltip, boolean grey) {
        String l = legacy(label == null ? "" : label, p);
        if (grey) l = "§8" + stripColor(l);
        else if (!l.startsWith("§")) l = "§f" + l;
        if (!secondLine || tooltip == null || tooltip.isBlank()) return l;

        String plainLabel = stripColor(l).trim();
        String desc = null;
        for (String seg : tooltip.split("·")) {
            String s = legacy(seg.trim(), p);
            String plain = stripColor(s).trim();
            if (plain.isEmpty() || plain.equalsIgnoreCase(plainLabel)) continue;
            desc = s.trim();
            break;
        }
        if (desc == null) return l;
        if (stripColor(desc).length() > 38) desc = cut(desc, 38);
        if (!desc.startsWith("§")) desc = "§6" + desc;
        return l + "\n" + desc;
    }

    private String icon(ItemStack stack) {
        if (stack == null) return defaultIcon;
        String nexo = HoloIcon.nexoId(stack);
        if (nexo != null) {
            String path = icons.getProperty("nexo." + nexo.toLowerCase());
            if (path == null) path = BedrockPack.last().nexoIcons().get(nexo.toLowerCase());
            if (path != null) return path;
        }
        Material mat = stack.getType();
        String path = icons.getProperty(mat.name());
        if (path != null) return path;
        if (mat.isBlock()) return "textures/blocks/" + mat.name().toLowerCase();
        return defaultIcon.isBlank() ? "textures/items/" + mat.name().toLowerCase() : defaultIcon;
    }

    /** Bedrock interpreta "%" como formato de traducción y lo borra; "%%" se ve como "%". */
    private static String pct(String s) {
        return s == null ? null : s.replace("%", "%%");
    }

    static String legacy(String text, Player p) {
        if (text == null || text.isEmpty()) return "";
        return LEGACY.serialize(HoloText.parse(text, p));
    }

    private static String stripColor(String s) {
        return s.replaceAll("§.", "");
    }

    private static String cut(String s, int visible) {
        StringBuilder sb = new StringBuilder();
        int n = 0;
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            if (c == '§' && i + 1 < s.length()) {
                sb.append(c).append(s.charAt(++i));
                continue;
            }
            if (n++ >= visible) {
                sb.append("…");
                break;
            }
            sb.append(c);
        }
        return sb.toString();
    }

    /** Subtítulo + secciones de texto (wiki, reglas...) para el formulario de Bedrock. */
    private String formContent(HoloMenu m, Player p) {
        StringBuilder sb = new StringBuilder(m.subtitle == null ? "" : pct(legacy(m.subtitle, p)));
        for (HoloMenu.Section sec : m.sections) {
            if (sb.length() > 0) sb.append("\n\n");
            if (sec.title != null && !sec.title.isBlank()) sb.append("§l").append(pct(legacy(sec.title, p))).append("§r\n");
            sb.append(pct(legacy(sec.text, p)));
        }
        return sb.toString();
    }
}
