package org.qs.qsutils.holomenu.integration;

import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.qs.qsClan.QsClan;
import org.qs.qsClan.gremio.Gremio;
import org.qs.qsClan.gremio.GremioRango;
import org.qs.qsClan.gremio.GremioRangoManager;
import org.qs.qsClan.gremio.evento.EventoManager;
import org.qs.qsClan.gremio.mission.gui.MisionEventosMenu;
import org.qs.qsClan.gremio.mission.Mision;
import org.qs.qsClan.gremio.mission.MisionEstado;
import org.qs.qsClan.gremio.mission.MisionIcono;
import org.qs.qsClan.gremio.mission.MisionManager;
import org.qs.qsClan.gremio.mission.MisionProgress;
import org.qs.qsClan.utils.Clan;
import org.qs.qsutils.holomenu.HoloIcon;
import org.qs.qsutils.holomenu.HoloMenu;
import org.qs.qsutils.holomenu.HoloMenuManager;
import org.qs.qsutils.holomenu.HoloText;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * QsClan (clanes + misiones del gremio) en los menús 3D.
 *   source: qsclan   source-options.type: missions (por defecto) | ranks | clans
 *     missions -> una misión por botón con su estado (disponible / activa x/y / cooldown / completada)
 *     ranks    -> un botón por rango del gremio + "Eventos especiales" (cada uno abre sus misiones)
 *     clans    -> ranking de clanes por puntos
 *   live: "clan:info" | "clan:bank" | "clan:gremio" | "clan:mision=<id>" | "clan:clan=<nombre>"
 *         "clan:rango=<id>" | "clan:eventos" | "clan:evento=<id>"
 *   [open] clan:rango=<id> | clan:eventos | clan:evento=<id>   -> paneles generados
 *   [clan-open] members|homes|bank|roles|vault|info|clanes|menu   -> abre los menús de QsClan
 *   [mision-start] <id>     -> acepta la misión (o la reintenta si expiró)
 *   [mision-cancel] <id>
 */
public final class ClanIntegration extends BaseIntegration {

    private static final Pattern NUM = Pattern.compile("(\\d+)$");
    private final QsClan clan;

    public ClanIntegration(HoloMenuManager manager, ConfigurationSection cfg) {
        super(manager, cfg);
        this.clan = (QsClan) Bukkit.getPluginManager().getPlugin("QsClan");
        if (clan == null) throw new IllegalStateException("QsClan no está cargado");
    }

    @Override
    public String id() {
        return "qsclan";
    }

    @Override
    public String prefix() {
        return "clan";
    }

    private MisionManager missions() {
        return clan.getMisionManager();
    }

    // ------------------------------------------------------------------ source

    @Override
    public List<HoloMenu.Button> source(Player p, ConfigurationSection o) {
        String type = o == null ? "missions" : o.getString("type", "missions").toLowerCase(Locale.ROOT);
        int span = o == null ? 1 : Math.max(1, o.getInt("span", 1));
        List<HoloMenu.Button> out = new ArrayList<>();

        if (type.startsWith("clan")) {
            List<Clan> all = new ArrayList<>(clan.getClanManager().getTodos());
            all.sort(Comparator.comparingInt(Clan::getPuntosVictoria).reversed());
            int limit = o == null ? 50 : o.getInt("limit", 50);
            for (Clan c : all) {
                if (out.size() >= limit) break;
                HoloMenu.Button b = button("clan_" + c.getNombre(), "clan:clan=" + c.getNombre(),
                        "[close]", "[command] clan info " + c.getNombre());
                b.span = span;
                out.add(b);
            }
            return out;
        }

        if (type.startsWith("rank") || type.startsWith("rango")) return rankButtons(span);

        // misiones del gremio
        MisionManager mm = missions();
        if (mm == null) return out;
        String rango = o == null ? "actual" : o.getString("rango", "actual");
        boolean hideCompleted = o != null && o.getBoolean("hide-completed", false);
        List<Mision> list = new ArrayList<>();
        if (rango.equalsIgnoreCase("todos") || rango.equalsIgnoreCase("all")) {
            list.addAll(mm.getMisiones());
        } else {
            String id = rango;
            if (rango.equalsIgnoreCase("actual")) {
                GremioRango r = mm.getRangoJugador(p.getName());
                id = r == null ? null : r.getId();
            }
            if (id != null) list.addAll(mm.getMisionesDelRango(id));
        }
        return missionButtons(p, list, span, hideCompleted);
    }

