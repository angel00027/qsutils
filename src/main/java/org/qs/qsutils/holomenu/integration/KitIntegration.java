package org.qs.qsutils.holomenu.integration;

import mp.quesito.qskit.Qskit;
import mp.quesito.qskit.gui.MenuRenderer;
import mp.quesito.qskit.managers.KitManager;
import mp.quesito.qskit.models.Kit;
import mp.quesito.qskit.service.KitService;
import mp.quesito.qskit.utils.TimeUtil;
import net.kyori.adventure.text.Component;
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
 * QsKit en los menús 3D.
 *   source: qskit                 -> un botón por kit (icono según su estado: disponible, cooldown...)
 *   live: "kit:vip"               -> botón que cambia solo al reclamar / pasar el cooldown
 *   [open] kit:vip                -> panel con los items del kit + botón Reclamar
 *   [kit-claim] vip               -> reclama el kit (con todas las comprobaciones de QsKit)
 */
public final class KitIntegration extends BaseIntegration {

    private final Qskit qskit;

    public KitIntegration(HoloMenuManager manager, ConfigurationSection cfg) {
        super(manager, cfg);
        this.qskit = (Qskit) Bukkit.getPluginManager().getPlugin("Qskit");
        if (qskit == null) throw new IllegalStateException("Qskit no está cargado");
    }

    @Override
    public String id() {
        return "qskit";
    }

    @Override
    public String prefix() {
        return "kit";
    }

    private Kit kit(String name) {
        return name == null ? null : qskit.getKitManager().getKit(name.toLowerCase(Locale.ROOT));
    }

    private static String stateKey(KitService.State st) {
        return switch (st) {
            case AVAILABLE -> "available";
            case COOLDOWN -> "cooldown";
            case NO_PERMISSION -> "no-permission";
            case CLAIMED_ONCE -> "claimed";
            case REQUIREMENTS -> "requirements";
        };
    }

    private Map<String, String> ph(Player p, Kit kit, KitService.State st) {
        Map<String, String> ph = new HashMap<>();
        String dn = kit.getDisplayName();
        ph.put("kit", kit.getName());
        ph.put("name", dn.equalsIgnoreCase(kit.getName()) ? pretty(dn) : dn);
        long left = st == KitService.State.COOLDOWN ? qskit.getKitService().remaining(p, kit) : 0;
        ph.put("time", TimeUtil.format(Math.max(0, left)));
        ph.put("price", kit.getPrice() > 0 ? KitService.formatPrice(kit.getPrice()) : "");
        ph.put("items", String.valueOf(kit.getItems().size()));
        List<String> req = st == KitService.State.REQUIREMENTS ? qskit.getKitService().requirementLines(p, kit) : List.of();
        ph.put("requirements", String.join(" &8· ", req));
        return ph;
    }

    // ------------------------------------------------------------------ source

    @Override
    public List<HoloMenu.Button> source(Player player, ConfigurationSection o) {
        List<String> only = o == null ? List.of() : o.getStringList("kits");
        boolean hideLocked = o != null && o.getBoolean("hide-no-permission", false);
        String click = o == null ? "preview" : o.getString("click", "preview");
        int span = o == null ? 1 : Math.max(1, o.getInt("span", 1));

        List<Kit> kits = new ArrayList<>();
        if (!only.isEmpty()) {
            for (String n : only) {
                Kit k = kit(n);
                if (k != null) kits.add(k);
            }
        } else {
            kits.addAll(qskit.getKitManager().getAllKits());
            kits.sort(KitManager.byName());
        }

        List<HoloMenu.Button> out = new ArrayList<>();
        for (Kit k : kits) {
            if (hideLocked && qskit.getKitService().state(player, k) == KitService.State.NO_PERMISSION) continue;
            HoloMenu.Button b = click.equalsIgnoreCase("claim")
                    ? button(k.getName(), "kit:" + k.getName(), "[kit-claim] " + k.getName())
                    : button(k.getName(), "kit:" + k.getName(), "[open] kit:" + k.getName());
            b.span = span;
            out.add(b);
        }
        return out;
    }

    // ------------------------------------------------------------------ look

