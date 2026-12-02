package org.qs.qsutils.nameplate;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import net.kyori.adventure.key.Key;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.TextComponent;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextDecoration;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.qs.qsutils.holomenu.HoloText;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.*;
import java.util.logging.Logger;

/**
 * Fuente qsutils:np: placas (nameplates / cajas de la bossbar), iconos y espacios.
 *
 *  - Placas: plugins/qsutils/nameplates/estilos/&lt;id&gt;/izquierda|centro|derecha.png (+ estilo.yml)
 *  - Iconos: plugins/qsutils/nameplates/iconos/&lt;nombre&gt;.png  -> &lt;icono:nombre&gt; en cualquier texto
 *
 * Se escribe en QSTexturs (QSTexturs/3d_models/qsutils/font/np.json + textures/np/) y, si está
 * instalado, también en el pack de Nexo (Nexo/pack/assets/qsutils/...).
 * Java ve las imágenes; Bedrock recibe solo el texto.
 */
public final class NpFont {

    public static final Key FONT = Key.key("qsutils", "np");
    private static final Key DEFAULT_FONT = Key.key("minecraft", "default");
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().disableHtmlEscaping().create();
    private static final char NEG = '', POS = '', FIRST = '', FIRST_ICON = '';
    public static final List<String> BAR_COLORS = List.of("pink", "blue", "red", "green", "yellow", "purple", "white");

    /** Un estilo cargado. Los anchos ya descuentan el píxel de separación (se añade -1 tras cada glifo). */
    public record Style(String id, String name, String permission, String textColor,
                        char left, char middle, char right, int leftW, int middleW, int rightW,
                        int padding, String material) {
    }

    private static volatile Map<String, Style> styles = Map.of();
    private static volatile Map<String, Character> icons = Map.of();
    /** Avance (px) de cada carácter de la fuente qsutils:np, para medir textos. */
    private static volatile Map<Character, Integer> advances = Map.of();
    /** Avance (px) de glifos del resource pack en la fuente por defecto (rangos de QSTexturs, Nexo...). */
    private static volatile Map<Character, Integer> packAdvances = Map.of();

    private NpFont() {
    }

    public static Map<String, Style> styles() {
        return styles;
    }

    public static Style style(String id) {
        return id == null ? null : styles.get(id.toLowerCase(Locale.ROOT));
    }

    /** Nombres de los iconos cargados (orden alfabético). */
    public static Set<String> iconNames() {
        return icons.keySet();
    }

    /** Carácter del icono, o null si no existe. */
    public static String icon(String name) {
        Character c = name == null ? null : icons.get(name.toLowerCase(Locale.ROOT));
        return c == null ? null : String.valueOf(c);
    }

    // =====================================================================
    // Generación
    // =====================================================================