    private List<HoloMenu.Button> missionButtons(Player p, List<Mision> list, int span, boolean hideCompleted) {
        MisionManager mm = missions();
        List<HoloMenu.Button> out = new ArrayList<>();
        if (mm == null) return out;
        list.sort(Comparator.comparingInt(ClanIntegration::order).thenComparing(Mision::getId));
        for (Mision m : list) {
            if (hideCompleted) {
                MisionProgress pr = mm.getProgress(p, m.getId());
                if (pr != null && pr.estaCompletada()) continue;
            }
            HoloMenu.Button b = button("m_" + m.getId(), "clan:mision=" + m.getId(), "[mision-start] " + m.getId());
            b.span = span;
            out.add(b);
        }
        return out;
    }

    /** Un botón por rango del gremio (en orden) y al final "Eventos especiales". */
    private List<HoloMenu.Button> rankButtons(int span) {
        List<HoloMenu.Button> out = new ArrayList<>();
        GremioRangoManager rm = clan.getGremioRangoManager();
        if (rm != null) {
            for (GremioRango r : rm.getRangosOrdenados()) {
                HoloMenu.Button b = button("r_" + r.getId(), "clan:rango=" + r.getId(), "[open] clan:rango=" + r.getId());
                b.span = span;
                out.add(b);
            }
        }
        EventoManager ev = clan.getEventoManager();
        boolean hide = clan.getConfig().getBoolean("misiones-menu.eventos-menu.boton.ocultar-sin-eventos", false);
        if (ev != null && !(hide && ev.getIds().isEmpty())) {
            HoloMenu.Button b = button("eventos", "clan:eventos", "[open] clan:eventos");
            b.span = span;
            out.add(b);
        }
        return out;
    }

    private static int order(Mision m) {
        Matcher mt = NUM.matcher(m.getId());
        return mt.find() ? Integer.parseInt(mt.group(1)) : 0;
    }

    // ------------------------------------------------------------------ look

    @Override
    public HoloLook look(Player p, String key) {
        String k = key.toLowerCase(Locale.ROOT);
        if (k.startsWith("mision=")) return mission(p, key.substring(7));
        if (k.startsWith("clan=")) return otherClan(key.substring(5));
        if (k.equals("gremio")) return gremio(p);
        if (k.startsWith("rango=")) return rank(p, key.substring(6));
        if (k.equals("eventos")) return events();
        if (k.startsWith("evento=")) return event(p, key.substring(7));

        Clan c = clan.getClanManager().getClanJugador(p.getName());
        if (c == null) {
            return new HoloLook(new ItemStack(Material.WHITE_BANNER), text("no-clan.label", "&7Sin clan", Map.of()),
                    text("no-clan.tooltip", "&7No estás en un clan &8· &f/clan crear <nombre>", Map.of()), false, true);
        }
        Map<String, String> ph = clanPh(c);
        ph.put("role", safe(c.getRol(p.getName())));
        return switch (k) {
            case "bank" -> new HoloLook(new ItemStack(Material.GOLD_INGOT), text("bank.label", "&e${balance}", ph),
                    text("bank.tooltip", "&7Banco del clan &f{name}&7: &e${balance}", ph), false, false);
            case "points" -> new HoloLook(new ItemStack(Material.NETHER_STAR), text("points.label", "&b{points} pts", ph),
                    text("points.tooltip", "&7Puntos: &b{points} &8· &7Kills &a{kills} &8· &7Muertes &c{deaths}", ph), false, false);
            default -> new HoloLook(glow(new ItemStack(Material.RED_BANNER)), text("info.label", "&6{name}", ph),
                    text("info.tooltip", "&7Miembros &f{members}/{max} &8· &7Puntos &b{points} &8· &7Banco &e${balance}", ph),
                    false, false);
        };
    }

