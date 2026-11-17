package org.qs.qsutils.holomenu;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.plugin.java.JavaPlugin;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.util.ArrayList;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Properties;
import java.util.TreeMap;
import java.util.stream.Stream;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

/**
 * Genera el resource pack de Bedrock "QsHoloForms" desde el propio plugin (antes era un script
 * de Python) y lo deja en Geyser-Spigot/packs:
 *
 *  - Un juego de texturas por cada tema de holomenus.yml ("themes:").
 *  - Los iconos de los items de Nexo (Pack.texture) para que los botones con "nexo:..." tengan
 *    el mismo icono en Bedrock que en Java.
 *  - Los iconos de los items de QSTexturs (pack.texture), igual que los de Nexo
 *  - Los PNG de plugins/qsutils/icons/: se registran como items de QSTexturs y/o Nexo
 *    (qsu_&lt;nombre&gt;) para que sirvan en Java y en Bedrock.
 *
 * La versión del pack sube sola cuando cambia el contenido (Bedrock lo vuelve a descargar).
 * Se ejecuta en onLoad (antes de que Geyser y Nexo arranquen) y en cada /holomenu reload.
 */
public final class BedrockPack {

    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().disableHtmlEscaping().create();
    private static final String LETTERS = "abcdefghijklmnopqrstuvwxyz0123456789";
    private static final String HEADER_UUID = "bc7253b3-1a74-4fa7-ab51-82fad35f24c7";
    private static final String MODULE_UUID = "16fb4afe-0f3c-4993-a491-450f96e6392f";

    /** Tema por defecto (naranja), igual que HoloMenu.Theme. */
    private static final Map<String, String> DEFAULT = Map.of(
            "border", "#FF8A1F", "background", "#24120A", "header", "#2E170B",
            "button", "#4A2814", "button-border", "#B4561A",
            "button-hover", "#FF9A2E", "button-hover-border", "#FFE0A0");

    /** Resultado del último build. */
    public record Result(Map<String, String> themeLetters, Map<String, int[]> letterBorders,
                         Map<String, String> nexoIcons) {
    }

    private static volatile Result last = new Result(Map.of(), Map.of(), Map.of());

    public static Result last() {
        return last;
    }

    private BedrockPack() {
    }

    /**
     * @param cfg holomenus.yml ya cargado, o null para leerlo del disco
     * @param startup true en onLoad (Geyser/Nexo aún no han cargado: no hace falta avisar)
     */
    public static void build(JavaPlugin plugin, FileConfiguration cfg, boolean startup) {
        build(new Env(plugin.getDataFolder(), plugin.getDataFolder().getParentFile(), plugin::getResource,
                plugin.getLogger()), cfg, startup);
    }

    /** Carpetas y recursos que usa el build (separado de JavaPlugin para poder probarlo fuera del servidor). */
    public record Env(File dataFolder, File plugins, java.util.function.Function<String, InputStream> resources,
                      java.util.logging.Logger logger) {
        File getDataFolder() {
            return dataFolder;
        }

        InputStream getResource(String name) {
            return resources.apply(name);
        }

        java.util.logging.Logger getLogger() {
            return logger;
        }
    }

