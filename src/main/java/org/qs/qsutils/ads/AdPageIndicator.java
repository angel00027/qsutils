package org.qs.qsutils.ads;

import org.bukkit.Color;
import org.bukkit.Location;
import org.bukkit.NamespacedKey;
import org.bukkit.World;
import org.bukkit.block.BlockFace;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.entity.Display;
import org.bukkit.entity.Entity;
import org.bukkit.entity.TextDisplay;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.util.Transformation;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import org.qs.qsutils.Qsutils;
import org.qs.qsutils.holomenu.HoloText;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Texto flotante "◀ Página 2/4 ▶ · ● ● ○ ○" debajo de cada anuncio con varias imágenes.
 * Se configura en config.yml -> ads.page-indicator
 */
public final class AdPageIndicator {

    private final Qsutils plugin;
    private final NamespacedKey key;
    private final Map<String, UUID> entities = new HashMap<>();

    public AdPageIndicator(Qsutils plugin) {
        this.plugin = plugin;
        this.key = new NamespacedKey(plugin, "ad_page_indicator");
    }

    private ConfigurationSection cfg() {
        ConfigurationSection s = plugin.getConfig().getConfigurationSection("ads.page-indicator");
        return s != null ? s : plugin.getConfig().createSection("ads.page-indicator");
    }

    public void update(AdDisplay display) {
        if (display == null) return;
        ConfigurationSection c = cfg();
        int total = display.getImages() == null ? 0 : display.getImages().size();

        if (!c.getBoolean("enabled", true) || total <= 1 || display.getPos1() == null
                || display.getPos2() == null || display.getPos1().getWorld() == null) {
            remove(display.getId());
            return;
        }

        int page = Math.max(0, Math.min(display.getCurrentPage(), total - 1)) + 1;
        String text = c.getString("format", "&7◀ &fPágina &#FFD166{page}&7/&f{pages} &7▶");
        if (c.getBoolean("dots", true) && total <= 12) {
            StringBuilder dots = new StringBuilder();
            for (int i = 1; i <= total; i++) {
                if (i > 1) dots.append(' ');
                dots.append(i == page ? c.getString("dot-active", "&#FFD166●") : c.getString("dot-inactive", "&8●"));
            }
            text = text + c.getString("dots-separator", "\n") + dots;
        }
        text = text.replace("{page}", String.valueOf(page)).replace("{pages}", String.valueOf(total));

        int lines = text.split("\n", -1).length;
        double height = lines * 0.25 * c.getDouble("scale", 1.0);
        Location loc = anchor(display, c.getDouble("offset-y", -0.08) - height);
        if (loc == null || !loc.isChunkLoaded()) return;

        TextDisplay td = find(display.getId(), loc.getWorld());
        if (td == null) {
            float scale = (float) c.getDouble("scale", 1.0);
            Color bg = parseColor(c.getString("background", "#90000000"));
            td = loc.getWorld().spawn(loc, TextDisplay.class, t -> {
                t.setPersistent(false);
                t.setBillboard(Display.Billboard.FIXED);
                t.setAlignment(TextDisplay.TextAlignment.CENTER);
                t.setShadowed(true);
                t.setBackgroundColor(bg);
                t.setLineWidth(400);
                t.setBrightness(new Display.Brightness(15, 15));
                t.setTransformation(new Transformation(new Vector3f(), new Quaternionf(),
                        new Vector3f(scale, scale, scale), new Quaternionf()));
                t.getPersistentDataContainer().set(key, PersistentDataType.STRING, display.getId());
            });
            entities.put(display.getId(), td.getUniqueId());
        } else if (td.getLocation().distanceSquared(loc) > 0.0001) {
            td.teleport(loc);
        }
        td.text(HoloText.parse(text, null));
    }

    private TextDisplay find(String id, World world) {
        UUID uuid = entities.get(id);
        if (uuid == null) return null;
        Entity e = world.getEntity(uuid);
        if (e instanceof TextDisplay td && td.isValid()) return td;
        entities.remove(id);
        return null;
    }

    /** Centro del borde inferior del cartel, un poco por delante de los mapas. */
    private Location anchor(AdDisplay d, double offsetY) {
        Location a = d.getPos1(), b = d.getPos2();
        BlockFace face = d.getFacing() == null ? BlockFace.NORTH : d.getFacing();
        double cx = (Math.min(a.getBlockX(), b.getBlockX()) + Math.max(a.getBlockX(), b.getBlockX())) / 2.0 + 0.5;
        double cz = (Math.min(a.getBlockZ(), b.getBlockZ()) + Math.max(a.getBlockZ(), b.getBlockZ())) / 2.0 + 0.5;
        double minY = Math.min(a.getBlockY(), b.getBlockY());

        // Los mapas quedan pegados a la cara trasera del bloque del marco
        double back = -0.5 + 0.0625 + 0.04;
        cx += face.getModX() * back;
        cz += face.getModZ() * back;

        Location loc = new Location(a.getWorld(), cx, minY + offsetY, cz);
        loc.setYaw(yaw(face));
        loc.setPitch(0);
        return loc;
    }

    private static float yaw(BlockFace f) {
        return switch (f) {
            case SOUTH -> 0f;
            case WEST -> 90f;
            case NORTH -> 180f;
            case EAST -> -90f;
            default -> 0f;
        };
    }

    private static Color parseColor(String hex) {
        try {
            String h = hex.trim().replace("#", "");
            long v = Long.parseLong(h, 16);
            if (h.length() <= 6) v |= 0xFF000000L;
            return Color.fromARGB((int) v);
        } catch (Exception e) {
            return Color.fromARGB(0x90, 0, 0, 0);
        }
    }

    public void remove(String id) {
        UUID uuid = entities.remove(id);
        if (uuid == null) return;
        Entity e = org.bukkit.Bukkit.getEntity(uuid);
        if (e != null) e.remove();
    }

    public void removeAll() {
        for (UUID uuid : entities.values()) {
            Entity e = org.bukkit.Bukkit.getEntity(uuid);
            if (e != null) e.remove();
        }
        entities.clear();
    }
}