    private Map<String, String> clanPh(Clan c) {
        Map<String, String> ph = new HashMap<>();
        ph.put("name", c.getNombre());
        ph.put("owner", safe(c.getPropietario()));
        ph.put("members", String.valueOf(c.getTodosLosJugadores().size()));
        ph.put("max", String.valueOf(c.getLimiteMiembros()));
        ph.put("points", String.valueOf(c.getPuntosVictoria()));
        ph.put("kills", String.valueOf(c.getKills()));
        ph.put("deaths", String.valueOf(c.getDefeats()));
        double bal;
        try {
            bal = clan.getClanManager().getClanBalance(c.getNombre());
        } catch (Throwable e) {
            bal = 0;
        }
        ph.put("balance", money(bal));
        return ph;
    }

    private HoloLook otherClan(String name) {
        Clan c = clan.getClanManager().getClan(name);
        if (c == null) return null;
        Map<String, String> ph = clanPh(c);
        return new HoloLook(new ItemStack(c.isAbierto() ? Material.LIME_BANNER : Material.GRAY_BANNER),
                text("clan-list.label", "&6{name} &7{points}", ph),
                text("clan-list.tooltip", "&6{name} &8· &7Líder &f{owner} &8· &7Miembros &f{members}/{max} &8· &b{points} pts", ph),
                false, false);
    }

    private HoloLook gremio(Player p) {
        MisionManager mm = missions();
        Gremio g = clan.getGremioManager() == null ? null : clan.getGremioManager().getGremio(p.getName());
        GremioRango r = mm == null ? null : mm.getRangoJugador(p.getName());
        Map<String, String> ph = new HashMap<>();
        ph.put("rank", r == null ? "-" : r.getDisplayName());
        ph.put("level", g == null ? "0" : String.valueOf(g.getNivel()));
        ph.put("xp", g == null ? "0" : String.valueOf(g.getExperiencia()));
        ph.put("reputation", g == null ? "0" : String.valueOf(g.getReputacion()));
        ph.put("done", g == null ? "0" : String.valueOf(g.getMisionesCompletadas()));
        return new HoloLook(glow(new ItemStack(Material.WRITABLE_BOOK)), text("gremio.label", "{rank}", ph),
                text("gremio.tooltip", "&7Rango {rank} &8· &7Reputación &d{reputation} &8· &7Misiones &a{done}", ph),
                false, false);
    }

    // ------------------------------------------------------------------ misiones

    private static MisionEstado estado(MisionProgress pr) {
        if (pr == null) return MisionEstado.DISPONIBLE;
        if (pr.estaCompletada()) return MisionEstado.COMPLETADA;
        if (pr.estaEnCooldown()) return MisionEstado.COOLDOWN;
        if (pr.estaExpirada()) return MisionEstado.EXPIRADA;
        if (pr.estaActiva()) return MisionEstado.ACTIVA;
        if (pr.isPausada()) return MisionEstado.PAUSADA;
        return MisionEstado.DISPONIBLE;
    }