    public static synchronized void build(Env plugin, FileConfiguration cfg, boolean startup) {
        try {
            if (cfg == null) cfg = loadConfig(plugin);
            ConfigurationSection bs = cfg.getConfigurationSection("bedrock");
            File plugins = plugin.plugins();

            boolean nexoChanged = syncCustomIcons(plugin, plugins);

            Map<String, byte[]> files = new TreeMap<>();
            Map<String, String> themeLetters = new LinkedHashMap<>();
            Map<String, int[]> borders = new LinkedHashMap<>();
            List<Map<String, String>> themes = new ArrayList<>();
            ConfigurationSection ts = cfg.getConfigurationSection("themes");
            if (ts != null) {
                int i = 0;
                for (String name : ts.getKeys(false)) {
                    if (i >= LETTERS.length()) break;
                    ConfigurationSection s = ts.getConfigurationSection(name);
                    Map<String, String> t = new LinkedHashMap<>(DEFAULT);
                    if (s != null) for (String k : s.getKeys(false)) t.put(k, String.valueOf(s.get(k)));
                    String letter = String.valueOf(LETTERS.charAt(i++));
                    t.put("_letter", letter);
                    themes.add(t);
                    themeLetters.put(name.toLowerCase(), letter);
                    borders.put(letter, rgb(t.get("border")));
                }
            }

            // ---- UI y texturas de cada tema
            files.put("ui/server_form.json", GSON.toJson(buildUi(plugin, themes)).getBytes(StandardCharsets.UTF_8));
            putTextures(files, "", DEFAULT);
            for (Map<String, String> t : themes) putTextures(files, t.get("_letter") + "/", t);

            BufferedImage icon = box(64, DEFAULT.get("background"), DEFAULT.get("border"), 4, 255);
            fill(icon, 14, 14, 49, 49, argb(DEFAULT.get("button-hover"), 255));
            files.put("pack_icon.png", png(icon));

            // ---- iconos de Nexo
            Map<String, String> nexoIcons = new LinkedHashMap<>();
            if (bs == null || bs.getBoolean("nexo-icons", true)) importNexoIcons(plugin, plugins, files, nexoIcons);
            if (bs == null || bs.getBoolean("qstexturs-icons", true)) importQstIcons(plugins, files, nexoIcons);

            // ---- versión: sube cuando cambia el contenido
            String hash = hash(files);
            File stateFile = new File(plugin.getDataFolder(), "bedrock-pack.properties");
            Properties state = new Properties();
            if (stateFile.isFile()) try (InputStream in = Files.newInputStream(stateFile.toPath())) {
                state.load(in);
            }
            int patch = Integer.parseInt(state.getProperty("patch", "0"));
            boolean changed = !hash.equals(state.getProperty("hash"));
            if (changed) patch++;

            JsonObject manifest = manifest(patch);
            files.put("manifest.json", GSON.toJson(manifest).getBytes(StandardCharsets.UTF_8));

            last = new Result(Map.copyOf(themeLetters), Map.copyOf(borders), Map.copyOf(nexoIcons));

            boolean install = bs == null || bs.getBoolean("install-pack", true);
            File geyser = new File(plugins, "Geyser-Spigot");
            if (!install || !geyser.isDirectory()) return;
            File out = new File(new File(geyser, "packs"), "QsHoloForms.mcpack");
            if (!changed && out.isFile()) {
                if (nexoChanged && !startup) nexoNotice(plugin);
                return;
            }
            out.getParentFile().mkdirs();
            writeZip(out, files);
            state.setProperty("hash", hash);
            state.setProperty("patch", String.valueOf(patch));
            plugin.getDataFolder().mkdirs();
            try (var w = Files.newBufferedWriter(stateFile.toPath(), StandardCharsets.UTF_8)) {
                state.store(w, "generado por qsutils (versión del pack de Bedrock)");
            }
            plugin.getLogger().info("Pack de Bedrock QsHoloForms v1.1." + patch + " generado (" + themes.size()
                    + " temas, " + nexoIcons.size() + " iconos de QSTexturs/Nexo)"
                    + (startup ? "" : ": reinicia el servidor o usa /geyser reload para aplicarlo"));
            if (nexoChanged && !startup) nexoNotice(plugin);
        } catch (Throwable t) {
            plugin.getLogger().warning("No pude generar el pack de Bedrock: " + t);
        }
    }

    private static void nexoNotice(Env plugin) {
        plugin.getLogger().info("Iconos de plugins/qsutils/icons actualizados: usa /qst reload y /qst pack"
                + " (o /nexo reload all si usas Nexo) para verlos en Java");
    }

    private static FileConfiguration loadConfig(Env plugin) throws IOException {
        File f = new File(plugin.getDataFolder(), "holomenus.yml");
        if (f.isFile()) {
            YamlConfiguration y = YamlConfiguration.loadConfiguration(f);
            HoloMenuFiles.merge(y, plugin.getDataFolder(), null);
            return y;
        }
        try (InputStream in = plugin.getResource("holomenus.yml")) {
            if (in == null) return new YamlConfiguration();
            return YamlConfiguration.loadConfiguration(new InputStreamReader(in, StandardCharsets.UTF_8));
        }
    }

