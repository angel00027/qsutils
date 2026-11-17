package org.qs.qsutils.holomenu.integration;

import mp.quesito.qspets.api.QsPetsAPI;
import mp.quesito.qspets.pet.ActivePet;
import mp.quesito.qspets.pet.PetData;
import mp.quesito.qspets.pet.PetManager;
import mp.quesito.qspets.pet.PetType;
import mp.quesito.qspets.pet.PlayerProfile;
import mp.quesito.qspets.util.Icons;
import org.bukkit.Material;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.qs.qsutils.holomenu.HoloMenu;
import org.qs.qsutils.holomenu.HoloMenuManager;
import org.qs.qsutils.holomenu.HoloText;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * QsPets en los menús 3D.
 *   source: qspets                -> un botón por mascota tuya (la activa brilla); clic = invocar / guardar
 *     source-options.show-locked: true  -> también las que no tienes (apagadas)
 *   live: "pet:active"            -> botón con tu mascota activa
 *   [pet-toggle] <id|tipo>        -> invoca o guarda esa mascota
 *   [pet-summon] <tipo>  /  [pet-store]
 */
public final class PetIntegration extends BaseIntegration {

    public PetIntegration(HoloMenuManager manager, ConfigurationSection cfg) {
        super(manager, cfg);
        if (QsPetsAPI.plugin() == null) throw new IllegalStateException("QsPets no está cargado");
    }

    private PetManager pets() {
        return QsPetsAPI.plugin().pets();
    }

    @Override
    public String id() {
        return "qspets";
    }

    @Override
    public String prefix() {
        return "pet";
    }

    private static UUID uuid(String s) {
        try {
            return UUID.fromString(s);
        } catch (Exception e) {
            return null;
        }
    }

    private PetData find(Player p, String key) {
        PlayerProfile prof = QsPetsAPI.getProfile(p);
        if (prof == null || key == null) return null;
        if (key.equalsIgnoreCase("active")) {
            ActivePet ap = QsPetsAPI.getActivePet(p);
            return ap == null ? null : ap.getData();
        }
        UUID id = uuid(key);
        if (id != null) return prof.get(id);
        PetData byType = prof.firstOfType(key);
        if (byType != null) return byType;
        for (PetData d : prof.getPets()) {
            if (d.getNickname() != null && d.getNickname().equalsIgnoreCase(key)) return d;
        }
        return null;
    }

    private boolean isActive(Player p, PetData d) {
        ActivePet ap = QsPetsAPI.getActivePet(p);
        return ap != null && d != null && ap.getData().getId().equals(d.getId());
    }

    private ItemStack icon(PetType t) {
        if (t == null) return new ItemStack(Material.BONE);
        try {
            return Icons.build(t.getIcon(), Material.BONE, Map.of());
        } catch (Throwable e) {
            return new ItemStack(Material.BONE);
        }
    }

    // ------------------------------------------------------------------ source

    @Override
    public List<HoloMenu.Button> source(Player player, ConfigurationSection o) {
        boolean showLocked = o != null && o.getBoolean("show-locked", false);
        List<String> categories = o == null ? List.of() : o.getStringList("categories");
        int span = o == null ? 1 : Math.max(1, o.getInt("span", 1));

        List<HoloMenu.Button> out = new ArrayList<>();
        PlayerProfile prof = QsPetsAPI.getProfile(player);
        Set<String> owned = new HashSet<>();
        if (prof != null) {
            List<PetData> list = new ArrayList<>(prof.getPets());
            list.sort(Comparator.comparingInt(PetData::getLevel).reversed());
            for (PetData d : list) {
                PetType t = pets().getType(d.getType());
                if (!categories.isEmpty() && (t == null || !categories.contains(t.getCategory()))) continue;
                owned.add(d.getType().toLowerCase());
                HoloMenu.Button b = button(d.getId().toString(), "pet:" + d.getId(), "[pet-toggle] " + d.getId());
                b.span = span;
                out.add(b);
            }
        }
        if (showLocked) {
            List<PetType> types = new ArrayList<>(pets().getTypes());
            types.sort(Comparator.comparing(PetType::getId));
            for (PetType t : types) {
                if (owned.contains(t.getId().toLowerCase())) continue;
                if (!categories.isEmpty() && !categories.contains(t.getCategory())) continue;
                HoloMenu.Button b = button("locked_" + t.getId(), "pet:type=" + t.getId());
                b.span = span;
                out.add(b);
            }
        }
        return out;
    }

    // ------------------------------------------------------------------ look

    @Override
    public HoloLook look(Player p, String key) {
        if (key.startsWith("type=")) {
            PetType t = pets().getType(key.substring(5));
            if (t == null) return null;
            Map<String, String> ph = new HashMap<>();
            ph.put("name", t.getDisplayName());
            ph.put("rarity", t.getRarity() == null || t.getRarity().isEmpty() ? "&7-" : t.getRarity());
            return new HoloLook(icon(t), text("locked.label", "&8{name}", ph),
                    text("locked.tooltip", "&cNo tienes esta mascota &8· &7Rareza: &f{rarity}", ph), true, true);
        }

        PetData d = find(p, key);
        if (d == null) {
            if (key.equalsIgnoreCase("active")) {
                return new HoloLook(new ItemStack(Material.BONE), text("none.label", "&7Ninguna", Map.of()),
                        text("none.tooltip", "&7No tienes ninguna mascota invocada", Map.of()), false, true);
            }
            return null;
        }
        PetType t = pets().getType(d.getType());
        boolean active = isActive(p, d);
        Map<String, String> ph = new HashMap<>();
        ph.put("name", pets().displayName(d, t));
        ph.put("level", String.valueOf(d.getLevel()));
        ph.put("max", t == null ? "?" : String.valueOf(t.getMaxLevel()));
        ph.put("rarity", t == null || t.getRarity() == null ? "" : t.getRarity());
        String xp;
        try {
            xp = t == null ? "" : pets().xpBar(d, t);
        } catch (Throwable e) {
            xp = "";
        }
        ph.put("xp", xp);

        ItemStack icon = icon(t);
        if (active) glow(icon);
        String st = active ? "active" : "stored";
        String label = text(st + ".label", active ? "&a● {name}" : "&f{name}", ph);
        String tip = text(st + ".tooltip", active
                ? "&a{name} &7Nv.&e{level} &8· &aInvocada &8· &7Clic para guardar"
                : "&f{name} &7Nv.&e{level} &8· &7Clic para invocar", ph);
        return new HoloLook(icon, label, tip, false, false);
    }

    @Override
    public HoloMenu menu(Player p, String key) {
        return null;
    }

    // ------------------------------------------------------------------ acciones

    @Override
    public boolean action(Player p, String tag, String arg) {
        switch (tag) {
            case "pet-toggle" -> {
                PetData d = find(p, arg);
                if (d == null) {
                    p.sendMessage(HoloText.parse("&cNo tienes esa mascota.", p));
                } else if (isActive(p, d)) {
                    pets().despawn(p, false, false);
                } else {
                    pets().spawn(p, d, false);
                }
                manager.refreshLive(p);
                return true;
            }
            case "pet-summon" -> {
                PetData d = find(p, arg);
                if (d == null) p.sendMessage(HoloText.parse("&cNo tienes esa mascota.", p));
                else if (!isActive(p, d)) pets().spawn(p, d, false);
                manager.refreshLive(p);
                return true;
            }
            case "pet-store" -> {
                if (QsPetsAPI.getActivePet(p) != null) pets().despawn(p, false, false);
                manager.refreshLive(p);
                return true;
            }
            default -> {
                return false;
            }
        }
    }
}