    private HoloLook mission(Player p, String id) {
        MisionManager mm = missions();
        if (mm == null) return null;
        Mision m = mm.getMision(id);
        if (m == null) return null;
        MisionProgress pr = mm.getProgress(p, m.getId());
        MisionEstado st = estado(pr);
        String block = st == MisionEstado.DISPONIBLE ? mm.motivoBloqueo(p, m) : null;

        Map<String, String> ph = new HashMap<>();
        ph.put("name", m.getDisplayName());
        ph.put("progress", String.valueOf(pr == null ? 0 : pr.getProgreso()));
        ph.put("total", String.valueOf(m.getCantidad()));
        ph.put("time", time(pr == null ? 0 : pr.getTiempoCooldownRestante()));
        ph.put("reward", reward(m));
        ph.put("reason", block == null ? "" : block);

        MisionIcono ic = m.getIcono(st);
        if (ic == null) ic = m.getIcono(MisionEstado.DISPONIBLE);
        Material def = switch (st) {
            case ACTIVA -> Material.WRITABLE_BOOK;
            case COMPLETADA -> Material.LIME_DYE;
            case COOLDOWN -> Material.CLOCK;
            case EXPIRADA -> Material.RED_DYE;
            default -> Material.PAPER;
        };
        ItemStack icon = nexoMissionIcon(m, block != null ? "BLOQUEADA" : st.name());
        if (icon == null) {
            icon = ic == null || ic.getMaterial() == null ? new ItemStack(def)
                    : withModel(ic.getMaterial(), ic.tieneCustomModelData() ? ic.getCustomModelData() : 0);
        }

        String state;
        boolean disabled = false, dim = false;
        if (block != null) {
            state = "locked";
            disabled = true;
            dim = true;
        } else {
            switch (st) {
                case ACTIVA -> {
                    state = "active";
                    glow(icon);
                }
                case COMPLETADA -> {
                    state = "completed";
                    disabled = true;
                    dim = true;
                }
                case COOLDOWN -> {
                    state = "cooldown";
                    disabled = true;
                    dim = true;
                }
                case EXPIRADA -> state = "expired";
                default -> state = "available";
            }
        }
        String label = text("missions." + state + ".label", switch (state) {
            case "active" -> "&e▶ {progress}/{total}";
            case "completed" -> "&a✔ {name}";
            case "cooldown" -> "&7⌚ {time}";
            case "expired" -> "&c✖ {name}";
            case "locked" -> "&8✖ {name}";
            default -> "&f{name}";
        }, ph);
        String tip = text("missions." + state + ".tooltip", switch (state) {
            case "active" -> "&f{name} &8· &eEn curso {progress}/{total} &8· &7{reward}";
            case "completed" -> "&f{name} &8· &aCompletada";
            case "cooldown" -> "&f{name} &8· &7Disponible en &e{time}";
            case "expired" -> "&f{name} &8· &cExpiró &8· &7Clic para reintentar";
            case "locked" -> "&f{name} &8· &c{reason}";
            default -> "&f{name} &8· &7{reward} &8· &aClic para aceptar";
        }, ph);
        return new HoloLook(icon, label, tip, disabled, dim);
    }

    private String reward(Mision m) {
        List<String> parts = new ArrayList<>();
        if (m.getDinero() > 0) parts.add("&a$" + money(m.getDinero()));
        if (m.getReputacion() > 0) parts.add("&d+" + m.getReputacion() + " rep");
        if (m.getExperiencia() > 0) parts.add("&b+" + m.getExperiencia() + " xp");
        if (parts.isEmpty()) return cfg.getString("missions.no-reward", "&7Sin recompensa");
        return cfg.getString("missions.reward-prefix", "&7Premio: ") + String.join(" ", parts);
    }

    /** Icono de Nexo de QsClan (misiones-menu.misiones.iconos-nexo) para una misión en ese estado. */
    private ItemStack nexoMissionIcon(Mision m, String estado) {
        String base = "misiones-menu.misiones.iconos-nexo";
        if (!clan.getConfig().getBoolean(base + ".enabled", false)) return null;
        String id = null;
        if (estado.equals("DISPONIBLE") && m.getTipo() != null) {
            id = clan.getConfig().getString(base + ".tipos." + m.getTipo().name());
        }
        if (id == null || id.isBlank()) id = clan.getConfig().getString(base + "." + estado);
        return HoloIcon.nexoItem(id);
    }

    // ------------------------------------------------------------------ rangos y eventos

    /** Sección de misiones-menu.rangos que corresponde a ese rango (clave o "rango:"). */
    private ConfigurationSection rankSection(String id) {
        ConfigurationSection all = clan.getConfig().getConfigurationSection("misiones-menu.rangos");
        if (all == null) return null;
        for (String k : all.getKeys(false)) {
            ConfigurationSection s = all.getConfigurationSection(k);
            if (s != null && s.getString("rango", k).equalsIgnoreCase(id)) return s;
        }
        return null;
    }