    // =====================================================================
    // UI (server_form.json): una copia de la cuadrícula por tema
    // =====================================================================

    private static JsonObject buildUi(Env plugin, List<Map<String, String>> themes) throws IOException {
        JsonObject ui;
        try (InputStream in = plugin.getResource("bedrock/server_form.json")) {
            if (in == null) throw new IOException("falta bedrock/server_form.json en el jar");
            ui = JsonParser.parseReader(new InputStreamReader(in, StandardCharsets.UTF_8)).getAsJsonObject();
        }
        JsonObject router = ui.getAsJsonObject("qs_long_form_router");
        JsonArray controls = router.getAsJsonArray("controls");
        JsonObject gridChild = null;
        for (JsonElement c : controls) {
            if (c.getAsJsonObject().has("qs_grid")) gridChild = c.getAsJsonObject();
        }
        if (gridChild == null) throw new IOException("server_form.json sin qs_grid");
        controls.remove(gridChild);

        String[] parts = {"qs_grid_form", "qs_grid_content", "qs_grid_button"};
        List<String> notAny = new ArrayList<>();
        for (Map<String, String> t : themes) {
            String letter = t.get("_letter");
            String var = "$qs_t_" + letter;
            String suffix = "_" + letter;
            router.addProperty(var, "§t§" + letter + "§t");
            notAny.add("((#title_text - " + var + ") = #title_text)");

            JsonObject group = new JsonObject();
            for (String k : parts) group.add(k, ui.get(k));
            String text = GSON.toJson(group).replace("\"textures/ui/qs/", "\"textures/ui/qs/" + letter + "/");
            for (String k : parts) text = text.replace("server_form." + k + "\"", "server_form." + k + suffix + "\"");
            JsonObject copy = JsonParser.parseString(text).getAsJsonObject();

            int[] c = rgb(t.get("border"));
            JsonArray color = new JsonArray();
            for (int v : c) color.add(Math.round(v / 255.0 * 1000) / 1000.0);
            copy.getAsJsonObject("qs_grid_form").getAsJsonArray("controls").get(0).getAsJsonObject()
                    .getAsJsonObject("header").getAsJsonArray("controls").get(1).getAsJsonObject()
                    .getAsJsonObject("subtitle").add("color", color);
            for (String k : parts) ui.add(k + suffix, copy.get(k));

            JsonObject panel = new JsonObject();
            panel.addProperty("type", "panel");
            JsonArray size = new JsonArray();
            size.add(0);
            size.add(0);
            panel.add("size", size);
            JsonArray pc = new JsonArray();
            JsonObject ref = new JsonObject();
            ref.add("qs_grid_form" + suffix + "@server_form.qs_grid_form" + suffix, new JsonObject());
            pc.add(ref);
            panel.add("controls", pc);
            JsonArray bindings = new JsonArray();
            JsonObject b1 = new JsonObject();
            b1.addProperty("binding_name", "#title_text");
            bindings.add(b1);
            JsonObject b2 = new JsonObject();
            b2.addProperty("binding_type", "view");
            b2.addProperty("source_property_name", "(not ((#title_text - " + var + ") = #title_text))");
            b2.addProperty("target_property_name", "#visible");
            bindings.add(b2);
            panel.add("bindings", bindings);
            JsonObject child = new JsonObject();
            child.add("qs_grid" + suffix, panel);
            controls.add(child);
        }
        // con la marca de qsutils pero sin marca de tema: colores por defecto
        String cond = "(not ((#title_text - $qs_marker) = #title_text))";
        if (!notAny.isEmpty()) cond = "(" + cond + " and " + String.join(" and ", notAny) + ")";
        gridChild.getAsJsonObject("qs_grid").getAsJsonArray("bindings").get(1).getAsJsonObject()
                .addProperty("source_property_name", cond);
        controls.add(gridChild);
        return ui;
    }

