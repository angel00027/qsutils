package org.qs.qsutils.holomenu.integration;

import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.qs.qsrecompensas.Logica;
import org.qs.qsrecompensas.QsRecompensas;
import org.qs.qsrecompensas.Recompensa;
import org.qs.qsrecompensas.Txt;
import org.qs.qsutils.holomenu.HoloMenu;
import org.qs.qsutils.holomenu.HoloMenuManager;
import org.qs.qsutils.holomenu.HoloText;

import java.util.*;

/**
 * QsRecompensas en los menús 3D.
 *   source: qsrecompensas        -> un botón por recompensa (diarias, semanales, tiempo jugado, AFK...)
 *   live: "rec:diaria"           -> botón que cambia solo (disponible, cuenta atrás, progreso)
 *   [open] rec:diaria            -> panel con lo que trae + botón Reclamar
 *   [rec-claim] diaria           -> reclama la recompensa
 *   [rec-menu]                   -> abre el menú de cofre de /recompensas
 */
public final class RewardIntegration extends BaseIntegration {

    private final QsRecompensas qr;

    public RewardIntegration(HoloMenuManager manager, ConfigurationSection cfg) {
        super(manager, cfg);
        this.qr = (QsRecompensas) Bukkit.getPluginManager().getPlugin("QsRecompensas");
        if (qr == null) throw new IllegalStateException("QsRecompensas no está cargado");
    }

    @Override
    public String id() {
        return "qsrecompensas";
    }

    @Override
    public String prefix() {
        return "rec";
    }

    private Logica lg() {
        return qr.logica();
    }

    private Recompensa rec(String id) {
        return qr.recompensas().get(id);
    }

    private static String stateKey(Logica.Estado e) {
        return switch (e) {
            case DISPONIBLE -> "available";
            case RECLAMADA -> "claimed";
            case SIN_PERMISO -> "no-permission";
            case AUTOMATICA -> "automatic";
            case COMPLETADA -> "completed";
            case INACTIVA -> "disabled";
        };
    }

    private Map<String, String> ph(Player p, Recompensa r) {
        Map<String, String> ph = new HashMap<>();
        ph.put("id", r.id);
        ph.put("name", Txt.plano(r.nombre));
        ph.put("type", r.tipo.nombre);
        ph.put("time", time(lg().restante(p, r)));
        ph.put("progress", String.valueOf((int) Math.floor(lg().progreso(p, r) * 100)));
        ph.put("money", r.dinero > 0 ? Txt.dinero(r.dinero) : "");
        ph.put("items", String.valueOf(r.items.size()));
        ph.put("how", Txt.plano(lg().como(r)));
        return ph;
    }

    // ------------------------------------------------------------------ source

    @Override
    public List<HoloMenu.Button> source(Player player, ConfigurationSection o) {
        List<String> only = o == null ? List.of() : o.getStringList("rewards");
        List<String> types = o == null ? List.of() : o.getStringList("types");
        String click = o == null ? "auto" : o.getString("click", "auto");
        int span = o == null ? 1 : Math.max(1, o.getInt("span", 1));

        List<Recompensa> list = new ArrayList<>();
        if (!only.isEmpty()) {
            for (String n : only) {
                Recompensa r = rec(n);
                if (r != null && r.activa) list.add(r);
            }
        } else {
            list.addAll(lg().visibles(player));
        }
        List<HoloMenu.Button> out = new ArrayList<>();
        for (Recompensa r : list) {
            if (!types.isEmpty() && types.stream().noneMatch(t -> t.equalsIgnoreCase(r.tipo.name()))) continue;
            boolean claim = click.equalsIgnoreCase("claim") || (click.equalsIgnoreCase("auto") && r.tipo.manual);
            HoloMenu.Button b = claim
                    ? button(r.id, "rec:" + r.id, "[rec-claim] " + r.id)
                    : button(r.id, "rec:" + r.id, "[open] rec:" + r.id);
            b.span = span;
            out.add(b);
        }
        return out;
    }

    // ------------------------------------------------------------------ look