    /**
     * Carga estilos e iconos y escribe la fuente en el pack de QSTexturs y/o Nexo.
     * @param invisibleBarColor color de bossbar que se vuelve transparente ("" = ninguno)
     * @return true si algún archivo del pack cambió (hay que regenerar el pack de QSTexturs / Nexo)
     */
    public static synchronized boolean build(File dataFolder, String invisibleBarColor, Logger log) {
        File root = new File(dataFolder, "nameplates");
        File dir = new File(root, "estilos");
        File iconDir = new File(root, "iconos");
        NpDefaults.create(root, dir, iconDir, log);
        writeGuide(root, log);

        File nexoAssets = new File(dataFolder.getParentFile(), "Nexo/pack/assets");
        File qsAssets = new File(nexoAssets, "qsutils");
        Map<String, Style> out = new LinkedHashMap<>();
        Map<String, Character> outIcons = new TreeMap<>();
        Map<Character, Integer> adv = new HashMap<>();
        Map<String, byte[]> files = new LinkedHashMap<>();
        JsonArray providers = new JsonArray();
        providers.add(spaceProvider(adv));

        File[] folders = dir.listFiles(File::isDirectory);
        if (folders != null) {
            Arrays.sort(folders, Comparator.comparing(File::getName));
            int i = 0;
            for (File f : folders) {
                String id = cleanId(f.getName());
                try {
                    BufferedImage l = read(f, "izquierda", "left");
                    BufferedImage m = read(f, "centro", "middle");
                    BufferedImage r = read(f, "derecha", "right");
                    if (l == null || m == null || r == null) {
                        log.warning("[Nameplates] El estilo '" + f.getName() + "' necesita izquierda.png, centro.png y derecha.png");
                        continue;
                    }
                    YamlConfiguration y = YamlConfiguration.loadConfiguration(new File(f, "estilo.yml"));
                    int height = y.getInt("altura", 16);
                    int ascent = Math.min(height, y.getInt("ascent", 11));
                    char cl = (char) (FIRST + i * 3), cm = (char) (cl + 1), cr = (char) (cl + 2);
                    i++;
                    String tex = "np/" + id + "_";
                    providers.add(bitmap("qsutils:" + tex + "l.png", height, ascent, cl));
                    providers.add(bitmap("qsutils:" + tex + "m.png", height, ascent, cm));
                    providers.add(bitmap("qsutils:" + tex + "r.png", height, ascent, cr));
                    files.put("textures/" + tex + "l.png", png(l));
                    files.put("textures/" + tex + "m.png", png(m));
                    files.put("textures/" + tex + "r.png", png(r));
                    int lw = glyphWidth(l, height), mw = glyphWidth(m, height), rw = glyphWidth(r, height);
                    adv.put(cl, lw + 1);
                    adv.put(cm, mw + 1);
                    adv.put(cr, rw + 1);
                    String perm = y.getString("permiso", "qsutils.nameplate.estilo." + id);
                    out.put(id, new Style(id,
                            y.getString("nombre", Character.toUpperCase(id.charAt(0)) + id.substring(1)),
                            perm == null ? "" : perm,
                            y.getString("color-texto", ""),
                            cl, cm, cr, lw, mw, rw,
                            y.getInt("relleno", 3),
                            y.getString("icono", "NAME_TAG")));
                } catch (Exception e) {
                    log.warning("[Nameplates] Error cargando estilo '" + f.getName() + "': " + e.getMessage());
                }
            }
        }

        // ---- iconos ----
        YamlConfiguration iconCfg = YamlConfiguration.loadConfiguration(new File(iconDir, "iconos.yml"));
        int defH = iconCfg.getInt("altura", 9), defA = iconCfg.getInt("ascent", 8);
        File[] pngs = iconDir.listFiles((d, n) -> n.toLowerCase(Locale.ROOT).endsWith(".png"));
        if (pngs != null) {
            Arrays.sort(pngs, Comparator.comparing(File::getName));
            int i = 0;
            for (File f : pngs) {
                String name = cleanId(f.getName().substring(0, f.getName().length() - 4));
                try {
                    BufferedImage img = ImageIO.read(f);
                    if (img == null) continue;
                    ConfigurationSection s = iconCfg.getConfigurationSection(name);
                    int height = s != null ? s.getInt("altura", defH) : defH;
                    int ascent = s != null ? s.getInt("ascent", defA) : defA;
                    char c = (char) (FIRST_ICON + i++);
                    String tex = "np/icon_" + name + ".png";
                    providers.add(bitmap("qsutils:" + tex, height, Math.min(height, ascent), c));
                    files.put("textures/" + tex, png(img));
                    outIcons.put(name, c);
                    adv.put(c, glyphWidth(img, height) + 1);
                } catch (Exception e) {
                    log.warning("[Nameplates] Error cargando icono '" + f.getName() + "': " + e.getMessage());
                }
            }
        }

        JsonObject font = new JsonObject();
        font.add("providers", providers);
        files.put("font/np.json", GSON.toJson(font).getBytes(StandardCharsets.UTF_8));
        styles = Collections.unmodifiableMap(out);
        icons = Collections.unmodifiableMap(outIcons);
        advances = Collections.unmodifiableMap(adv);

        boolean changed = false;
        File plugins = dataFolder.getParentFile();
        loadPackGlyphs(plugins, log);
        // {carpeta de assets de qsutils, carpeta de sprites de bossbar} de cada pack
        java.util.List<File[]> targets = new java.util.ArrayList<>();
        File qst = new File(plugins, "QSTexturs");
        if (qst.isDirectory()) targets.add(new File[]{new File(qst, "3d_models/qsutils"),
                new File(qst, "overlays/assets/minecraft/textures/gui/sprites/boss_bar")});
        if (new File(plugins, "Nexo").isDirectory()) targets.add(new File[]{qsAssets,
                new File(nexoAssets, "minecraft/textures/gui/sprites/boss_bar")});
        if (targets.isEmpty()) {
            log.info("[Nameplates] Ni QSTexturs ni Nexo están instalados: las placas e iconos se verán sin imagen.");
            return false;
        }
        for (File[] t : targets) {
            try {
                // limpia texturas de estilos/iconos borrados
                File texDir = new File(t[0], "textures/np");
                File[] old = texDir.listFiles();
                if (old != null) for (File o : old) {
                    if (!files.containsKey("textures/np/" + o.getName()) && o.delete()) changed = true;
                }
                for (Map.Entry<String, byte[]> e : files.entrySet()) {
                    changed |= writeIfDifferent(new File(t[0], e.getKey()), e.getValue());
                }
                changed |= invisibleBar(t[1], invisibleBarColor);
            } catch (IOException e) {
                log.warning("[Nameplates] No se pudo escribir la fuente en " + t[0] + ": " + e.getMessage());
            }
        }
        log.info("[Nameplates] " + out.size() + " placas y " + outIcons.size() + " iconos cargados"
                + (changed ? " (resource pack actualizado)" : ""));
        return changed;
    }