    private static JsonObject manifest(int patch) {
        JsonObject m = new JsonObject();
        m.addProperty("format_version", 2);
        JsonObject h = new JsonObject();
        h.addProperty("name", "QsHoloForms");
        h.addProperty("description", "Menus de qsutils en Bedrock (generado por qsutils)");
        h.addProperty("uuid", HEADER_UUID);
        h.add("version", version(patch));
        JsonArray eng = new JsonArray();
        eng.add(1);
        eng.add(20);
        eng.add(0);
        h.add("min_engine_version", eng);
        m.add("header", h);
        JsonArray mods = new JsonArray();
        JsonObject mod = new JsonObject();
        mod.addProperty("type", "resources");
        mod.addProperty("uuid", MODULE_UUID);
        mod.add("version", version(patch));
        mods.add(mod);
        m.add("modules", mods);
        return m;
    }

    private static JsonArray version(int patch) {
        JsonArray v = new JsonArray();
        v.add(1);
        v.add(1);
        v.add(patch);
        return v;
    }

    // =====================================================================
    // TEXTURAS
    // =====================================================================

    private static void putTextures(Map<String, byte[]> files, String prefix, Map<String, String> t) throws IOException {
        String hoverFill = mix(t.get("button"), t.get("button-hover"), 0.35);
        put(files, prefix, "panel", box(32, t.get("background"), t.get("border"), 2, 245), 4);
        put(files, prefix, "header", box(32, t.get("header"), t.get("border"), 1, 255), 3);
        put(files, prefix, "button", box(32, t.get("button"), t.get("button-border"), 1, 255), 3);
        // el hover de Java es muy claro para texto blanco: aquí se mezcla con el fondo del botón
        put(files, prefix, "button_hover", box(32, hoverFill, t.get("button-hover-border"), 1, 255), 3);
        put(files, prefix, "button_pressed", box(32, t.get("button-hover"), t.get("button-hover-border"), 1, 255), 3);
    }

    private static void put(Map<String, byte[]> files, String prefix, String name, BufferedImage img, int slice) throws IOException {
        String base = "textures/ui/qs/" + prefix + name;
        files.put(base + ".png", png(img));
        files.put(base + ".json", ("{\"nineslice_size\": " + slice + ", \"base_size\": [" + img.getWidth() + ", "
                + img.getHeight() + "]}").getBytes(StandardCharsets.UTF_8));
    }

    private static BufferedImage box(int size, String fill, String border, int bw, int alpha) {
        BufferedImage img = new BufferedImage(size, size, BufferedImage.TYPE_INT_ARGB);
        fill(img, 0, 0, size - 1, size - 1, argb(border, alpha));
        fill(img, bw, bw, size - 1 - bw, size - 1 - bw, argb(fill, alpha));
        return img;
    }

    private static void fill(BufferedImage img, int x0, int y0, int x1, int y1, int color) {
        for (int x = x0; x <= x1; x++) for (int y = y0; y <= y1; y++) img.setRGB(x, y, color);
    }

    private static int[] rgb(String hex) {
        String h = hex == null ? "FF8A1F" : hex.trim().replace("#", "");
        if (h.length() < 6) h = "FF8A1F";
        int v = Integer.parseInt(h.substring(h.length() - 6), 16);
        return new int[]{(v >> 16) & 255, (v >> 8) & 255, v & 255};
    }

    private static int argb(String hex, int alpha) {
        int[] c = rgb(hex);
        return (alpha << 24) | (c[0] << 16) | (c[1] << 8) | c[2];
    }

    private static String mix(String a, String b, double t) {
        int[] x = rgb(a), y = rgb(b);
        return String.format("#%02X%02X%02X", Math.round(x[0] + (y[0] - x[0]) * t),
                Math.round(x[1] + (y[1] - x[1]) * t), Math.round(x[2] + (y[2] - x[2]) * t));
    }

    private static byte[] png(BufferedImage img) throws IOException {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        ImageIO.write(img, "png", out);
        return out.toByteArray();
    }

    // =====================================================================
    // ICONOS
    // =====================================================================