    @Override
    public HoloLook look(Player p, String key) {
        boolean claimBtn = key.endsWith("#claim");
        Recompensa r = rec(claimBtn ? key.substring(0, key.length() - 6) : key);
        if (r == null) return null;
        Logica.Estado st = lg().estado(p, r);
        String sk = stateKey(st);
        Map<String, String> ph = ph(p, r);
        if (r.tipo == org.qs.qsrecompensas.Tipo.AFK && st == Logica.Estado.AUTOMATICA && !lg().enZona(p, r)) sk = "afk-outside";

        if (claimBtn) {
            Map<String, String> defLabel = Map.of(
                    "available", "&a&l✔ RECLAMAR",
                    "claimed", "&e⌚ {time}",
                    "no-permission", "&c✖ Sin permiso",
                    "automatic", "&b⌚ {time}",
                    "afk-outside", "&d✦ Ve a la zona AFK",
                    "completed", "&7✔ Conseguida",
                    "disabled", "&8Desactivada");
            Map<String, String> defIcon = Map.of(
                    "available", "LIME_DYE", "claimed", "CLOCK", "no-permission", "BARRIER",
                    "automatic", "CLOCK", "afk-outside", "AMETHYST_SHARD", "completed", "GRAY_DYE", "disabled", "GRAY_DYE");
            String label = text("claim-button." + sk + ".label", defLabel.get(sk), ph);
            String tip = text("claim-button." + sk + ".tooltip", tooltipDefault(sk), ph);
            ItemStack icon = new ItemStack(material(cfg.getString("claim-button." + sk + ".icon"),
                    material(defIcon.get(sk), Material.LIME_DYE)));
            if (st == Logica.Estado.DISPONIBLE) glow(icon);
            return new HoloLook(icon, label, tip, st != Logica.Estado.DISPONIBLE, false);
        }

        Map<String, String> defLabel = Map.of(
                "available", "&a{name}",
                "claimed", "&e⌚ {time}",
                "no-permission", "&7{name}",
                "automatic", "&b{progress}% &7· &f{time}",
                "afk-outside", "&d{name}",
                "completed", "&7✔ {name}",
                "disabled", "&8{name}");
        ItemStack icon = new ItemStack(r.icono == null || !r.icono.isItem() ? Material.CHEST : r.icono);
        if (st == Logica.Estado.DISPONIBLE) glow(icon);
        String label = text("states." + sk + ".label", defLabel.get(sk), ph);
        String tip = text("states." + sk + ".tooltip", tooltipDefault(sk), ph);
        return new HoloLook(icon, label, tip, false, st != Logica.Estado.DISPONIBLE && st != Logica.Estado.AUTOMATICA);
    }

    private static String tooltipDefault(String sk) {
        return switch (sk) {
            case "available" -> "&a¡{name} disponible! &8· &7Clic para reclamar";
            case "claimed" -> "&7Ya reclamaste &f{name}&7. Vuelve en &f{time}";
            case "no-permission" -> "&cNo tienes acceso a &f{name}";
            case "automatic" -> "&f{name} &8· &7{how} &8· &7siguiente en &f{time}";
            case "afk-outside" -> "&f{name} &8· &7Entra en la zona AFK para empezar";
            case "completed" -> "&7Ya conseguiste &f{name}";
            default -> "&8{name} está desactivada";
        };
    }

    // ------------------------------------------------------------------ panel con el contenido

    @Override
    public HoloMenu menu(Player p, String key) {
        Recompensa r = rec(key);
        if (r == null) return null;
        Map<String, String> ph = ph(p, r);

        Map<String, Object> def = new LinkedHashMap<>();
        def.put("theme", "naranja");
        def.put("title", "<gradient:#FFE29A:#FF8A1F><b>RECOMPENSAS</b></gradient>");
        def.put("title-icon", "NETHER_STAR");
        def.put("subtitle", "<#FFC266><b>{name}</b> <gray>· {type}");
        def.put("columns", 5);
        def.put("rows", 2);
        HoloMenu m = template("preview-menu", "rec:" + r.id, ph, def);

        HoloMenu.Button claim = button("claim", "rec:" + r.id + "#claim", "[rec-claim] " + r.id);
        claim.pinned = true;
        claim.span = Math.max(1, Math.min(m.columns, cfg.getInt("claim-button.span", 2)));
        List<HoloMenu.Button> list = new ArrayList<>();
        list.add(claim);

        if (r.dinero > 0) {
            HoloMenu.Button b = new HoloMenu.Button();
            b.id = "money";
            b.stack = new ItemStack(Material.GOLD_INGOT);
            b.name = "&e$" + Txt.dinero(r.dinero);
            b.tooltipC = HoloText.parse("&e$" + Txt.dinero(r.dinero) + " &7de dinero", p);
            list.add(b);
        }
        int i = 0;
        for (ItemStack it : r.items) {
            if (it == null || it.getType().isAir()) continue;
            HoloMenu.Button b = new HoloMenu.Button();
            b.id = "item" + (i++);
            b.stack = it.clone();
            b.name = it.getAmount() > 1 ? "&fx" + it.getAmount() : "";
            Component name = itemName(it);
            b.tooltipC = it.getAmount() > 1 ? name.append(HoloText.parse(" &7x" + it.getAmount(), p)) : name;
            list.add(b);
        }
        if (!r.comandos.isEmpty()) {
            HoloMenu.Button b = new HoloMenu.Button();
            b.id = "surprise";
            b.stack = new ItemStack(Material.FIREWORK_STAR);
            b.name = "&d¡Sorpresa!";
            b.tooltipC = HoloText.parse("&d¡Y una sorpresa extra!", p);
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
            case "rec-claim" -> {
                Recompensa r = rec(arg);
                if (r == null || !r.activa) {
                    p.sendMessage(HoloText.parse("&cLa recompensa &f" + arg + " &cno existe.", p));
                } else {
                    lg().reclamar(p, r);
                    manager.refreshLive(p);
                }
                return true;
            }
            case "rec-menu" -> {
                p.performCommand("recompensas");
                return true;
            }
            default -> {
                return false;
            }
        }
    }
}
