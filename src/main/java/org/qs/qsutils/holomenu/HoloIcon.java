package org.qs.qsutils.holomenu;

import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemFlag;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.inventory.meta.SkullMeta;
import org.qs.qsutils.util.HeadUtil;

import java.lang.reflect.Method;

/**
 * Icono de un botón 3D. Se puede definir como:
 *   icon: DIAMOND
 * o
 *   icon:
 *     material: PAPER
 *     item-model: "nexo:icono_tienda"   # 1.21.4+ (modelo del resource pack)
 *     custom-model-data: 1001
 *     qstexturs: "icono_tienda"         # item de QSTexturs (id o namespace:id)
 *     nexo: "icono_tienda"              # item de Nexo (opcional; también busca primero en QSTexturs)
 *     head: "<base64 / url / nombre>"   # cabeza personalizada
 *     glow: true
 *     scale: 1.2
 */
public final class HoloIcon {

    public Material material = Material.PAPER;
    public String itemModel;
    public int customModelData;
    public String nexo;
    public String head;
    public boolean glow;
    public double scale = 1.0;

    public static HoloIcon of(Material material) {
        HoloIcon icon = new HoloIcon();
        icon.material = material;
        return icon;
    }

    public static HoloIcon parse(ConfigurationSection parent, String key) {
        if (parent == null || !parent.contains(key)) return null;

        HoloIcon icon = new HoloIcon();
        if (parent.isConfigurationSection(key)) {
            ConfigurationSection s = parent.getConfigurationSection(key);
            icon.material = material(s.getString("material", "PAPER"));
            icon.itemModel = s.getString("item-model");
            icon.customModelData = s.getInt("custom-model-data", 0);
            icon.nexo = s.getString("qstexturs", s.getString("qst", s.getString("nexo")));
            icon.head = s.getString("head");
            icon.glow = s.getBoolean("glow", false);
            icon.scale = s.getDouble("scale", 1.0);
        } else {
            String raw = parent.getString(key, "");
            if (raw.isBlank() || raw.equalsIgnoreCase("none")) return null;
            String low = raw.toLowerCase();
            if (low.startsWith("qstexturs:") && !raw.contains("/")) {
                icon.nexo = raw.substring(10);
            } else if (low.startsWith("qst:") && !raw.contains("/")) {
                icon.nexo = raw.substring(4);
            } else if (low.startsWith("nexo:") && !raw.contains("/")) {
                icon.nexo = raw.substring(5);
            } else {
                icon.material = material(raw);
            }
        }
        return icon;
    }

    private static Material material(String name) {
        Material m = Material.matchMaterial(name == null ? "PAPER" : name.trim());
        return m == null || !m.isItem() ? Material.PAPER : m;
    }

    public ItemStack build(Player viewer) {
        ItemStack item = null;

        if (nexo != null && !nexo.isBlank()) {
            item = nexoItem(nexo);
        }
        if (item == null && head != null && !head.isBlank()) {
            try {
                item = HeadUtil.customHead(" ", HoloText.placeholders(head, viewer), viewer);
            } catch (Throwable ignored) {
            }
        }
        if (item == null) {
            item = new ItemStack(material);
            if (material == Material.PLAYER_HEAD && viewer != null) {
                ItemMeta meta = item.getItemMeta();
                if (meta instanceof SkullMeta skull) {
                    skull.setOwningPlayer(viewer);
                    item.setItemMeta(skull);
                }
            }
        }

        ItemMeta meta = item.getItemMeta();
        if (meta != null) {
            if (customModelData > 0) {
                meta.setCustomModelData(customModelData);
            }
            if (itemModel != null && !itemModel.isBlank()) {
                NamespacedKey key = NamespacedKey.fromString(itemModel.toLowerCase());
                if (key != null) {
                    try {
                        // ItemMeta#setItemModel existe desde 1.21.4 (reflexión para compilar con la API 1.21)
                        Method m = ItemMeta.class.getMethod("setItemModel", NamespacedKey.class);
                        m.invoke(meta, key);
                    } catch (Throwable ignored) {
                    }
                }
            }
            if (glow) {
                meta.addEnchant(Enchantment.UNBREAKING, 1, true);
                meta.addItemFlags(ItemFlag.HIDE_ENCHANTS);
            }
            item.setItemMeta(meta);
        }
        return item;
    }

    /** Item personalizado por id: primero QSTexturs, luego Nexo (si está instalado). */
    public static ItemStack nexoItem(String id) {
        if (id == null || id.isBlank()) return null;
        ItemStack qst = org.qs.qsutils.util.QsTexturs.item(id);
        if (qst != null) return qst;
        if (!Bukkit.getPluginManager().isPluginEnabled("Nexo")) return null;
        try {
            Class<?> items = Class.forName("com.nexomc.nexo.api.NexoItems");
            Object builder = items.getMethod("itemFromId", String.class).invoke(null, id);
            if (builder == null) return null;
            Object built = builder.getClass().getMethod("build").invoke(builder);
            return built instanceof ItemStack stack ? stack.clone() : null;
        } catch (Throwable t) {
            return null;
        }
    }

    /** Id del item de QSTexturs o de Nexo ("qsc_rango_novato"), o null si no es de ninguno. */
    public static String nexoId(ItemStack stack) {
        String qst = org.qs.qsutils.util.QsTexturs.id(stack);
        if (qst != null) return qst;
        if (stack == null || !Bukkit.getPluginManager().isPluginEnabled("Nexo")) return null;
        try {
            Class<?> items = Class.forName("com.nexomc.nexo.api.NexoItems");
            Object id = items.getMethod("idFromItem", ItemStack.class).invoke(null, stack);
            return id instanceof String s && !s.isBlank() ? s : null;
        } catch (Throwable t) {
            return null;
        }
    }
}