    /** actual / completado / bloqueado, igual que el menú de rangos de QsClan. */
    private String rankState(Player p, GremioRango r) {
        MisionManager mm = missions();
        GremioRango mine = mm == null ? null : mm.getRangoJugador(p.getName());
        if (mine == null) return "bloqueado";
        if (mine.getNivel() == r.getNivel()) return "actual";
        return mine.getNivel() > r.getNivel() ? "completado" : "bloqueado";
    }

    private HoloLook rank(Player p, String id) {
        GremioRangoManager rm = clan.getGremioRangoManager();
        GremioRango r = rm == null ? null : rm.getRango(id);
        if (r == null) return null;
        MisionManager mm = missions();
        String st = rankState(p, r);
        ConfigurationSection sec = rankSection(r.getId());

        ItemStack icon = sec == null ? null
                : HoloIcon.nexoItem(sec.getString("estado." + st + ".nexo", sec.getString("nexo")));
        if (icon == null) icon = new ItemStack(material(sec == null ? null : sec.getString("material"), Material.BOOK));
        if (st.equals("actual")) glow(icon);

        Map<String, String> ph = new HashMap<>();
        ph.put("name", r.getDisplayName());
        ph.put("level", String.valueOf(r.getNivel()));
        ph.put("total", String.valueOf(mm == null ? 0 : mm.getMisionesDelRango(r.getId()).size()));
        ph.put("done", String.valueOf(mm == null ? 0 : mm.contarMisionesCompletadas(p, r.getId())));

        String label = text("ranks." + st + ".label", switch (st) {
            case "actual" -> "&e★ {name}";
            case "completado" -> "&a✔ {name}";
            default -> "&8✖ {name}";
        }, ph);
        String tip = text("ranks." + st + ".tooltip", switch (st) {
            case "actual" -> "&eTu rango actual &8· &7Misiones &a{done}&7/&f{total} &8· &aClic para ver las misiones";
            case "completado" -> "&aRango completado &8· &7Misiones &a{done}&7/&f{total} &8· &7Clic para verlas";
            default -> "&cBloqueado &8· &7Necesitas nivel &e{level}";
        }, ph);
        boolean locked = st.equals("bloqueado");
        return new HoloLook(icon, label, tip, locked, locked);
    }

    private HoloLook events() {
        EventoManager ev = clan.getEventoManager();
        ConfigurationSection b = clan.getConfig().getConfigurationSection("misiones-menu.eventos-menu.boton");
        int active = 0;
        if (ev != null) for (String id : ev.getIds()) if (ev.estaActivo(id)) active++;
        ItemStack icon = b == null ? null : HoloIcon.nexoItem(b.getString("nexo"));
        if (icon == null) icon = new ItemStack(material(b == null ? null : b.getString("material"), Material.CHEST));
        if (active > 0) glow(icon);
        Map<String, String> ph = Map.of("active", String.valueOf(active));
        return new HoloLook(icon, text("events.label", "&d✦ Eventos especiales", ph),
                text("events.tooltip", "&dMisiones de temporada &8· &7Activos ahora: &a{active} &8· &dClic para ver los eventos", ph),
                false, false);
    }

    private HoloLook event(Player p, String id) {
        EventoManager ev = clan.getEventoManager();
        MisionManager mm = missions();
        if (ev == null || mm == null || !ev.esEvento(id)) return null;
        ConfigurationSection s = ev.getSeccion(id);
        boolean active = ev.estaActivo(id);
        String reason = active ? ev.motivoSinAcceso(p, id) : null;
        int total = mm.getMisionesDelRango(id).size();
        int done = mm.contarMisionesCompletadas(p, id);
        MisionEventosMenu.EstadoEvento st = MisionEventosMenu.estadoDe(ev, id, reason, done, total);

        ItemStack icon = HoloIcon.nexoItem(s.getString("iconos-nexo." + st.name()));
        if (icon == null) icon = HoloIcon.nexoItem(s.getString(active ? "nexo" : "nexo-inactivo"));
        if (icon == null) icon = HoloIcon.nexoItem(clan.getConfig().getString("misiones-menu.eventos-menu.iconos-nexo." + st.name()));
        if (icon == null) icon = new ItemStack(material(active ? s.getString("material") : s.getString("material-inactivo"),
                active ? Material.NETHER_STAR : Material.GRAY_DYE));
        if (st == MisionEventosMenu.EstadoEvento.ACTIVO) glow(icon);

        Map<String, String> ph = new HashMap<>();
        ph.put("name", s.getString("nombre", id));
        ph.put("state", clan.getConfig().getString("misiones-menu.eventos-menu.textos-estado." + st.name(), st.name()));
        ph.put("done", String.valueOf(done));
        ph.put("total", String.valueOf(total));
        ph.put("reason", reason == null ? "" : reason);
        boolean open = active && reason == null;
        String label = text("events.event.label", "{name}", ph);
        String tip = open
                ? text("events.event.tooltip", "{state} &8· &7Misiones &a{done}&7/&f{total} &8· &dClic para ver las misiones", ph)
                : text("events.event.closed-tooltip", "{state} &8· {reason}", ph);
        return new HoloLook(icon, label, tip, !open, !open);
    }

