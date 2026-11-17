package org.qs.qsutils.holomenu.integration;

import mp.quesito.qscosmetics.QsCosmetics;
import mp.quesito.qscosmetics.cosmetic.Category;
import mp.quesito.qscosmetics.cosmetic.Cosmetic;
import mp.quesito.qscosmetics.player.PlayerData;
import mp.quesito.qscosmetics.util.Icons;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.qs.qsutils.holomenu.HoloMenu;
import org.qs.qsutils.holomenu.HoloMenuManager;
import org.qs.qsutils.holomenu.HoloText;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * QsCosmetics en los menús 3D.
 *   source: qscosmetics                    -> un botón por categoría (alas, aura, sombrero...)
 *     source-options.category: alas        -> en vez de eso, los cosméticos de esa categoría
 *   [open] cos:<categoria>                 -> panel con los cosméticos de la categoría + "Quitar"
 *   live: "cos:alas" (cosmético) | "cos:cat=alas" (categoría con lo que llevas puesto)
 *   [cos-toggle] <id>   [cos-unequip] <categoria|all>   [cos-hide]   [cos-menu]
 */
public final class CosmeticIntegration extends BaseIntegration {

    private final QsCosmetics cos;

    public CosmeticIntegration(HoloMenuManager manager, ConfigurationSection cfg) {
        super(manager, cfg);
        this.cos = (QsCosmetics) Bukkit.getPluginManager().getPlugin("QsCosmetics");
        if (cos == null) throw new IllegalStateException("QsCosmetics no está cargado");
    }

    @Override
    public String id() {
        return "qscosmetics";
    }

    @Override
    public String prefix() {
        return "cos";
    }

    private static final Map<Category, Material> CAT_ICON = Map.of(
            Category.ALAS, Material.ELYTRA,
            Category.CABEZA, Material.GOLDEN_HELMET,
            Category.AURA, Material.BLAZE_POWDER,
            Category.ESTELA, Material.LEATHER_BOOTS,
            Category.SOMBRERO, Material.CARVED_PUMPKIN,
            Category.MUERTE, Material.SKELETON_SKULL);

    private static final Map<Category, String> CAT_NAME = Map.of(
            Category.ALAS, "Alas",
            Category.CABEZA, "Cabeza",
            Category.AURA, "Auras",
            Category.ESTELA, "Estelas",
            Category.SOMBRERO, "Sombreros",
            Category.MUERTE, "Muertes");

    private String catName(Category c) {
        return cfg.getString("categories." + c.id + ".name", CAT_NAME.getOrDefault(c, pretty(c.id)));
    }

    private ItemStack catIcon(Category c) {
        return new ItemStack(material(cfg.getString("categories." + c.id + ".icon"), CAT_ICON.getOrDefault(c, Material.CHEST)));
    }

    private ItemStack icon(Cosmetic c) {
        try {
            ItemStack it = Icons.base(c.icon, c.type.icon);
            if (it != null && !it.getType().isAir()) return it;
        } catch (Throwable ignored) {
        }
        return new ItemStack(c.type == null ? Material.BLAZE_POWDER : c.type.icon);
    }

    private String equippedId(Player p, Category cat) {
        PlayerData d = cos.players().get(p);
        return d == null ? null : d.equipped.get(cat);
    }

    // ------------------------------------------------------------------ source

    @Override
    public List<HoloMenu.Button> source(Player p, ConfigurationSection o) {
        List<HoloMenu.Button> out = new ArrayList<>();
        int span = o == null ? 1 : Math.max(1, o.getInt("span", 1));
        Category only = o == null ? null : Category.of(o.getString("category"));
        if (only != null) {
            out.addAll(cosmeticButtons(p, only, o.getBoolean("hide-locked", false)));
            for (HoloMenu.Button b : out) b.span = span;
            return out;
        }
        List<String> cats = o == null ? List.of() : o.getStringList("categories");
        for (Category c : Category.values()) {
            if (!cats.isEmpty() && !cats.contains(c.id)) continue;
            if (cos.cosmetics().byCategory(c).isEmpty() && !cats.contains(c.id)) continue;
            HoloMenu.Button b = button("cat_" + c.id, "cos:cat=" + c.id, "[open] cos:" + c.id);
            b.span = span;
            out.add(b);
        }
        return out;
    }

    private List<HoloMenu.Button> cosmeticButtons(Player p, Category cat, boolean hideLocked) {
        List<HoloMenu.Button> out = new ArrayList<>();
        for (Cosmetic c : cos.cosmetics().byCategory(cat)) {
            if (hideLocked && !cos.canUse(p, c)) continue;
            out.add(button("c_" + c.id, "cos:" + c.id, "[cos-toggle] " + c.id));
        }
        return out;
    }

    // ------------------------------------------------------------------ look

