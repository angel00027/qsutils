package org.qs.qsutils.holomenu;

import org.bukkit.Color;
import org.bukkit.configuration.ConfigurationSection;

import java.util.ArrayList;
import java.util.List;

/** Definición (leída de holomenus.yml) de un menú holográfico 3D. */
public final class HoloMenu {

    public String id;
    public Theme theme;
    public String title = "&6&lMENÚ";
    public HoloIcon titleIcon;
    public String subtitle = "";
    public int columns = 5;
    public int rows = 2;
    public double scale = 1.0;
    public double distance = -1;     // -1 => valor global
    public String permission;
    public String back;              // menú al que vuelve el botón "Volver" (opcional)
    public String hint;              // texto en la actionbar cuando no miras ningún botón
    public String bedrockCommand;    // jugadores de Bedrock (Geyser) => se ejecuta esto si bedrock-form: false
    public boolean bedrockForm = true; // Bedrock => formulario con los mismos botones
    public List<String> openActions = new ArrayList<>();
    public final List<Button> buttons = new ArrayList<>();
    public String source;                       // qskit / qscrates / qspets => botones automáticos
    public ConfigurationSection sourceOptions;  // opciones de source (filtros, orden...)
    public boolean generated;                   // panel creado al vuelo (contenido de kit, premios...)
    public HoloPreview preview;                 // mob / modelo que se ve al abrir (panel lateral)
    public boolean previewRight;                // panel de vista previa a la derecha (por defecto izquierda)
    public double previewWidth = 1.9;
    public double previewHeight = -1;           // -1 => mismo alto que el menú
    public double previewGap = 0.10;            // separación con el menú
    public double previewOffsetY;               // subir / bajar el panel de vista previa
    public Boolean stayOpen;                    // no cerrar por tiempo ni por alejarse (null => automático)

    public int perPage() {
        return Math.max(1, columns * rows);
    }

    /** Páginas teniendo en cuenta que un botón puede ocupar varias columnas (span). */
    public List<List<Button>> paginate(List<Button> all, java.util.function.Predicate<Button> visible) {
        List<List<Button>> pages = new ArrayList<>();
        List<Button> pinned = new ArrayList<>();
        List<Button> normal = new ArrayList<>();
        for (Button b : all) {
            if (!visible.test(b)) continue;
            (b.pinned ? pinned : normal).add(b);
        }
        List<Button> current = new ArrayList<>();
        int[] pos = {0, 0};
        placeAll(pinned, current, pos);
        int pinnedCol = pos[0], pinnedRow = pos[1];
        int pinnedCount = current.size();
        // si los fijos llenan la página entera no se repiten
        boolean repeat = pinnedCount > 0 && pinnedRow < rows;
        int col = pinnedCol, row = pinnedRow;

        for (Button b : normal) {
            int span = Math.min(Math.max(1, b.span), columns);

            if (col + span > columns) { // no cabe en esta fila
                col = 0;
                row++;
            }
            if (row >= rows) {          // página llena
                pages.add(current);
                current = new ArrayList<>();
                col = 0;
                row = 0;
                if (repeat) {
                    int[] p = {0, 0};
                    placeAll(pinned, current, p);
                    col = p[0];
                    row = p[1];
                }
            }
            b.layoutCol = col;
            b.layoutRow = row;
            current.add(b.copyLayout());
            col += span;
        }
        if (!current.isEmpty() || pages.isEmpty()) pages.add(current);
        return pages;
    }

    private void placeAll(List<Button> list, List<Button> out, int[] pos) {
        for (Button b : list) {
            int span = Math.min(Math.max(1, b.span), columns);
            if (pos[0] + span > columns) {
                pos[0] = 0;
                pos[1]++;
            }
            if (pos[1] >= rows) return;
            b.layoutCol = pos[0];
            b.layoutRow = pos[1];
            out.add(b.copyLayout());
            pos[0] += span;
        }
        if (pos[0] >= columns) {
            pos[0] = 0;
            pos[1]++;
        }
    }