    /**
     * Lee la fuente minecraft:default de los packs (QSTexturs, Nexo) y guarda el ancho real de cada
     * glifo, para que las cajitas del HUD midan bien los rangos/iconos que salen en %luckperms_prefix%.
     */
    public static synchronized void loadPackGlyphs(File plugins, Logger log) {
        Map<Character, Integer> adv = new HashMap<>();
        File[] roots = {new File(plugins, "QSTexturs/generated_pack/assets"), new File(plugins, "Nexo/pack/assets")};
        for (File assets : roots) {
            File json = new File(assets, "minecraft/font/default.json");
            if (!json.isFile()) continue;
            try {
                JsonObject font = GSON.fromJson(Files.readString(json.toPath(), StandardCharsets.UTF_8), JsonObject.class);
                JsonArray providers = font == null ? null : font.getAsJsonArray("providers");
                if (providers == null) continue;
                for (var el : providers) {
                    if (!el.isJsonObject()) continue;
                    JsonObject p = el.getAsJsonObject();
                    String type = p.has("type") ? p.get("type").getAsString() : "";
                    if (type.equals("space") && p.has("advances")) {
                        for (var e : p.getAsJsonObject("advances").entrySet()) {
                            if (e.getKey().length() == 1) adv.putIfAbsent(e.getKey().charAt(0), (int) Math.round(e.getValue().getAsDouble()));
                        }
                    } else if (type.equals("bitmap") && p.has("file") && p.has("chars")) {
                        String file = p.get("file").getAsString();
                        int colon = file.indexOf(':');
                        String ns = colon < 0 ? "minecraft" : file.substring(0, colon);
                        String path = colon < 0 ? file : file.substring(colon + 1);
                        File png = new File(assets, ns + "/textures/" + path);
                        if (!png.isFile()) continue;
                        BufferedImage img = ImageIO.read(png);
                        if (img == null) continue;
                        JsonArray rows = p.getAsJsonArray("chars");
                        int nRows = rows.size();
                        if (nRows == 0) continue;
                        int height = p.has("height") ? p.get("height").getAsInt() : 8;
                        for (int r = 0; r < nRows; r++) {
                            String row = rows.get(r).getAsString();
                            int[] cps = row.codePoints().toArray();
                            if (cps.length == 0) continue;
                            int cw = img.getWidth() / cps.length, ch = img.getHeight() / nRows;
                            for (int k = 0; k < cps.length; k++) {
                                if (cps[k] > 0xFFFF || cps[k] == 0 || cps[k] == ' ') continue;
                                BufferedImage cell = img.getSubimage(k * cw, r * ch, cw, ch);
                                adv.putIfAbsent((char) cps[k], glyphWidth(cell, height) + 1);
                            }
                        }
                    }
                }
            } catch (Exception e) {
                log.warning("[Nameplates] No se pudo leer " + json + ": " + e.getMessage());
            }
        }
        packAdvances = Collections.unmodifiableMap(adv);
    }

