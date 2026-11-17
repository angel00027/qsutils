package org.qs.qsutils.holomenu.integration;

import org.bukkit.Material;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.qs.qsjobs.Qsjobs;
import org.qs.qsjobs.jobs.Job;
import org.qs.qsjobs.jobs.JobActionType;
import org.qs.qsjobs.jobs.JobManager;
import org.qs.qsjobs.jobs.JobProgress;
import org.qs.qsjobs.jobs.JobRegistry;
import org.qs.qsjobs.jobs.Reward;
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
 * qsjobs en los menús 3D.
 *   source: qsjobs                -> un botón por trabajo (el tuyo brilla, con nivel y XP)
 *     source-options.click: preview (ver lo que paga + Unirse) | toggle | detail (menú de qsjobs)
 *   live: "job:minero"            -> estado del trabajo
 *   [open] job:<id>               -> panel con todo lo que paga (bloques, mobs...) + botón Unirse/Salir
 *   [job-join] / [job-leave] / [job-toggle] <id>   [job-detail] <id>   [job-menu]
 */
public final class JobIntegration extends BaseIntegration {

    private final Qsjobs jobs;

    public JobIntegration(HoloMenuManager manager, ConfigurationSection cfg) {
        super(manager, cfg);
        this.jobs = Qsjobs.getInstance();
        if (jobs == null) throw new IllegalStateException("qsjobs no está cargado");
    }

    @Override
    public String id() {
        return "qsjobs";
    }

    @Override
    public String prefix() {
        return "job";
    }

    private JobManager jm() {
        return jobs.getJobManager();
    }

    private static Job job(String id) {
        if (id == null) return null;
        Job j = JobRegistry.get(id.trim());
        if (j == null) j = JobRegistry.get(id.trim().toLowerCase(Locale.ROOT));
        return j;
    }

    private ItemStack icon(String jobId) {
        try {
            ItemStack it = jobs.getGuiManager().getGuiConfig().createJobItem(jobId);
            if (it != null && !it.getType().isAir()) return it;
        } catch (Throwable ignored) {
        }
        return new ItemStack(Material.IRON_PICKAXE);
    }

    private boolean canJoin(Player p, Job j) {
        return j.getPermission() == null || j.getPermission().isEmpty() || p.hasPermission(j.getPermission());
    }

    private static int required(int level) {
        return Math.max(100, level * 100);
    }

    private static String bar(int xp, int req) {
        int filled = (int) Math.round(Math.min(1.0, xp / (double) Math.max(1, req)) * 10);
        return "&a" + "■".repeat(filled) + "&8" + "■".repeat(10 - filled);
    }

    // ------------------------------------------------------------------ source

    @Override
    public List<HoloMenu.Button> source(Player p, ConfigurationSection o) {
        String click = o == null ? "preview" : o.getString("click", "preview").toLowerCase(Locale.ROOT);
        boolean hideNoPerm = o != null && o.getBoolean("hide-no-permission", false);
        List<String> only = o == null ? List.of() : o.getStringList("jobs");
        int span = o == null ? 1 : Math.max(1, o.getInt("span", 1));

        List<String> ids = new ArrayList<>(only.isEmpty() ? JobRegistry.JOBS.keySet() : only);
        if (only.isEmpty()) ids.sort(String::compareTo);
        List<HoloMenu.Button> out = new ArrayList<>();
        for (String id : ids) {
            Job j = job(id);
            if (j == null) continue;
            if (hideNoPerm && !canJoin(p, j)) continue;
            String[] actions = switch (click) {
                case "toggle" -> new String[]{"[job-toggle] " + j.getId()};
                case "detail" -> new String[]{"[job-detail] " + j.getId()};
                default -> new String[]{"[open] job:" + j.getId()};
            };
            HoloMenu.Button b = button("job_" + j.getId(), "job:" + j.getId(), actions);
            b.span = span;
            out.add(b);
        }
        return out;
    }

    // ------------------------------------------------------------------ look

    private Map<String, String> ph(Player p, Job j) {
        JobProgress pr = jm().getProgress(p.getUniqueId(), j.getId());
        int level = pr == null ? 1 : pr.getLevel();
        int xp = pr == null ? 0 : pr.getXp();
        int req = required(level);
        Map<String, String> ph = new HashMap<>();
        ph.put("name", j.getDisplayName());
        ph.put("level", String.valueOf(level));
        ph.put("max", String.valueOf(j.getMaxLevel()));
        ph.put("xp", String.valueOf(xp));
        ph.put("required", String.valueOf(req));
        ph.put("bar", bar(xp, req));
        ph.put("jobs", String.valueOf(jm().getJobs(p.getUniqueId()).size()));
        ph.put("max_jobs", String.valueOf(jm().getMaxJobs(p)));
        return ph;
    }

