package org.qs.qsutils.holomenu.integration;

import dev.espi.protectionstones.PSRegion;
import mp.quesito.qsProteccion.QsProteccion;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.block.Block;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.qs.qsutils.holomenu.HoloMenu;
import org.qs.qsutils.holomenu.HoloMenuManager;
import org.qs.qsutils.holomenu.HoloText;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * QsProteccion (ProtectionStones) en los menús 3D.
 *   source: qsproteccion        -> un botón por cada protección tuya; clic = menú de acciones de QsProteccion
 *     source-options.click: manage (por defecto) | home
 *   live: "prot:count" | "prot:<id>"
 *   [prot-manage] <id>   [prot-home] <id>   [prot-menu]
 */
public final class ProtectionIntegration extends BaseIntegration {

    private final QsProteccion prot;

    public ProtectionIntegration(HoloMenuManager manager, ConfigurationSection cfg) {
        super(manager, cfg);
        this.prot = QsProteccion.getInstance();
        if (prot == null) throw new IllegalStateException("QsProteccion no está cargado");
    }

    @Override
    public String id() {
        return "qsproteccion";
    }

    @Override
    public String prefix() {
        return "prot";
    }

    private List<PSRegion> regions(Player p) {
        try {
            List<PSRegion> list = new ArrayList<>(prot.getMenuProtecciones().getRegionesDelJugador(p.getUniqueId()));
            list.sort(Comparator.comparing(r -> name(r).toLowerCase()));
            return list;
        } catch (Throwable e) {
            return List.of();
        }
    }

    private PSRegion find(Player p, String id) {
        if (id == null) return null;
        for (PSRegion r : regions(p)) {
            if (r.getId().equalsIgnoreCase(id) || id.equalsIgnoreCase(r.getName())) return r;
        }
        return null;
    }

    private String name(PSRegion r) {
        try {
            String alias = prot.getNivelManager() == null ? null : prot.getNivelManager().getStoredAlias(r);
            if (alias != null && !alias.isBlank()) return alias;
        } catch (Throwable ignored) {
        }
        return r.getName() != null && !r.getName().isBlank() ? r.getName() : r.getId();
    }

    // ------------------------------------------------------------------ source

    @Override
    public List<HoloMenu.Button> source(Player p, ConfigurationSection o) {
        String click = o == null ? "manage" : o.getString("click", "manage");
        int span = o == null ? 1 : Math.max(1, o.getInt("span", 1));
        List<HoloMenu.Button> out = new ArrayList<>();
        for (PSRegion r : regions(p)) {
            HoloMenu.Button b = click.equalsIgnoreCase("home")
                    ? button("r_" + r.getId(), "prot:" + r.getId(), "[close]", "[prot-home] " + r.getId())
                    : button("r_" + r.getId(), "prot:" + r.getId(), "[close]", "[prot-manage] " + r.getId());
            b.span = span;
            out.add(b);
        }
        return out;
    }

    // ------------------------------------------------------------------ look

    @Override
    public HoloLook look(Player p, String key) {
        if (key.equalsIgnoreCase("count")) {
            int n = regions(p).size();
            Map<String, String> ph = Map.of("count", String.valueOf(n));
            return new HoloLook(new ItemStack(Material.BEACON), text("count.label", "&b{count} protecciones", ph),
                    text("count.tooltip", "&7Tienes &b{count} &7protecciones", ph), false, n == 0);
        }
        PSRegion r = find(p, key);
        if (r == null) return null;
        Map<String, String> ph = new HashMap<>();
        ph.put("name", name(r));
        ph.put("id", r.getId());
        ph.put("world", r.getWorld() == null ? "" : r.getWorld().getName());
        int level = 0;
        try {
            level = prot.getNivelManager() == null ? 0 : prot.getNivelManager().getNivelActual(r);
        } catch (Throwable ignored) {
        }
        ph.put("level", String.valueOf(level));
        ph.put("members", String.valueOf(r.getMembers() == null ? 0 : r.getMembers().size()));
        Location home = r.getHome();
        ph.put("x", home == null ? "?" : String.valueOf(home.getBlockX()));
        ph.put("y", home == null ? "?" : String.valueOf(home.getBlockY()));
        ph.put("z", home == null ? "?" : String.valueOf(home.getBlockZ()));
        boolean owner = r.getOwners() != null && r.getOwners().contains(p.getUniqueId());
        ph.put("role", owner ? cfg.getString("owner", "Dueño") : cfg.getString("member", "Miembro"));

        ItemStack icon;
        try {
            Block b = r.getProtectBlock();
            icon = b != null && b.getType().isItem() && !b.getType().isAir() ? new ItemStack(b.getType()) : new ItemStack(Material.BEACON);
        } catch (Throwable e) {
            icon = new ItemStack(Material.BEACON);
        }
        if (owner) glow(icon);
        return new HoloLook(icon, text("region.label", "&e{name}", ph),
                text("region.tooltip", "&e{name} &8· &7{role} &8· &7Nv.&f{level} &8· &7{world} &f{x} {y} {z} &8· &7{members} miembros", ph),
                false, false);
    }

    @Override
    public HoloMenu menu(Player p, String key) {
        return null;
    }

    // ------------------------------------------------------------------ acciones

    @Override
    public boolean action(Player p, String tag, String arg) {
        switch (tag) {
            case "prot-manage" -> {
                PSRegion r = find(p, arg);
                if (r == null) {
                    p.sendMessage(HoloText.parse("&cNo encontré esa protección.", p));
                    return true;
                }
                manager.close(p, false);
                prot.getMenuAccionesProteccion().abrir(p, r);
                return true;
            }
            case "prot-home" -> {
                PSRegion r = find(p, arg);
                Location home = r == null ? null : r.getHome();
                if (home == null) {
                    p.sendMessage(HoloText.parse("&cEsa protección no tiene casa.", p));
                    return true;
                }
                manager.close(p, false);
                p.teleportAsync(home);
                return true;
            }
            case "prot-menu" -> {
                manager.close(p, false);
                p.performCommand("misprote");
                return true;
            }
            default -> {
                return false;
            }
        }
    }
}