    @Override
    public HoloLook look(Player p, String key) {
        String k = key.toLowerCase(Locale.ROOT);
        if (k.startsWith("cat=")) {
            boolean remove = k.endsWith("#remove");
            Category cat = Category.of(remove ? k.substring(4, k.length() - 7) : k.substring(4));
            if (cat == null) return null;
            String eq = equippedId(p, cat);
            Cosmetic c = eq == null ? null : cos.cosmetics().get(eq);
            Map<String, String> ph = new HashMap<>();
            ph.put("category", catName(cat));
            ph.put("equipped", c == null ? cfg.getString("nothing", "&7Nada") : c.name);
            ph.put("count", String.valueOf(cos.cosmetics().byCategory(cat).size()));
            if (remove) {
                return new HoloLook(new ItemStack(Material.BARRIER), text("remove-button.label", "&c✖ Quitar", ph),
                        text("remove-button.tooltip", "&7Quitar &f{equipped}", ph), c == null, false);
            }
            ItemStack icon = c != null ? glow(icon(c)) : catIcon(cat);
            return new HoloLook(icon, text("category.label", "&f{category}", ph),
                    text("category.tooltip", "&7{category} &8· &7Puesto: &f{equipped} &8· &7{count} disponibles", ph),
                    false, false);
        }

        Cosmetic c = cos.cosmetics().get(key);
        if (c == null) return null;
        boolean equipped = c.id.equals(equippedId(p, c.category()));
        boolean can = cos.canUse(p, c);
        Map<String, String> ph = new HashMap<>();
        ph.put("name", c.name);
        ph.put("category", catName(c.category()));
        ph.put("description", c.description == null || c.description.isEmpty() ? "" : c.description.get(0));
        ItemStack icon = icon(c);
        String st = equipped ? "equipped" : can ? "available" : "locked";
        if (equipped) glow(icon);
        String label = text("states." + st + ".label", switch (st) {
            case "equipped" -> "&a● {name}";
            case "locked" -> "&8{name}";
            default -> "&f{name}";
        }, ph);
        String tip = text("states." + st + ".tooltip", switch (st) {
            case "equipped" -> "&a{name} &8· &aPuesto &8· &7Clic para quitar";
            case "locked" -> "&8{name} &8· &cBloqueado";
            default -> "&f{name} &8· &7Clic para ponértelo";
        }, ph);
        return new HoloLook(icon, label, tip, false, !can);
    }

    // ------------------------------------------------------------------ panel de categoría

    @Override
    public HoloMenu menu(Player p, String key) {
        Category cat = Category.of(key);
        if (cat == null) return null;
        Map<String, String> ph = new HashMap<>();
        ph.put("category", catName(cat));
        Map<String, Object> def = new LinkedHashMap<>();
        def.put("theme", "rosa");
        def.put("title", "<gradient:#FFE3F6:#FF5FC8><b>COSMÉTICOS</b></gradient>");
        def.put("title-icon", CAT_ICON.getOrDefault(cat, Material.CHEST).name());
        def.put("subtitle", "<#FFB3E6><b>{category}");
        def.put("columns", 5);
        def.put("rows", 2);
        def.put("back", "cosmeticos");
        HoloMenu m = template("category-menu", "cos:" + cat.id, ph, def);

        List<HoloMenu.Button> list = new ArrayList<>();
        HoloMenu.Button remove = button("remove", "cos:cat=" + cat.id + "#remove", "[cos-unequip] " + cat.id);
        remove.pinned = true;
        list.add(remove);
        list.addAll(cosmeticButtons(p, cat, cfg.getBoolean("hide-locked", false)));
        list.addAll(m.buttons);
        m.buttons.clear();
        m.buttons.addAll(list);
        return m;
    }

    // ------------------------------------------------------------------ acciones

    @Override
    public boolean action(Player p, String tag, String arg) {
        switch (tag) {
            case "cos-toggle" -> {
                Cosmetic c = arg == null ? null : cos.cosmetics().get(arg.trim());
                if (c == null) p.sendMessage(HoloText.parse("&cEse cosmético no existe.", p));
                else cos.service().toggle(p, c);
                manager.refreshLive(p);
                return true;
            }
            case "cos-unequip" -> {
                String a = arg == null ? "all" : arg.trim();
                if (a.equalsIgnoreCase("all") || a.equalsIgnoreCase("todo")) cos.service().unequipAll(p, true);
                else {
                    Category cat = Category.of(a);
                    if (cat != null) cos.service().unequip(p, cat, true);
                }
                manager.refreshLive(p);
                return true;
            }
            case "cos-hide" -> {
                cos.service().toggleHideOthers(p);
                return true;
            }
            case "cos-menu" -> {
                manager.close(p, false);
                p.performCommand("cosmeticos");
                return true;
            }
            default -> {
                return false;
            }
        }
    }
}