    @Override
    public HoloLook look(Player p, String key) {
        boolean toggle = key.endsWith("#toggle");
        Job j = job(toggle ? key.substring(0, key.length() - 7) : key);
        if (j == null) return null;
        Map<String, String> ph = ph(p, j);
        boolean working = jm().hasJob(p.getUniqueId(), j.getId());
        boolean perm = canJoin(p, j);
        boolean full = !working && jm().getJobs(p.getUniqueId()).size() >= jm().getMaxJobs(p);

        if (toggle) {
            String st = working ? "leave" : !perm ? "no-permission" : full ? "full" : "join";
            Material def = switch (st) {
                case "leave" -> Material.RED_DYE;
                case "no-permission" -> Material.BARRIER;
                case "full" -> Material.GRAY_DYE;
                default -> Material.LIME_DYE;
            };
            String label = text("toggle-button." + st + ".label", switch (st) {
                case "leave" -> "&c✖ SALIR";
                case "no-permission" -> "&c✖ Sin permiso";
                case "full" -> "&7Máx. {max_jobs} trabajos";
                default -> "&a&l✔ UNIRSE";
            }, ph);
            String tip = text("toggle-button." + st + ".tooltip", switch (st) {
                case "leave" -> "&7Dejar de trabajar de &f{name} &8(se guarda tu nivel)";
                case "no-permission" -> "&cNo tienes permiso para &f{name}";
                case "full" -> "&7Ya tienes &f{jobs}/{max_jobs} &7trabajos";
                default -> "&7Empezar a trabajar de &f{name}";
            }, ph);
            ItemStack icon = new ItemStack(material(cfg.getString("toggle-button." + st + ".icon"), def));
            return new HoloLook(icon, label, tip, !working && (!perm || full), false);
        }

        ItemStack icon = icon(j.getId());
        String st;
        if (working) {
            st = "working";
            glow(icon);
        } else st = perm ? "available" : "no-permission";
        String label = text("states." + st + ".label", switch (st) {
            case "working" -> "&a● {name} &7Nv.{level}";
            case "no-permission" -> "&8{name}";
            default -> "&f{name}";
        }, ph);
        String tip = text("states." + st + ".tooltip", switch (st) {
            case "working" -> "&f{name} &7Nv.&e{level} {bar} &7{xp}/{required} XP";
            case "no-permission" -> "&cNo tienes permiso para &f{name}";
            default -> "&f{name} &8· &7Clic para ver lo que paga";
        }, ph);
        return new HoloLook(icon, label, tip, false, !perm && !working);
    }

    // ------------------------------------------------------------------ panel "lo que paga"

    @Override
    public HoloMenu menu(Player p, String key) {
        Job j = job(key);
        if (j == null) return null;
        Map<String, String> ph = ph(p, j);
        Map<String, Object> def = new LinkedHashMap<>();
        def.put("theme", "verde");
        def.put("title", "<gradient:#D9FFB3:#5BD12E><b>TRABAJOS</b></gradient>");
        def.put("title-icon", "IRON_PICKAXE");
        def.put("subtitle", "<#B8F28C><b>{name}</b> <gray>· Nv.{level}");
        def.put("columns", 5);
        def.put("rows", 2);
        def.put("back", "trabajos");
        HoloMenu m = template("preview-menu", "job:" + j.getId(), ph, def);

        List<HoloMenu.Button> list = new ArrayList<>();
        HoloMenu.Button toggle = button("toggle", "job:" + j.getId() + "#toggle", "[job-toggle] " + j.getId());
        toggle.pinned = true;
        toggle.span = Math.max(1, Math.min(m.columns, cfg.getInt("toggle-button.span", 2)));
        list.add(toggle);

        record Pay(JobActionType type, String target, Reward r) {
        }
        List<Pay> pays = new ArrayList<>();
        Map<JobActionType, Map<String, Reward>> actions = j.getActions();
        if (actions != null) {
            actions.forEach((type, map) -> {
                if (map != null) map.forEach((t, r) -> {
                    if (r != null) pays.add(new Pay(type, t, r));
                });
            });
        }
        String sort = cfg.getString("sort", "money");
        if (sort.equalsIgnoreCase("money")) {
            pays.sort((a, b) -> Double.compare(b.r().getMoney(), a.r().getMoney()));
        } else if (sort.equalsIgnoreCase("xp")) {
            pays.sort((a, b) -> Integer.compare(b.r().getXp(), a.r().getXp()));
        }
        int limit = cfg.getInt("max-entries", 120);
        int i = 0;
        for (Pay pay : pays) {
            if (i >= limit) break;
            HoloMenu.Button b = new HoloMenu.Button();
            b.id = "pay" + (i++);
            b.stack = targetIcon(pay.type(), pay.target());
            Map<String, String> pp = new HashMap<>();
            pp.put("money", money(pay.r().getMoney()));
            pp.put("xp", String.valueOf(pay.r().getXp()));
            pp.put("action", actionName(pay.type()));
            pp.put("target", pretty(pay.target().toLowerCase(Locale.ROOT)));
            b.name = text("pay.label", "&a${money}", pp);
            b.tooltip = text("pay.tooltip", "&7{action} &f{target} &8· &a${money} &8· &b+{xp} XP", pp);
            list.add(b);
        }
        list.addAll(m.buttons);
        m.buttons.clear();
        m.buttons.addAll(list);
        return m;
    }