    /**
     * Cada item de Nexo con "Pack.texture" (o una sola en "Pack.textures") y sin modelo 3D:
     * su PNG va a textures/qsholo/nexo/&lt;id&gt; y BedrockForms lo usa para nexo:&lt;id&gt;.
     */
    private static void importNexoIcons(Env plugin, File plugins, Map<String, byte[]> files,
                                        Map<String, String> icons) {
        File nexo = new File(plugins, "Nexo");
        File items = new File(nexo, "items");
        File assets = new File(new File(nexo, "pack"), "assets");
        if (!items.isDirectory() || !assets.isDirectory()) return;
        List<Path> ymls;
        try (Stream<Path> s = Files.walk(items.toPath())) {
            ymls = s.filter(p -> p.toString().toLowerCase().endsWith(".yml")).sorted().toList();
        } catch (IOException e) {
            return;
        }
        for (Path yml : ymls) {
            YamlConfiguration y;
            try {
                y = YamlConfiguration.loadConfiguration(yml.toFile());
            } catch (Throwable t) {
                continue;
            }
            for (String id : y.getKeys(false)) {
                ConfigurationSection pack = y.getConfigurationSection(id + ".Pack");
                if (pack == null || pack.contains("model")) continue;
                String tex = pack.getString("texture");
                if (tex == null) {
                    List<String> list = pack.getStringList("textures");
                    if (list.size() == 1) tex = list.get(0);
                }
                if (tex == null || tex.isBlank()) continue;
                File png = resolveTexture(assets, tex.trim());
                if (png == null) continue;
                try {
                    BufferedImage img = ImageIO.read(png);
                    if (img == null) continue;
                    int w = img.getWidth(), h = img.getHeight();
                    // textura animada (frames en vertical): sólo el primero
                    if (h > w && h % w == 0) img = img.getSubimage(0, 0, w, w);
                    if (img.getWidth() > 256 || img.getHeight() > 256) continue;
                    String key = id.toLowerCase();
                    String path = "textures/qsholo/nexo/" + key.replaceAll("[^a-z0-9_\\-]", "_");
                    files.put(path + ".png", png(img));
                    icons.put(key, path);
                } catch (Throwable ignored) {
                }
            }
        }
    }

    /**
     * Cada item de QSTexturs (config/items/**.yml) con "pack.texture" y sin modelo 3D: su PNG
     * (3d_models/&lt;ns&gt;/textures/...) va al pack de Bedrock igual que los de Nexo.
     */
    private static void importQstIcons(File plugins, Map<String, byte[]> files, Map<String, String> icons) {
        File qst = new File(plugins, "QSTexturs");
        File items = new File(qst, "config/items");
        File models = new File(qst, "3d_models");
        if (!items.isDirectory() || !models.isDirectory()) return;
        List<Path> ymls;
        try (Stream<Path> s = Files.walk(items.toPath())) {
            ymls = s.filter(p -> p.toString().toLowerCase().endsWith(".yml")).sorted().toList();
        } catch (IOException e) {
            return;
        }
        for (Path yml : ymls) {
            YamlConfiguration y;
            try {
                y = YamlConfiguration.loadConfiguration(yml.toFile());
            } catch (Throwable t) {
                continue;
            }
            ConfigurationSection root = y.isConfigurationSection("items") ? y.getConfigurationSection("items") : y;
            for (String k : root.getKeys(false)) {
                ConfigurationSection it = root.getConfigurationSection(k);
                if (it == null) continue;
                String key = it.getString("id", k).toLowerCase();
                if (icons.containsKey(key)) continue;
                ConfigurationSection pack = it.isConfigurationSection("pack") ? it.getConfigurationSection("pack")
                        : it.getConfigurationSection("Pack");
                if (pack == null || pack.contains("model")) continue;
                String tex = pack.getString("texture");
                if (tex == null) {
                    List<String> list = pack.getStringList("textures");
                    if (list.size() == 1) tex = list.get(0);
                }
                if (tex == null || tex.isBlank()) continue;
                tex = tex.trim();
                String ns = it.getString("namespace", "minecraft"), path = tex;
                int c = tex.indexOf(':');
                if (c >= 0) {
                    ns = tex.substring(0, c);
                    path = tex.substring(c + 1);
                }
                if (path.endsWith(".png")) path = path.substring(0, path.length() - 4);
                File png = new File(models, ns + "/textures/" + path + ".png");
                if (!png.isFile()) png = new File(models, ns + "/" + path + ".png");
                if (!png.isFile()) continue;
                try {
                    BufferedImage img = ImageIO.read(png);
                    if (img == null) continue;
                    int w = img.getWidth(), h = img.getHeight();
                    if (h > w && h % w == 0) img = img.getSubimage(0, 0, w, w);
                    if (img.getWidth() > 256 || img.getHeight() > 256) continue;
                    String out = "textures/qsholo/nexo/" + key.replaceAll("[^a-z0-9_\\-]", "_");
                    files.put(out + ".png", png(img));
                    icons.put(key, out);
                } catch (Throwable ignored) {
                }
            }
        }
    }