    @Override
    public HoloMenu menu(Player p, String key) {
        String k = key.toLowerCase(Locale.ROOT);
        MisionManager mm = missions();
        if (mm == null) return null;

        if (k.startsWith("rango=")) {
            GremioRangoManager rm = clan.getGremioRangoManager();
            GremioRango r = rm == null ? null : rm.getRango(key.substring(6));
            if (r == null) return null;
            HoloMenu m = template("rank-menu", "clan:rango=" + r.getId(), Map.of("name", r.getDisplayName()),
                    panelDefaults("<#9BE8FF><b>{name}"));
            return withButtons(m, missionButtons(p, new ArrayList<>(mm.getMisionesDelRango(r.getId())), 1, false));
        }

        EventoManager ev = clan.getEventoManager();
        if (k.equals("eventos")) {
            HoloMenu m = template("events-menu", "clan:eventos", Map.of(), panelDefaults("<#F0A8FF><b>Eventos especiales"));
            List<HoloMenu.Button> list = new ArrayList<>();
            if (ev != null) {
                List<String> ids = new ArrayList<>(ev.getIds());
                ids.sort(Comparator.comparing((String id) -> !ev.estaActivo(id)).thenComparing(id -> id));
                for (String id : ids) {
                    ConfigurationSection s = ev.getSeccion(id);
                    if (!ev.estaActivo(id) && s != null && !s.getBoolean("mostrar-inactivo", true)) continue;
                    list.add(button("e_" + id, "clan:evento=" + id, "[open] clan:evento=" + id));
                }
            }
            if (list.isEmpty()) {
                HoloMenu.Button none = button("none", null);
                none.stack = new ItemStack(Material.BARRIER);
                none.name = clan.getConfig().getString("misiones-menu.eventos-menu.sin-eventos", "&7No hay eventos por ahora.");
                none.tooltip = none.name;
                list.add(none);
            }
            return withButtons(m, list);
        }

        if (k.startsWith("evento=") && ev != null) {
            String id = key.substring(7);
            if (!ev.esEvento(id)) return null;
            ev.comprobarEdicion(id);
            String reason = ev.estaActivo(id) ? ev.motivoSinAcceso(p, id) : clan.getConfig()
                    .getString("misiones-menu.mensajes-eventos.inactivo", "&cEste evento no está activo ahora.");
            if (reason != null) {
                p.sendMessage(HoloText.parse(reason, p));
                return null;
            }
            String name = ev.getSeccion(id).getString("nombre", id);
            HoloMenu m = template("event-menu", "clan:evento=" + id, Map.of("name", name), panelDefaults("{name}"));
            return withButtons(m, missionButtons(p, new ArrayList<>(mm.getMisionesDelRango(id)), 1, false));
        }
        return null;
    }

    private static Map<String, Object> panelDefaults(String subtitle) {
        Map<String, Object> def = new java.util.LinkedHashMap<>();
        def.put("theme", "hielo");
        def.put("title", "<gradient:#E0FAFF:#4FD8FF><b>GREMIO</b></gradient>");
        def.put("title-icon", "WRITABLE_BOOK");
        def.put("subtitle", subtitle);
        def.put("columns", 5);
        def.put("rows", 2);
        return def;
    }