    private ItemStack targetIcon(JobActionType type, String target) {
        String t = target == null ? "" : target.trim().toUpperCase(Locale.ROOT);
        if (t.contains(":")) t = t.substring(t.indexOf(':') + 1);
        Material m = Material.matchMaterial(t);
        if (m != null && m.isItem()) return new ItemStack(m);
        Material egg = Material.matchMaterial(t + "_SPAWN_EGG");
        if (egg != null) return new ItemStack(egg);
        return new ItemStack(switch (type.name()) {
            case "KILL", "DAMAGE", "KILL_MYTHIC_MOB", "KILL_BOSS" -> Material.IRON_SWORD;
            case "FISH" -> Material.FISHING_ROD;
            case "ENCHANT" -> Material.ENCHANTING_TABLE;
            case "CRAFT" -> Material.CRAFTING_TABLE;
            case "BREW" -> Material.BREWING_STAND;
            case "COOK" -> Material.FURNACE;
            case "ENTER_REGION", "LEAVE_REGION" -> Material.COMPASS;
            case "CONSUME" -> Material.COOKED_BEEF;
            default -> Material.PAPER;
        });
    }

    private String actionName(JobActionType type) {
        String def = switch (type.name()) {
            case "BREAK" -> "Romper";
            case "PLACE" -> "Colocar";
            case "INTERACT", "INTERACT_ENTITY" -> "Usar";
            case "KILL", "KILL_MYTHIC_MOB" -> "Matar";
            case "KILL_BOSS" -> "Derrotar jefe";
            case "DAMAGE" -> "Dañar";
            case "FISH" -> "Pescar";
            case "ENCHANT" -> "Encantar";
            case "CRAFT" -> "Fabricar";
            case "BREW" -> "Preparar";
            case "COOK" -> "Cocinar";
            case "ENTER_REGION" -> "Entrar a";
            case "LEAVE_REGION" -> "Salir de";
            case "CONSUME" -> "Comer";
            default -> pretty(type.name().toLowerCase(Locale.ROOT));
        };
        return cfg.getString("action-names." + type.name().toLowerCase(Locale.ROOT), def);
    }

    // ------------------------------------------------------------------ acciones

    @Override
    public boolean action(Player p, String tag, String arg) {
        switch (tag) {
            case "job-join", "job-leave", "job-toggle" -> {
                Job j = job(arg);
                if (j == null) {
                    p.sendMessage(HoloText.parse("&cEse trabajo no existe.", p));
                    return true;
                }
                boolean working = jm().hasJob(p.getUniqueId(), j.getId());
                boolean leave = tag.equals("job-leave") || (tag.equals("job-toggle") && working);
                if (leave) {
                    if (working) {
                        jm().removeJob(p, j.getId());
                        jm().savePlayer(p.getUniqueId());
                        msg(p, "job.left", "&eDejaste el trabajo &f{job}", j);
                    }
                } else if (!working) {
                    if (!canJoin(p, j)) {
                        p.sendMessage(HoloText.parse("&cNo tienes permiso para este trabajo.", p));
                    } else if (jm().addJob(p, j.getId())) {
                        jm().savePlayer(p.getUniqueId());
                        msg(p, "job.joined", "&aAhora trabajas de &f{job}", j);
                    } else {
                        p.sendMessage(HoloText.parse(text("toggle-button.full.message",
                                "&cYa tienes el máximo de trabajos ({max_jobs}).", ph(p, j)), p));
                    }
                }
                manager.refreshLive(p);
                return true;
            }
            case "job-detail" -> {
                Job j = job(arg);
                if (j != null) {
                    manager.close(p, false);
                    jobs.getJobDetailGUI().open(p, j, 0);
                }
                return true;
            }
            case "job-menu" -> {
                manager.close(p, false);
                jobs.getJobGUI().openJobGUI(p, 0);
                return true;
            }
            default -> {
                return false;
            }
        }
    }

    private void msg(Player p, String path, String def, Job j) {
        String s;
        try {
            s = jobs.getMessageManager().get(path);
        } catch (Throwable e) {
            s = null;
        }
        if (s == null || s.isEmpty() || s.equals(path)) s = def;
        p.sendMessage(HoloText.parse(s.replace("{job}", j.getDisplayName()), p));
    }
}