    private static File resolveTexture(File assets, String tex) {
        String ns = "minecraft", path = tex;
        int c = tex.indexOf(':');
        if (c >= 0) {
            ns = tex.substring(0, c);
            path = tex.substring(c + 1);
        }
        if (path.endsWith(".png")) path = path.substring(0, path.length() - 4);
        for (String n : c >= 0 ? new String[]{ns} : new String[]{"minecraft", "nexo"}) {
            File f = new File(assets, n + "/textures/" + path + ".png");
            if (f.isFile()) return f;
        }
        return null;
    }

    /**
     * PNG de plugins/qsutils/icons/ (con subcarpetas) -> item qsu_&lt;carpeta&gt;_&lt;nombre&gt;
     * en QSTexturs (config/items/qsutils/iconos.yml + 3d_models/qsutils/textures/icons/)
     * y, si está instalado, en Nexo (items/qsutils/iconos.yml + pack/assets/qsutils/textures/icons/).
     * @return true si cambió algo en algún pack
     */
    private static boolean syncCustomIcons(Env plugin, File plugins) throws IOException {
        File dir = new File(plugin.getDataFolder(), "icons");
        if (!dir.isDirectory()) {
            dir.mkdirs();
            Files.writeString(new File(dir, "LEEME.txt").toPath(), """
                    Pon aquí tus iconos PNG (32x32 recomendado; se permiten subcarpetas).
                    qsutils los registra como items "qsu_<carpeta>_<nombre>" en QSTexturs (y en Nexo si
                    está instalado) y los mete en el pack de Bedrock, así el mismo icono sale en Java y en Bedrock.

                    Ejemplo: icons/tienda/espada.png  ->  en holomenus.yml:  icon: "qstexturs:qsu_tienda_espada"
                    (también vale "nexo:qsu_tienda_espada": busca primero en QSTexturs)

                    Icono animado: frames apilados en vertical + espada.png.mcmeta ({"animation":{"frametime":2}}).
                    Tras añadir iconos: /holomenu reload, luego /qst reload y /qst pack (Java; o /nexo reload all
                    con Nexo) y /geyser reload o reiniciar (Bedrock).
                    """, StandardCharsets.UTF_8);
        }
        File nexo = new File(plugins, "Nexo");
        File qst = new File(plugins, "QSTexturs");
        if (!nexo.isDirectory() && !qst.isDirectory()) return false;

        List<Path> pngs;
        try (Stream<Path> s = Files.walk(dir.toPath())) {
            pngs = s.filter(p -> p.toString().toLowerCase().endsWith(".png")).sorted().toList();
        }

        String header = "# GENERADO por qsutils desde plugins/qsutils/icons/ (no editar a mano)\n";
        StringBuilder sb = new StringBuilder(header);
        StringBuilder qsb = new StringBuilder(header).append("items:\n");
        Map<String, byte[]> wanted = new TreeMap<>();
        for (Path p : pngs) {
            String rel = dir.toPath().relativize(p).toString().replace(File.separatorChar, '/');
            String name = rel.substring(0, rel.length() - 4).toLowerCase().replaceAll("[^a-z0-9/_]", "_");
            String id = "qsu_" + name.replace('/', '_');
            wanted.put(name + ".png", Files.readAllBytes(p));
            Path meta = Path.of(p + ".mcmeta");
            if (Files.isRegularFile(meta)) wanted.put(name + ".png.mcmeta", Files.readAllBytes(meta));
            String label = name.substring(name.lastIndexOf('/') + 1).replace('_', ' ');
            sb.append('\n').append(id).append(":\n")
                    .append("  itemname: \"").append(label).append("\"\n")
                    .append("  material: PAPER\n")
                    .append("  excludeFromInventory: true\n")
                    .append("  excludeFromCommands: true\n")
                    .append("  Components:\n")
                    .append("    item_model: nexo:").append(id).append('\n')
                    .append("  Pack:\n")
                    .append("    parent_model: minecraft:item/generated\n")
                    .append("    texture: qsutils:icons/").append(name).append('\n');
            qsb.append("  ").append(id).append(":\n")
                    .append("    id: ").append(id).append('\n')
                    .append("    namespace: qsutils\n")
                    .append("    material: PAPER\n")
                    .append("    name: \"<white>").append(label).append("\"\n")
                    .append("    pack:\n")
                    .append("      texture: qsutils:icons/").append(name).append('\n')
                    .append("      parent_model: minecraft:item/generated\n");
        }

        boolean changed = false;
        if (qst.isDirectory()) changed |= syncIconTarget(new File(qst, "config/items/qsutils/iconos.yml"),
                pngs.isEmpty() ? null : qsb, new File(qst, "3d_models/qsutils/textures/icons"), wanted);
        if (nexo.isDirectory()) changed |= syncIconTarget(new File(nexo, "items/qsutils/iconos.yml"),
                pngs.isEmpty() ? null : sb, new File(nexo, "pack/assets/qsutils/textures/icons"), wanted);
        return changed;
    }

