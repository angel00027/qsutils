package org.qs.qsutils.holomenu.integration;

import mp.quesito.qsCrates.QsCrates;
import mp.quesito.qsCrates.reward.Reward;
import mp.quesito.qsCrates.reward.RewardManager;
import org.bukkit.Material;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.qs.qsutils.holomenu.HoloIcon;
import org.qs.qsutils.holomenu.HoloMenu;
import org.qs.qsutils.holomenu.HoloMenuManager;
import org.qs.qsutils.holomenu.HoloText;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * QsCrates en los menús 3D.
 *   source: qscrates              -> un botón por caja (con tus llaves)
 *   live: "crate:legendaria"      -> botón que muestra las llaves que tienes
 *   [open] crate:legendaria       -> panel con todos los premios y su probabilidad + botón Abrir
 *   [crate-open] legendaria       -> abre la caja (gasta llave / dinero, animación normal de QsCrates)
 */
public final class CrateIntegration extends BaseIntegration {

    public CrateIntegration(HoloMenuManager manager, ConfigurationSection cfg) {
        super(manager, cfg);
        if (QsCrates.getInstance() == null) throw new IllegalStateException("QsCrates no está cargado");
    }

    private QsCrates qs() {
        return QsCrates.getInstance();
    }

    @Override
    public String id() {
        return "qscrates";
    }

    @Override
    public String prefix() {
        return "crate";
    }

    private String findId(String key) {
        if (key == null) return null;
        for (String id : qs().getConfigManager().getCrateIds()) {
            if (id.equalsIgnoreCase(key)) return id;
        }
        return null;
    }

    private Map<String, String> ph(Player p, String id, FileConfiguration c) {
        Map<String, String> ph = new HashMap<>();
        ph.put("crate", id);
        ph.put("name", c.getString("nombre", pretty(id)));
        ph.put("keys", String.valueOf(qs().getAbrirCajaManager().getTotalKeys(p, id)));
        double price = c.getDouble("precio", 0);
        ph.put("price", price > 0 ? String.format(Locale.US, "%,.0f", price) : "");
        return ph;
    }

    private ItemStack crateIcon(String id, FileConfiguration c, Player p) {
        HoloIcon custom = HoloIcon.parse(cfg.getConfigurationSection("icons"), id);
        if (custom != null) return custom.build(p);
        return new ItemStack(material(c.getString("material"), Material.CHEST));
    }

    // ------------------------------------------------------------------ source

    @Override
    public List<HoloMenu.Button> source(Player player, ConfigurationSection o) {
        List<String> only = o == null ? List.of() : o.getStringList("crates");
        boolean hideDisabled = o == null || o.getBoolean("hide-disabled", true);
        int span = o == null ? 1 : Math.max(1, o.getInt("span", 1));

        List<String> ids = new ArrayList<>();
        if (!only.isEmpty()) {
            for (String k : only) {
                String id = findId(k);
                if (id != null) ids.add(id);
            }
        } else {
            ids.addAll(qs().getConfigManager().getCrateIds());
            ids.sort(String.CASE_INSENSITIVE_ORDER);
        }
        List<HoloMenu.Button> out = new ArrayList<>();
        for (String id : ids) {
            if (hideDisabled && !qs().getConfigManager().isCrateHabilitada(id)) continue;
            HoloMenu.Button b = button(id, "crate:" + id, "[open] crate:" + id);
            b.span = span;
            out.add(b);
        }
        return out;
    }

    // ------------------------------------------------------------------ look

