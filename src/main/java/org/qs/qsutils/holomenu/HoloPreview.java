package org.qs.qsutils.holomenu;

import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.entity.EntityType;

/**
 * Vista previa 3D de un menú o de un botón: un mob vanilla o un modelo de BetterModel
 * con título y descripción, en un panel al lado del menú.
 *
 *   preview: ZOMBIE                 # mob vanilla
 *   preview: "forestpets_owl"       # modelo de BetterModel o de ModelEngine (busca en los dos)
 *   preview: "meg:dragon"           # forzar ModelEngine  ("bm:..." fuerza BetterModel)
 *   preview:
 *     entity: ALLAY                 # o  model: "forestpets_owl"
 *     engine: auto                  # auto | bettermodel | modelengine (solo con model)
 *     animation: idle               # solo modelos
 *     scale: 1.0                    # multiplica el tamaño (ya se ajusta solo al panel)
 *     fit: true                     # false = no ajustar: "scale" es el tamaño real
 *     offset-x / offset-y / offset-z  # mover el modelo dentro del panel (bloques)
 *     title-scale / description-scale # tamaño de los textos
 *     rotate: 1.5                   # grados por tick (0 = quieto)
 *     yaw: 0                        # giro inicial
 *     baby: false
 *     title: "&6Allay"
 *     description:
 *       - "&7Te sigue y recoge"
 *       - "&7los items que le das"
 */
public final class HoloPreview {

    public EntityType entity;
    public String model;
    public HoloIcon item;                    // item grande (wiki de items) en vez de mob / modelo
    public String animation;
    /** auto | bettermodel | modelengine */
    public String engine = "auto";
    public double scale = 1.0;
    public double rotate = Double.NaN;       // NaN = valor de settings.preview
    public double yaw;
    public boolean baby;
    public String title = "";
    public String description = "";
    public boolean fit = true;               // ajustar solo al hueco; false = "scale" es el tamaño real
    public double offsetX, offsetY, offsetZ; // mover el mob / modelo (derecha, arriba, hacia el jugador)
    public double titleScale = Double.NaN;
    public double descriptionScale = Double.NaN;

    public static HoloPreview parse(ConfigurationSection parent, String key) {
        if (parent == null || !parent.contains(key)) return null;
        HoloPreview p = new HoloPreview();
        if (parent.isConfigurationSection(key)) {
            ConfigurationSection s = parent.getConfigurationSection(key);
            p.entity = entity(s.getString("entity"));
            p.model = s.getString("model");
            p.item = HoloIcon.parse(s, "item");
            p.animation = s.getString("animation");
            p.engine = s.getString("engine", "auto").toLowerCase();
            p.scale = Math.max(0.05, s.getDouble("scale", 1.0));
            p.rotate = s.contains("rotate") ? s.getDouble("rotate") : Double.NaN;
            p.fit = s.getBoolean("fit", true);
            p.offsetX = s.getDouble("offset-x", 0);
            p.offsetY = s.getDouble("offset-y", 0);
            p.offsetZ = s.getDouble("offset-z", 0);
            p.titleScale = s.contains("title-scale") ? s.getDouble("title-scale") : Double.NaN;
            p.descriptionScale = s.contains("description-scale") ? s.getDouble("description-scale") : Double.NaN;
            p.yaw = s.getDouble("yaw", 0);
            p.baby = s.getBoolean("baby", false);
            p.title = s.getString("title", "");
            p.description = s.isList("description")
                    ? String.join("\n", s.getStringList("description"))
                    : s.getString("description", "");
        } else {
            String raw = parent.getString(key, "").trim();
            if (raw.isEmpty() || raw.equalsIgnoreCase("none")) return null;
            p.entity = entity(raw);
            if (p.entity == null) p.model = raw;
        }
        p.splitEnginePrefix();
        return p;
    }

    /** "meg:dragon" / "modelengine:dragon" / "bm:owl" / "bettermodel:owl" -> engine + model. */
    private void splitEnginePrefix() {
        if (model == null) return;
        int c = model.indexOf(':');
        if (c <= 0) return;
        String pre = model.substring(0, c).toLowerCase();
        switch (pre) {
            case "meg", "modelengine" -> engine = "modelengine";
            case "bm", "bettermodel" -> engine = "bettermodel";
            default -> {
                return;
            }
        }
        model = model.substring(c + 1).trim();
    }

    /** Solo mobs (seres vivos) que se pueden hacer aparecer. */
    private static EntityType entity(String name) {
        if (name == null || name.isBlank()) return null;
        try {
            EntityType t = EntityType.valueOf(name.trim().toUpperCase().replace(' ', '_').replace('-', '_'));
            return t.isSpawnable() && t.isAlive() ? t : null;
        } catch (IllegalArgumentException e) {
            return null;
        }
    }
}
