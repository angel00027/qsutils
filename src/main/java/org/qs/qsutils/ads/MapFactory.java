package org.qs.qsutils.ads;

import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.MapMeta;
import org.bukkit.map.MapView;

import java.awt.image.BufferedImage;
import java.util.Iterator;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

public class MapFactory {

    /*
     * Caché por CLAVE DE CONTENIDO (mundo + imagen + modo + tamaño + índice).
     * Dos displays distintos que usan la misma imagen en el mismo tamaño
     * COMPARTEN el mismo MapView y el mismo ImageRenderer, en vez de crear
     * uno nuevo cada vez (principal fuente de lag / memoria).
     */
    private static final Map<String, MapView> VIEW_CACHE = new ConcurrentHashMap<>();
    private static final Map<String, ItemStack> ITEM_CACHE = new ConcurrentHashMap<>();
    private static final Map<String, ImageRenderer> RENDERER_CACHE = new ConcurrentHashMap<>();

    // =====================================================
    // MAP CREATION (OPTIMIZED / REUSED)
    // =====================================================

    public static ItemStack createMap(
            World world,
            BufferedImage image,
            String imageKey
    ) {

        MapView view =
                getOrCreateView(world, imageKey, image);

        String itemKey =
                imageKey + ":item";

        return ITEM_CACHE.computeIfAbsent(itemKey, k -> {

            ItemStack map = new ItemStack(Material.FILLED_MAP);

            MapMeta meta = (MapMeta) map.getItemMeta();

            if (meta != null) {
                meta.setMapView(view);
                map.setItemMeta(meta);
            }

            return map.clone();
        });
    }

    /*
     * Reutiliza el MapView si ya existe para ese contenido.
     * El renderer también se comparte (no se instancia uno nuevo).
     */
    public static MapView getOrCreateView(
            World world,
            String imageKey,
            BufferedImage image
    ) {

        return VIEW_CACHE.computeIfAbsent(imageKey, k -> {

            MapView v = Bukkit.createMap(world);

            v.getRenderers().clear();

            v.addRenderer(getRenderer(imageKey, image));

            return v;
        });
    }

    public static ImageRenderer getRenderer(
            String imageKey,
            BufferedImage image
    ) {

        return RENDERER_CACHE.computeIfAbsent(
                imageKey,
                k -> new ImageRenderer(image)
        );
    }

    // =====================================================
    // CLEAR
    // =====================================================

    public static void clearCache() {
        VIEW_CACHE.clear();
        ITEM_CACHE.clear();
        RENDERER_CACHE.clear();
    }

    public static void removeCache(String imageKey) {
        VIEW_CACHE.remove(imageKey);
        ITEM_CACHE.remove(imageKey + ":item");
        RENDERER_CACHE.remove(imageKey);
    }

    /*
     * Elimina todas las entradas (view + item + renderer) cuya clave
     * pertenezca a una imagen concreta, sin importar el mundo ni el display.
     */
    public static void removeAllForImage(String imageName) {

        if (imageName == null || imageName.isEmpty()) {
            return;
        }

        String marker = ":" + imageName + ":";

        Iterator<String> it = VIEW_CACHE.keySet().iterator();

        while (it.hasNext()) {

            String key = it.next();

            if (key.contains(marker)) {

                it.remove();

                ITEM_CACHE.remove(key + ":item");

                RENDERER_CACHE.remove(key);
            }
        }
    }
}