    /** Escribe el yml de items (o lo borra si no hay iconos) y las texturas de un pack. */
    private static boolean syncIconTarget(File yml, CharSequence content, File texDir,
                                          Map<String, byte[]> wanted) throws IOException {
        boolean changed = false;
        if (content == null) {
            if (yml.isFile()) {
                Files.delete(yml.toPath());
                changed = true;
            }
        } else {
            changed |= writeIfDifferent(yml, content.toString().getBytes(StandardCharsets.UTF_8));
        }
        for (Map.Entry<String, byte[]> e : wanted.entrySet()) {
            changed |= writeIfDifferent(new File(texDir, e.getKey()), e.getValue());
        }
        // borrar texturas de iconos que ya no están
        if (texDir.isDirectory()) {
            try (Stream<Path> s = Files.walk(texDir.toPath())) {
                for (Path p : s.filter(Files::isRegularFile).toList()) {
                    String rel = texDir.toPath().relativize(p).toString().replace(File.separatorChar, '/');
                    if (!wanted.containsKey(rel)) {
                        Files.delete(p);
                        changed = true;
                    }
                }
            }
        }
        return changed;
    }

    private static boolean writeIfDifferent(File f, byte[] data) throws IOException {
        if (f.isFile() && java.util.Arrays.equals(Files.readAllBytes(f.toPath()), data)) return false;
        f.getParentFile().mkdirs();
        Files.write(f.toPath(), data);
        return true;
    }

    // =====================================================================

    private static String hash(Map<String, byte[]> files) throws Exception {
        MessageDigest md = MessageDigest.getInstance("SHA-256");
        for (Map.Entry<String, byte[]> e : files.entrySet()) {
            md.update(e.getKey().getBytes(StandardCharsets.UTF_8));
            md.update((byte) 0);
            md.update(e.getValue());
        }
        return HexFormat.of().formatHex(md.digest());
    }

    private static void writeZip(File out, Map<String, byte[]> files) throws IOException {
        File tmp = new File(out.getParentFile(), out.getName() + ".tmp");
        try (ZipOutputStream z = new ZipOutputStream(Files.newOutputStream(tmp.toPath()))) {
            for (Map.Entry<String, byte[]> e : files.entrySet()) {
                z.putNextEntry(new ZipEntry(e.getKey()));
                z.write(e.getValue());
                z.closeEntry();
            }
        }
        Files.move(tmp.toPath(), out.toPath(), java.nio.file.StandardCopyOption.REPLACE_EXISTING);
    }
}
