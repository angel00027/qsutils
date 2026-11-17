package org.qs.qsutils.util;

import org.bukkit.Bukkit;
import org.bukkit.NamespacedKey;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;

import java.lang.reflect.Method;

/**
 * Puente con QSTexturs (por reflexión: qsutils funciona igual sin él).
 * QSTexturs va primero; Nexo queda como opción si QSTexturs no tiene el item/glifo.
 */
public final class QsTexturs {

    private static final String API = "org.qs.qSTexturs.api.QSTextursAPI";
    /** Id del item de QSTexturs guardado en los iconos (sin el qs_id original de QSTexturs). */
    private static final NamespacedKey ICON_ID = new NamespacedKey("qsutils", "qst_id");

    private QsTexturs() {
    }

    public static boolean enabled() {
        return Bukkit.getPluginManager().isPluginEnabled("QSTexturs");
    }

    /**
     * Item de QSTexturs por id ("qsu_tienda_espada") o "namespace:id", para usarlo como icono:
     * sin los datos internos de QSTexturs, para que no se comporte como el item real. null si no existe.
     */
    public static ItemStack item(String id) {
        if (id == null || id.isBlank() || !enabled()) return null;
        try {
            Object stack = Class.forName(API).getMethod("findItem", String.class).invoke(null, id.trim());
            if (!(stack instanceof ItemStack item)) return null;
            item = item.clone();
            ItemMeta meta = item.getItemMeta();
            if (meta != null) {
                String full = null;
                for (NamespacedKey key : meta.getPersistentDataContainer().getKeys()) {
                    if (!key.getNamespace().equals("qstexturs")) continue;
                    if (key.getKey().equals("qs_id")) full = meta.getPersistentDataContainer().get(key, PersistentDataType.STRING);
                    meta.getPersistentDataContainer().remove(key);
                }
                if (full == null) full = id.trim();
                meta.getPersistentDataContainer().set(ICON_ID, PersistentDataType.STRING, full);
                item.setItemMeta(meta);
            }
            return item;
        } catch (Throwable t) {
            return null;
        }
    }

    /** Id corto ("qsu_tienda_espada") de un icono/item de QSTexturs, o null si no lo es. */
    public static String id(ItemStack stack) {
        if (stack == null || !stack.hasItemMeta()) return null;
        var pdc = stack.getItemMeta().getPersistentDataContainer();
        String full = pdc.get(ICON_ID, PersistentDataType.STRING);
        if (full == null) full = pdc.get(new NamespacedKey("qstexturs", "qs_id"), PersistentDataType.STRING);
        if (full == null || full.isBlank()) return null;
        int c = full.indexOf(':');
        return (c >= 0 ? full.substring(c + 1) : full).toLowerCase();
    }

    /** Reemplaza :glifos:, :shift_N:, <glyph:id> y <shift:N> (texto MiniMessage). Sin QSTexturs lo deja igual. */
    public static String mini(String text) {
        return call("parseMini", text);
    }

    /** Igual que {@link #mini} para texto con colores &amp;/§. */
    public static String legacy(String text) {
        return call("parseLegacy", text);
    }

    private static Method parseMini, parseLegacy;

    private static String call(String method, String text) {
        if (text == null || (text.indexOf(':') < 0 && text.indexOf('<') < 0) || !enabled()) return text;
        try {
            Method m = method.equals("parseMini") ? parseMini : parseLegacy;
            if (m == null) {
                m = Class.forName(API).getMethod(method, String.class);
                if (method.equals("parseMini")) parseMini = m; else parseLegacy = m;
            }
            Object r = m.invoke(null, text);
            return r instanceof String s ? s : text;
        } catch (Throwable t) {
            return text;
        }
    }
}