    @Override
    public HoloLook look(Player p, String key) {
        boolean openBtn = key.endsWith("#open");
        String id = findId(openBtn ? key.substring(0, key.length() - 5) : key);
        if (id == null) return null;
        FileConfiguration c = qs().getConfigManager().getCrate(id);
        if (c == null) return null;
        Map<String, String> ph = ph(p, id, c);
        boolean enabled = qs().getConfigManager().isCrateHabilitada(id);
        boolean needKey = c.getBoolean("requireKey", true);
        int keys = qs().getAbrirCajaManager().getTotalKeys(p, id);

        if (openBtn) {
            String state;
            if (!enabled) state = "disabled";
            else if (needKey) state = keys > 0 ? "with-keys" : "no-keys";
            else state = ph.get("price").isEmpty() ? "free" : "pay";
            Map<String, String> defLabel = Map.of(
                    "with-keys", "&a&l✔ ABRIR &7({keys})",
                    "no-keys", "&c✖ Sin llaves",
                    "pay", "&a&l✔ ABRIR &7(${price})",
                    "free", "&a&l✔ ABRIR",
                    "disabled", "&8Deshabilitada");
            Map<String, String> defTip = Map.of(
                    "with-keys", "&aClic para abrir &f{name} &8· &7Llaves: &e{keys}",
                    "no-keys", "&cNo tienes llaves de &f{name}",
                    "pay", "&aClic para abrir &f{name} &7por &e${price}",
                    "free", "&aClic para abrir &f{name}",
                    "disabled", "&cEsta caja está deshabilitada");
            ItemStack icon = new ItemStack(material(cfg.getString("open-button.icon"), Material.TRIPWIRE_HOOK));
            boolean can = !state.equals("no-keys") && !state.equals("disabled");
            if (can) glow(icon);
            return new HoloLook(icon,
                    text("open-button." + state + ".label", defLabel.get(state), ph),
                    text("open-button." + state + ".tooltip", defTip.get(state), ph),
                    !can, false);
        }

        String label = text("button.label", "{name}", ph);
        String tip = needKey
                ? text("button.tooltip", "&7Llaves: &e{keys} &8· &7Clic para ver los premios", ph)
                : text("button.tooltip-no-key", "&7Clic para ver los premios", ph);
        ItemStack icon = crateIcon(id, c, p);
        if (needKey && keys > 0) glow(icon);
        return new HoloLook(icon, label, tip, false, !enabled || (needKey && keys <= 0 && cfg.getBoolean("dim-without-keys", false)));
    }

    // ------------------------------------------------------------------ panel de premios

    @Override
    public HoloMenu menu(Player p, String key) {
        String id = findId(key);
        if (id == null) return null;
        FileConfiguration c = qs().getConfigManager().getCrate(id);
        if (c == null) return null;
        Map<String, String> ph = ph(p, id, c);

        RewardManager rm = qs().getRewardManager();
        List<Reward> rewards = new ArrayList<>(rm.getRewards(id));
        ph.put("rewards", String.valueOf(rewards.size()));

        Map<String, Object> def = new LinkedHashMap<>();
        def.put("theme", "morado");
        def.put("title", "<gradient:#F3E6FF:#B266FF><b>CAJAS</b></gradient>");
        def.put("title-icon", "ENDER_CHEST");
        def.put("subtitle", "{name} <gray>· {rewards} premios");
        def.put("columns", 5);
        def.put("rows", 2);
        HoloMenu m = template("preview-menu", "crate:" + id, ph, def);

        HoloMenu.Button open = button("open", "crate:" + id + "#open", "[close]", "[crate-open] " + id);
        open.pinned = true;
        open.span = Math.max(1, Math.min(m.columns, cfg.getInt("open-button.span", 2)));
        List<HoloMenu.Button> list = new ArrayList<>();
        list.add(open);

        String sort = cfg.getString("sort", "none").toLowerCase(Locale.ROOT);
        if (sort.equals("rare-first")) rewards.sort(Comparator.comparingInt(Reward::getChance));
        else if (sort.equals("common-first")) rewards.sort(Comparator.comparingInt(Reward::getChance).reversed());

        List<Reward> all = rm.getRewards(id);
        int i = 0;
        for (Reward r : rewards) {
            ItemStack it = r.hasDisplayItem() ? r.getDisplayItem() : r.getItem();
            if (it == null || it.getType().isAir()) it = new ItemStack(Material.PAPER);
            double pct = rm.getChancePercent(r, all);
            String pctTxt = pct < 1 ? String.format(Locale.US, "%.2f", pct) : String.format(Locale.US, "%.1f", pct);
            String color = pct <= 1 ? "&d" : pct <= 5 ? "&6" : pct <= 20 ? "&e" : "&a";

            HoloMenu.Button b = new HoloMenu.Button();
            b.id = "reward" + (i++);
            b.stack = it.clone();
            b.name = color + pctTxt + "%";
            String rareza = pct <= 1 ? "&d&lÉPICO" : pct <= 5 ? "&6&lRARO" : pct <= 20 ? "&e&lPOCO COMÚN" : "&a&lCOMÚN";
            b.tooltipC = HoloText.parse(RewardManager.nombreRecompensa(r), p)
                    .append(HoloText.parse(" &8· &7Probabilidad: " + color + pctTxt + "% &8· " + rareza, p));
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
        if (!tag.equals("crate-open")) return false;
        String id = findId(arg);
        if (id == null) {
            p.sendMessage(HoloText.parse("&cLa caja &f" + arg + " &cno existe.", p));
            return true;
        }
        qs().getAbrirCajaManager().abrirCaja(p, id);
        return true;
    }
}