    private static String cleanId(String s) {
        return s.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9_]", "_");
    }

    /** Hace transparente la barra de un color (solo se ve el texto). Deshace los demás colores. */
    private static boolean invisibleBar(File dir, String color) throws IOException {
        String c = color == null ? "" : color.trim().toLowerCase(Locale.ROOT);
        byte[] empty = png(new BufferedImage(182, 5, BufferedImage.TYPE_INT_ARGB));
        boolean changed = false;
        for (String col : BAR_COLORS) {
            for (String n : List.of(col + "_background.png", col + "_progress.png")) {
                File f = new File(dir, n);
                if (col.equals(c)) changed |= writeIfDifferent(f, empty);
                else if (f.isFile() && Arrays.equals(Files.readAllBytes(f.toPath()), empty) && f.delete()) changed = true;
            }
        }
        return changed;
    }

    private static JsonObject spaceProvider(Map<Character, Integer> adv) {
        JsonObject a = new JsonObject();
        for (int i = 0; i <= 10; i++) {
            a.addProperty(String.valueOf((char) (NEG + i)), -(1 << i));
            a.addProperty(String.valueOf((char) (POS + i)), 1 << i);
            adv.put((char) (NEG + i), -(1 << i));
            adv.put((char) (POS + i), 1 << i);
        }
        JsonObject p = new JsonObject();
        p.addProperty("type", "space");
        p.add("advances", a);
        return p;
    }

    private static JsonObject bitmap(String file, int height, int ascent, char c) {
        JsonObject p = new JsonObject();
        p.addProperty("type", "bitmap");
        p.addProperty("file", file);
        p.addProperty("height", height);
        p.addProperty("ascent", ascent);
        JsonArray chars = new JsonArray();
        chars.add(String.valueOf(c));
        p.add("chars", chars);
        return p;
    }

    /** Ancho dibujado del glifo (como lo calcula Minecraft: última columna opaca, escalada). */
    private static int glyphWidth(BufferedImage img, int height) {
        int last = 0;
        for (int x = img.getWidth() - 1; x >= 0 && last == 0; x--) {
            for (int y = 0; y < img.getHeight(); y++) {
                if ((img.getRGB(x, y) >>> 24) != 0) {
                    last = x + 1;
                    break;
                }
            }
        }
        double scale = (double) height / img.getHeight();
        return (int) (0.5 + last * scale);
    }

    private static BufferedImage read(File dir, String es, String en) throws IOException {
        for (String n : new String[]{es, en}) {
            File f = new File(dir, n + ".png");
            if (f.isFile()) return ImageIO.read(f);
        }
        return null;
    }

    /** Copia la guía (resources/nameplates/GUIA.txt) cada vez, para que siempre esté al día. */
    private static void writeGuide(File root, Logger log) {
        try (InputStream in = NpFont.class.getResourceAsStream("/nameplates/GUIA.txt")) {
            if (in == null) return;
            writeIfDifferent(new File(root, "GUIA.txt"), in.readAllBytes());
            File old = new File(root, "LEEME.txt");
            if (old.isFile()) old.delete();
        } catch (IOException e) {
            log.warning("[Nameplates] No se pudo escribir GUIA.txt: " + e.getMessage());
        }
    }

    // =====================================================================
    // Construcción del texto
    // =====================================================================

    /** Texto con la imagen del estilo detrás, centrado. */
    public static Component framed(Style s, Component text) {
        int w = width(text);
        int inner = w + s.padding() * 2;
        int tiles = Math.max(1, (int) Math.ceil(inner / (double) Math.max(1, s.middleW())));
        int innerW = tiles * s.middleW();
        int frame = s.leftW() + innerW + s.rightW();

        StringBuilder g = new StringBuilder();
        g.append(s.left()).append(space(-1));
        for (int i = 0; i < tiles; i++) g.append(s.middle()).append(space(-1));
        g.append(s.right()).append(space(-1));
        int textStart = s.leftW() + (innerW - w) / 2;
        g.append(space(textStart - frame));

        return Component.text()
                .append(Component.text(g.toString()).font(FONT).color(NamedTextColor.WHITE)
                        .decoration(TextDecoration.BOLD, false))
                .append(text)
                .append(Component.text(space(frame - textStart - w)).font(FONT))
                .build();
    }

    /** Caracteres de espacio (positivo o negativo) de la fuente qsutils:np. */
    public static String space(int px) {
        if (px == 0) return "";
        char base = px < 0 ? NEG : POS;
        int n = Math.min(Math.abs(px), 2047);
        StringBuilder sb = new StringBuilder();
        for (int i = 10; i >= 0; i--) {
            if ((n & (1 << i)) != 0) sb.append((char) (base + i));
        }
        return sb.toString();
    }

    /** Ancho en píxeles de un componente (fuente por defecto + iconos/espacios de qsutils:np). */
    public static int width(Component c) {
        int[] acc = {0};
        walk(c, false, null, acc);
        return acc[0];
    }

    private static void walk(Component c, boolean parentBold, Key parentFont, int[] acc) {
        TextDecoration.State st = c.decoration(TextDecoration.BOLD);
        boolean bold = st == TextDecoration.State.NOT_SET ? parentBold : st == TextDecoration.State.TRUE;
        Key font = c.font() != null ? c.font() : parentFont;
        if (c instanceof TextComponent t) {
            String s = t.content();
            if (font == null || font.equals(DEFAULT_FONT)) {
                for (int i = 0; i < s.length(); i++) {
                    char ch = s.charAt(i);
                    if (Character.isHighSurrogate(ch)) continue;
                    Integer pa = packAdvances.get(ch);
                    acc[0] += pa != null ? pa : HoloText.charWidth(ch) + (bold ? 1 : 0);
                }
            } else if (font.equals(FONT)) {
                Map<Character, Integer> a = advances;
                for (int i = 0; i < s.length(); i++) acc[0] += a.getOrDefault(s.charAt(i), 0);
            }
        }
        for (Component child : c.children()) walk(child, bold, font, acc);
    }

    // =====================================================================

    static byte[] png(BufferedImage img) throws IOException {
        ByteArrayOutputStream bo = new ByteArrayOutputStream();
        ImageIO.write(img, "png", bo);
        return bo.toByteArray();
    }

    static boolean writeIfDifferent(File f, byte[] data) throws IOException {
        if (f.isFile() && Arrays.equals(Files.readAllBytes(f.toPath()), data)) return false;
        f.getParentFile().mkdirs();
        Files.write(f.toPath(), data);
        return true;
    }
}
