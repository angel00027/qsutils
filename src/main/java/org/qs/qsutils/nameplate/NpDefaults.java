package org.qs.qsutils.nameplate;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.*;
import java.util.logging.Logger;

/**
 * Placas e iconos de ejemplo dibujados por el plugin.
 * Cada uno se crea una sola vez (se apunta en nameplates/.creados): si lo borras, no vuelve.
 */
final class NpDefaults {

    private NpDefaults() {
    }

    static void create(File root, File styleDir, File iconDir, Logger log) {
        File marker = new File(root, ".creados");
        Set<String> done = new LinkedHashSet<>();
        try {
            if (marker.isFile()) done.addAll(Files.readAllLines(marker.toPath(), StandardCharsets.UTF_8));
        } catch (IOException ignored) {
        }
        int before = done.size();
        styleDir.mkdirs();
        iconDir.mkdirs();

        // ---------------- placas ----------------
        String[][] d = {
                // id, nombre, borde, permiso ("" = todos)
                {"oscuro", "&7Oscura", "#9E9E9E", ""},
                {"hud", "&8Caja HUD", "#000000", ""},
                {"oro", "&6Dorada", "#FFB300", null},
                {"hielo", "&bHielo", "#5FD3FF", null},
                {"rosa", "&dRosa", "#FF6FB5", null},
                {"morado", "&5Morada", "#B57BFF", null},
                {"verde", "&aVerde", "#5CE65C", null},
                {"rojo", "&cRoja", "#FF4D4D", null},
        };
        for (String[] s : d) {
            String key = "estilo:" + s[0];
            if (done.contains(key)) continue;
            done.add(key);
            File f = new File(styleDir, s[0]);
            if (f.exists()) continue;
            f.mkdirs();
            boolean hud = s[0].equals("hud");
            int h = hud ? 14 : 16;
            try {
                int border = Integer.parseInt(s[2].substring(1), 16);
                ImageIO.write(cap(border, true, h, hud), "png", new File(f, "izquierda.png"));
                ImageIO.write(mid(border, h, hud), "png", new File(f, "centro.png"));
                ImageIO.write(cap(border, false, h, hud), "png", new File(f, "derecha.png"));
                StringBuilder y = new StringBuilder()
                        .append("# Nombre que se ve en el menú /placa\n")
                        .append("nombre: '").append(s[1]).append("'\n")
                        .append("# Permiso para usarla ('' = todos). Por defecto qsutils.nameplate.estilo.<id>\n");
                if (s[3] != null) y.append("permiso: '").append(s[3]).append("'\n");
                y.append("# Color del nombre encima de la placa ('' = el del formato)\n")
                        .append("color-texto: ''\n")
                        .append("# Píxeles libres a cada lado del texto\n")
                        .append("relleno: ").append(hud ? 3 : 3).append("\n")
                        .append("# Alto de la imagen en el juego y cuánto sube sobre la línea del texto\n")
                        .append("altura: ").append(h).append("\nascent: ").append(hud ? 10 : 11).append("\n")
                        .append("# Material del item en el menú\n")
                        .append("icono: NAME_TAG\n");
                Files.writeString(new File(f, "estilo.yml").toPath(), y.toString());
            } catch (IOException e) {
                log.warning("[Nameplates] No se pudo crear el estilo " + s[0] + ": " + e.getMessage());
            }
        }

        // ---------------- iconos ----------------
        for (Map.Entry<String, String[]> e : ICONS.entrySet()) {
            String key = "icono:" + e.getKey();
            if (done.contains(key)) continue;
            done.add(key);
            File f = new File(iconDir, e.getKey() + ".png");
            if (f.exists()) continue;
            try {
                ImageIO.write(pixels(e.getValue()), "png", f);
            } catch (IOException ex) {
                log.warning("[Nameplates] No se pudo crear el icono " + e.getKey() + ": " + ex.getMessage());
            }
        }
        File iconCfg = new File(iconDir, "iconos.yml");
        if (!iconCfg.exists()) {
            try {
                Files.writeString(iconCfg.toPath(), """
                        # Tamaño de los iconos en el juego (para todos)
                        #   altura: alto en píxeles del juego (el texto normal mide 8)
                        #   ascent: cuánto sube sobre la línea del texto (8 = centrado con letras)
                        altura: 9
                        ascent: 8

                        # Cambiar el tamaño de un icono concreto (nombre del archivo sin .png):
                        # moneda:
                        #   altura: 12
                        #   ascent: 10
                        """);
            } catch (IOException ignored) {
            }
        }

        if (done.size() != before) {
            try {
                Files.write(marker.toPath(), done, StandardCharsets.UTF_8);
            } catch (IOException ignored) {
            }
        }
    }