    // =====================================================================
    // BOTÓN
    // =====================================================================
    public static final class Button {
        public String id;
        public HoloIcon icon;
        public String name = "";
        public String tooltip = "";
        public List<String> actions = new ArrayList<>();
        public String permission;
        public boolean hideWithoutPermission;
        public String noPermissionTooltip;
        public int span = 1;
        public String live;               // "kit:vip" => icono/nombre/tooltip según el estado real
        public boolean pinned;            // aparece en todas las páginas (ej. "Reclamar")
        public org.bukkit.inventory.ItemStack stack;   // icono directo (items de un kit, premios...)
        public net.kyori.adventure.text.Component tooltipC;
        public String bedrockIcon;        // textura de Bedrock ("textures/items/diamond") o URL
        public HoloPreview preview;       // mob / modelo que se ve al mirar este botón

        // calculado al paginar
        public int layoutCol, layoutRow;

        Button copyLayout() {
            Button b = new Button();
            b.id = id;
            b.icon = icon;
            b.name = name;
            b.tooltip = tooltip;
            b.actions = actions;
            b.permission = permission;
            b.hideWithoutPermission = hideWithoutPermission;
            b.noPermissionTooltip = noPermissionTooltip;
            b.span = span;
            b.live = live;
            b.pinned = pinned;
            b.stack = stack;
            b.tooltipC = tooltipC;
            b.bedrockIcon = bedrockIcon;
            b.preview = preview;
            b.layoutCol = layoutCol;
            b.layoutRow = layoutRow;
            return b;
        }

        public static Button parse(String id, ConfigurationSection s) {
            Button b = new Button();
            b.id = id;
            b.icon = HoloIcon.parse(s, "icon");
            b.name = s.getString("name", id);
            b.tooltip = s.getString("tooltip", "");
            b.actions = new ArrayList<>(s.getStringList("actions"));
            if (b.actions.isEmpty() && s.isString("action")) b.actions.add(s.getString("action"));
            b.permission = s.getString("permission");
            b.hideWithoutPermission = s.getBoolean("hide-without-permission", false);
            b.noPermissionTooltip = s.getString("no-permission-tooltip");
            b.span = Math.max(1, s.getInt("span", 1));
            b.live = s.getString("live");
            b.pinned = s.getBoolean("pinned", false);
            b.bedrockIcon = s.getString("bedrock-icon");
            b.preview = HoloPreview.parse(s, "preview");
            return b;
        }
    }

    // =====================================================================
    // TEMA (colores del panel)
    // =====================================================================
    public static final class Theme {
        public Color border = argb("#FF8A1F");
        public Color background = argb("#24120A");
        public Color header = argb("#2E170B");
        public Color button = argb("#4A2814");
        public Color buttonBorder = argb("#B4561A");
        public Color buttonHover = argb("#FF9A2E");
        public Color buttonHoverBorder = argb("#FFE0A0");
        public Color disabled = argb("#2B211C");
        public String text = "&f";
        public String footerText = "&7";
        public double corner = 0.05;
        /** nombre en "themes:" (null = tema por defecto) */
        public String name;

        static Theme parse(ConfigurationSection s) {
            Theme t = new Theme();
            if (s == null) return t;
            t.border = argb(s.getString("border", "#FF8A1F"));
            t.background = argb(s.getString("background", "#24120A"));
            t.header = argb(s.getString("header", "#2E170B"));
            t.button = argb(s.getString("button", "#4A2814"));
            t.buttonBorder = argb(s.getString("button-border", "#B4561A"));
            t.buttonHover = argb(s.getString("button-hover", "#FF9A2E"));
            t.buttonHoverBorder = argb(s.getString("button-hover-border", "#FFE0A0"));
            t.disabled = argb(s.getString("button-disabled", "#2B211C"));
            t.text = s.getString("text", "&f");
            t.footerText = s.getString("footer-text", "&7");
            t.corner = s.getDouble("corner", 0.05);
            return t;
        }

        /** "#RRGGBB" o "#AARRGGBB". */
        public static Color argb(String hex) {
            try {
                String h = hex.trim().replace("#", "");
                long v = Long.parseLong(h, 16);
                if (h.length() <= 6) v |= 0xFF000000L;
                return Color.fromARGB((int) v);
            } catch (Exception e) {
                return Color.fromARGB(255, 40, 20, 10);
            }
        }
    }
}