    @Override
    public HoloLook look(Player p, String key) {
        boolean claimBtn = key.endsWith("#claim");
        Kit kit = kit(claimBtn ? key.substring(0, key.length() - 6) : key);
        if (kit == null) return null;
        KitService.State st = qskit.getKitService().state(p, kit);
        String sk = stateKey(st);
        Map<String, String> ph = ph(p, kit, st);

        if (claimBtn) {
            Map<String, String> defLabel = Map.of(
                    "available", "&a&l✔ RECLAMAR",
                    "cooldown", "&e⌚ {time}",
                    "no-permission", "&c✖ Sin permiso",
                    "claimed", "&7✔ Reclamado",
                    "requirements", "&6✖ Requisitos");
            Map<String, String> defIcon = Map.of(
                    "available", "LIME_DYE", "cooldown", "CLOCK", "no-permission", "BARRIER",
                    "claimed", "GRAY_DYE", "requirements", "REDSTONE");
            String label = text("claim-button." + sk + ".label", defLabel.get(sk), ph);
            String tip = text("claim-button." + sk + ".tooltip", tooltipDefault(sk, true), ph);
            ItemStack icon = new ItemStack(material(cfg.getString("claim-button." + sk + ".icon"),
                    material(defIcon.get(sk), Material.LIME_DYE)));
            if (st == KitService.State.AVAILABLE) glow(icon);
            return new HoloLook(icon, label, tip, st != KitService.State.AVAILABLE, false);
        }

        Map<String, String> defLabel = Map.of(
                "available", "&a{name}",
                "cooldown", "&e⌚ {time}",
                "no-permission", "&7{name}",
                "claimed", "&7{name}",
                "requirements", "&6{name}");
        ItemStack icon = MenuRenderer.kitIcon(qskit, p, kit, st);
        String label = text("states." + sk + ".label", defLabel.get(sk), ph);
        String tip = text("states." + sk + ".tooltip", tooltipDefault(sk, false), ph);
        // bloqueado => se ve apagado pero se puede pulsar para ver lo que trae
        return new HoloLook(icon, label, tip, false, st != KitService.State.AVAILABLE);
    }

    private static String tooltipDefault(String sk, boolean claim) {
        return switch (sk) {
            case "available" -> claim ? "&a¡Clic para reclamar &f{name}&a!"
                    : "&a¡Disponible! &8· &7Clic para ver lo que trae";
            case "cooldown" -> "&e{name} &7estará disponible en &f{time}";
            case "no-permission" -> "&cNo tienes permiso para el kit &f{name}";
            case "claimed" -> "&7Ya reclamaste el kit &f{name}";
            default -> "&6Te faltan requisitos: {requirements}";
        };
    }

    // ------------------------------------------------------------------ panel con los items

    @Override
    public HoloMenu menu(Player p, String key) {
        Kit kit = kit(key);
        if (kit == null) return null;
        KitService.State st = qskit.getKitService().state(p, kit);
        Map<String, String> ph = ph(p, kit, st);

        Map<String, Object> def = new LinkedHashMap<>();
        def.put("theme", "naranja");
        def.put("title", "<gradient:#FFE29A:#FF8A1F><b>KITS</b></gradient>");
        def.put("title-icon", "CHEST");
        def.put("subtitle", "<#FFC266><b>{name}</b> <gray>· {items} items");
        def.put("columns", 5);
        def.put("rows", 2);
        HoloMenu m = template("preview-menu", "kit:" + kit.getName(), ph, def);

        HoloMenu.Button claim = button("claim", "kit:" + kit.getName() + "#claim", "[kit-claim] " + kit.getName());
        claim.pinned = true;
        claim.span = Math.max(1, Math.min(m.columns, cfg.getInt("claim-button.span", 2)));
        List<HoloMenu.Button> list = new ArrayList<>();
        list.add(claim);

        int i = 0;
        for (ItemStack it : kit.getItems().values()) {
            if (it == null || it.getType().isAir()) continue;
            HoloMenu.Button b = new HoloMenu.Button();
            b.id = "item" + (i++);
            b.stack = it.clone();
            b.name = it.getAmount() > 1 ? "&fx" + it.getAmount() : "";
            Component name = itemName(it);
            b.tooltipC = it.getAmount() > 1
                    ? name.append(HoloText.parse(" &7x" + it.getAmount(), p)) : name;
            list.add(b);
        }
        list.addAll(m.buttons);
        m.buttons.clear();
        m.buttons.addAll(list);
        return m;
    }

    // ------------------------------------------------------------------ acciones

    @Override
    public boolean action(Player p, String tag, String arg) {
        switch (tag) {
            case "kit-claim" -> {
                Kit kit = kit(arg);
                if (kit == null) {
                    p.sendMessage(HoloText.parse("&cEl kit &f" + arg + " &cno existe.", p));
                } else {
                    qskit.getKitService().claim(p, kit);
                    manager.refreshLive(p);
                }
                return true;
            }
            case "kit-preview" -> {
                p.performCommand("qskit preview " + arg);
                return true;
            }
            default -> {
                return false;
            }
        }
    }
}