    // =====================================================================
    // Dibujo de placas
    // =====================================================================

    private static BufferedImage cap(int border, boolean left, int h, boolean hud) {
        int w = hud ? 3 : 5;
        BufferedImage img = new BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB);
        for (int x = 0; x < w; x++) {
            int lx = left ? x : w - 1 - x; // distancia al borde exterior
            for (int y = 0; y < h; y++) {
                int ly = Math.min(y, h - 1 - y);
                if (lx + ly < (hud ? 1 : 2)) continue; // esquinas redondeadas
                boolean edge = !hud && (lx == 0 || ly == 0 || lx + ly == 2);
                img.setRGB(x, y, edge ? 0xFF000000 | border : fill(border, y, h, hud));
            }
        }
        return img;
    }

    private static BufferedImage mid(int border, int h, boolean hud) {
        BufferedImage img = new BufferedImage(16, h, BufferedImage.TYPE_INT_ARGB);
        for (int x = 0; x < 16; x++) {
            for (int y = 0; y < h; y++) {
                boolean edge = !hud && (y == 0 || y == h - 1);
                img.setRGB(x, y, edge ? 0xFF000000 | border : fill(border, y, h, hud));
            }
        }
        return img;
    }

    /** Relleno oscuro teñido con el color del borde, con un brillo arriba. La HUD es negra translúcida. */
    private static int fill(int border, int y, int h, boolean hud) {
        if (hud) return (y == 0 || y == h - 1 ? 0x70000000 : 0x8C000000) | 0x101010;
        double t = y == 1 ? 0.45 : 0.18;
        int r = (int) (20 + ((border >> 16 & 255) - 20) * t);
        int g = (int) (20 + ((border >> 8 & 255) - 20) * t);
        int b = (int) (28 + ((border & 255) - 28) * t);
        return 0xE6000000 | r << 16 | g << 8 | b;
    }

    // =====================================================================
    // Iconos (pixel art 9x9)
    // =====================================================================

    private static final Map<Character, Integer> PAL = Map.ofEntries(
            Map.entry('k', 0xFF1C1C1C), // contorno
            Map.entry('y', 0xFFFFC928), Map.entry('Y', 0xFFFFF0A0), Map.entry('o', 0xFFC27C0E),
            Map.entry('r', 0xFFE53935), Map.entry('R', 0xFFFF9E9E), Map.entry('d', 0xFF8E1B1B),
            Map.entry('g', 0xFF4ADE4A), Map.entry('G', 0xFF1E8A28),
            Map.entry('w', 0xFFFFFFFF), Map.entry('s', 0xFFBFC6CC), Map.entry('S', 0xFF7A838C),
            Map.entry('b', 0xFF4FC3F7), Map.entry('B', 0xFF1E6FD0),
            Map.entry('p', 0xFFC08BFF), Map.entry('P', 0xFF7B3FD6),
            Map.entry('f', 0xFFFF8A1F), Map.entry('m', 0xFFFF6FB5), Map.entry('c', 0xFF7FE9FF));

    static final Map<String, String[]> ICONS = new LinkedHashMap<>();

    static {
        ICONS.put("moneda", new String[]{
                "..kkkkk..",
                ".kyYYYyk.",
                "kyYyyyyok",
                "kYyoooyok",
                "kYyoyyyok",
                "kyyoooyok",
                "kyyyyyook",
                ".koooook.",
                "..kkkkk.."});
        ICONS.put("corona", new String[]{
                ".........",
                "k...k...k",
                "yk.kyk.ky",
                "yykyyykyy",
                "yYyyYyyYy",
                "yrYyBYyry",
                "yyyyyyyyy",
                "ooooooooo",
                "........."});
        ICONS.put("ping", new String[]{
                ".......gg",
                ".......gg",
                ".......gg",
                "....gg.gg",
                "....gg.gg",
                "....gg.gg",
                ".gg.gg.gg",
                ".gg.gg.gg",
                ".GG.GG.GG"});
        ICONS.put("reloj", new String[]{
                "..ooooo..",
                ".oYYYYYo.",
                "oYYYkYYYo",
                "oYYYkYYYo",
                "oYYYkkYYo",
                "oYYYYYYYo",
                "oYYYYYYYo",
                ".oYYYYYo.",
                "..ooooo.."});
        ICONS.put("mundo", new String[]{
                "..kkkkk..",
                ".kbbggbk.",
                "kbbgggbbk",
                "kgbbggbbk",
                "kggbbbbgk",
                "kgggbbggk",
                "kbggbbbbk",
                ".kbbbggk.",
                "..kkkkk.."});
        ICONS.put("sol", new String[]{
                "....y....",
                ".y..y..y.",
                "..yyyyy..",
                "..yYYYy..",
                "yyyYYYyyy",
                "..yYYYy..",
                "..yyyyy..",
                ".y..y..y.",
                "....y...."});
        ICONS.put("luna", new String[]{
                "...YYYY..",
                "..YYYs...",
                ".YYYs....",
                ".YYs.....",
                ".YYs.....",
                ".YYYs....",
                "..YYYs..Y",
                "...YYYYYY",
                "....YYYY."});
        ICONS.put("lluvia", new String[]{
                "...sss...",
                ".sswwwss.",
                "swwwwwwws",
                "swwwwwwws",
                ".SSSSSSS.",
                ".b..b..b.",
                "b..b..b..",
                ".........",
                "........."});
        ICONS.put("corazon", new String[]{
                ".........",
                ".kk...kk.",
                "kRrrkrrrk",
                "kRrrrrrrk",
                "krrrrrrdk",
                ".krrrrdk.",
                "..krrdk..",
                "...kdk...",
                "....k...."});
        ICONS.put("jugadores", new String[]{
                "...bbb...",
                "..bbbbb..",
                "..bbbbb..",
                "...bbb...",
                ".........",
                "..bbbbb..",
                ".bbbbbbb.",
                ".bbbbbbb.",
                "........."});
        ICONS.put("estrella", new String[]{
                "....y....",
                "...yyy...",
                "...yYy...",
                "yyyyYyyyy",
                ".yyYYYyy.",
                "..yyYyy..",
                "..yyoyy..",
                ".yyo.oyy.",
                ".yo...oy."});
        ICONS.put("espada", new String[]{
                ".......ss",
                "......sws",
                ".....sws.",
                "....sws..",
                "o..sws...",
                ".oosw....",
                "..oo.....",
                ".k.oo....",
                "k...o...."});
        ICONS.put("calavera", new String[]{
                "..wwwww..",
                ".wwwwwww.",
                "wwwwwwwww",
                "wkkwwwkkw",
                "wkkwwwkkw",
                ".wwwkwww.",
                "..wwwww..",
                "..wkwkw..",
                "........."});
        ICONS.put("fuego", new String[]{
                "....r....",
                "...rr....",
                "...rfr.r.",
                "..rffrrr.",
                ".rffyffr.",
                ".rfyYyfr.",
                ".rfyYyfr.",
                "..rfyfr..",
                "...rrr..."});
        ICONS.put("diamante", new String[]{
                ".........",
                "..kkkkk..",
                ".kcwccck.",
                "kwcccccbk",
                ".kccccbk.",
                "..kccbk..",
                "...kbk...",
                "....k....",
                "........."});
        ICONS.put("rayo", new String[]{
                "....kyyk.",
                "...kyyk..",
                "..kyyk...",
                ".kyyyyyk.",
                "..kkyyk..",
                "...kyk...",
                "..kyk....",
                ".kyk.....",
                ".kk......"});
        ICONS.put("flor", new String[]{
                "..mm.mm..",
                ".mmmmmmm.",
                "..mmymm..",
                ".mmmmmmm.",
                "..mm.mm..",
                "....G....",
                ".ggG.....",
                "...Ggg...",
                "....G...."});
        ICONS.put("copo", new String[]{
                "....c....",
                ".c..c..c.",
                "..c.c.c..",
                "...ccc...",
                "ccccwcccc",
                "...ccc...",
                "..c.c.c..",
                ".c..c..c.",
                "....c...."});
        ICONS.put("nota", new String[]{
                "...PPPPPP",
                "...P....P",
                "...PPPPPP",
                "...P....P",
                "...P....P",
                ".ppP..ppP",
                "pppp.pppp",
                "pppp.pppp",
                ".pp...pp."});
        ICONS.put("trofeo", new String[]{
                ".yyyyyyy.",
                "yyYyyyyoy",
                "y.Yyyyo.y",
                ".yYyyyoy.",
                "..yyyyo..",
                "...yyo...",
                "....o....",
                "..yyyyo..",
                "..ooooo.."});
        ICONS.put("escudo", new String[]{
                "kkkkkkkkk",
                "kbbbsbbbk",
                "kbbbsbbbk",
                "ksssssssk",
                "kbbbsbbbk",
                ".kbbsbbk.",
                ".kbbsbbk.",
                "..kbsbk..",
                "...kkk..."});
    }

    private static BufferedImage pixels(String[] rows) {
        BufferedImage img = new BufferedImage(rows[0].length(), rows.length, BufferedImage.TYPE_INT_ARGB);
        for (int y = 0; y < rows.length; y++) {
            for (int x = 0; x < rows[y].length(); x++) {
                Integer c = PAL.get(rows[y].charAt(x));
                if (c != null) img.setRGB(x, y, c);
            }
        }
        return img;
    }
}