    /** Pone primero los botones generados y luego los que haya en la config del panel. */
    private static HoloMenu withButtons(HoloMenu m, List<HoloMenu.Button> generated) {
        List<HoloMenu.Button> list = new ArrayList<>(generated);
        list.addAll(m.buttons);
        m.buttons.clear();
        m.buttons.addAll(list);
        return m;
    }
    // ------------------------------------------------------------------ acciones

    @Override
    public boolean action(Player p, String tag, String arg) {
        switch (tag) {
            case "clan-open" -> {
                openClan(p, arg == null ? "menu" : arg.trim());
                return true;
            }
            case "mision-start" -> {
                startMission(p, arg);
                manager.refreshLive(p);
                return true;
            }
            case "mision-cancel" -> {
                MisionManager mm = missions();
                if (mm != null && arg != null) mm.cancelarMision(p, arg.trim());
                manager.refreshLive(p);
                return true;
            }
            default -> {
                return false;
            }
        }
    }

    private void openClan(Player p, String what) {
        String[] a = what.split("\\s+", 2);
        Clan c = clan.getClanManager().getClanJugador(p.getName());
        boolean needsClan = switch (a[0].toLowerCase(Locale.ROOT)) {
            case "members", "miembros", "homes", "casas", "bank", "banco", "roles", "vault", "baul" -> true;
            default -> false;
        };
        if (needsClan && c == null) {
            p.sendMessage(HoloText.parse(cfg.getString("no-clan.message", "&cNo estás en un clan."), p));
            return;
        }
        manager.close(p, false);
        switch (a[0].toLowerCase(Locale.ROOT)) {
            case "members", "miembros" -> clan.getClanMembersMenu().open(p);
            case "homes", "casas" -> clan.getClanHomesMenu().open(p);
            case "bank", "banco" -> clan.getClanBankMenu().open(p);
            case "roles" -> clan.getClanRolesMenu().open(p);
            case "vault", "baul" -> p.performCommand("clan vault");
            case "info" -> p.performCommand("clan info " + (a.length > 1 ? a[1] : c == null ? "" : c.getNombre()));
            case "clanes", "list" -> clan.getClanesMenu().open(p);
            default -> {
                if (c == null) clan.getClanesMenu().abrirSinClan(p);
                else clan.getClanMenu().open(p);
            }
        }
    }

    private void startMission(Player p, String id) {
        MisionManager mm = missions();
        if (mm == null || id == null) return;
        Mision m = mm.getMision(id.trim());
        if (m == null) {
            p.sendMessage(HoloText.parse("&cEsa misión no existe.", p));
            return;
        }
        mm.comprobarExpiraciones(p);
        MisionProgress pr = mm.getProgress(p, m.getId());
        MisionEstado st = estado(pr);
        switch (st) {
            case COMPLETADA -> p.sendMessage(HoloText.parse(text("missions.completed.message", "&aYa completaste &f{name}&a.",
                    Map.of("name", m.getDisplayName())), p));
            case COOLDOWN -> p.sendMessage(HoloText.parse(text("missions.cooldown.message", "&7Podrás repetirla en &e{time}&7.",
                    Map.of("time", time(pr.getTiempoCooldownRestante()))), p));
            case ACTIVA -> {
                p.sendMessage(HoloText.parse("&f" + m.getDisplayName() + " &8· &eProgreso " + pr.getProgreso() + "/" + m.getCantidad(), p));
                for (String line : m.getLineasObjetivos(pr)) p.sendMessage(HoloText.parse("  " + line, p));
            }
            case EXPIRADA -> {
                if (clan.getConfig().getBoolean("misiones-menu.cooldown-continuar", true)) pr.continuar();
                else pr.iniciarNuevoIntento();
                mm.guardarProgress(p, pr);
            }
            default -> {
                String block = mm.motivoBloqueo(p, m);
                if (block != null) {
                    p.sendMessage(HoloText.parse("&c" + block, p));
                    return;
                }
                mm.iniciarMision(p, m.getId());
            }
        }
    }

    private static String safe(String s) {
        return s == null ? "" : s;
    }
}
