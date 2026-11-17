package org.qs.qsutils.nameplate;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.TextDecoration;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabExecutor;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.plugin.java.JavaPlugin;
import org.qs.qsutils.holomenu.HoloText;

import java.util.*;

/** /placa (nameplates) y /qsbar (bossbars). */
public class NameplateCommand implements TabExecutor, Listener {

    private static final String ADMIN = "qsutils.nameplate.admin";

    private final JavaPlugin plugin;
    private final NameplateManager plates;
    private final BossbarManager bars;

    public NameplateCommand(JavaPlugin plugin, NameplateManager plates, BossbarManager bars) {
        this.plugin = plugin;
        this.plates = plates;
        this.bars = bars;
    }

    /** Recarga estilos (fuente del pack de QSTexturs / Nexo), placas y bossbars. */
    public void reloadAll(CommandSender who) {
        bars.load();
        boolean changed = NpFont.build(plugin.getDataFolder(),
                BossbarManager.invisibleColor(bars.config()), plugin.getLogger());
        plates.load();
        if (who != null) {
            msg(who, "&aPlacas y bossbars recargadas (&f" + NpFont.styles().size() + "&a estilos).");
            if (changed) msg(who, "&eEl resource pack cambió: usa &f/qst reload &ey &f/qst pack &e(o &f/nexo reload all &esi usas Nexo) para que Java vea las imágenes nuevas.");
        }
    }

    @Override
    public boolean onCommand(CommandSender s, Command cmd, String label, String[] a) {
        if (cmd.getName().equalsIgnoreCase("qsbar")) return bossbar(s, a);

        String sub = a.length == 0 ? "" : a[0].toLowerCase(Locale.ROOT);
        switch (sub) {
            case "", "menu" -> {
                if (!(s instanceof Player p)) return usage(s);
                open(p, 0);
            }
            case "lista", "list" -> {
                msg(s, "&6Placas disponibles:");
                for (NpFont.Style st : NpFont.styles().values()) {
                    boolean ok = !(s instanceof Player p) || plates.canUse(p, st);
                    msg(s, (ok ? " &a✔ " : " &c✘ ") + "&f" + st.id() + " &7- " + st.name());
                }
            }
            case "set", "poner" -> {
                if (a.length < 2) return usage(s);
                NpFont.Style st = NpFont.style(a[1]);
                if (st == null) {
                    msg(s, "&cEsa placa no existe. Usa &f/" + label + " lista");
                    return true;
                }
                Player target = target(s, a, 2);
                if (target == null) return true;
                if (target == s && !plates.canUse(target, st)) {
                    msg(s, "&cNo tienes permiso para usar esa placa.");
                    return true;
                }
                plates.setStyle(target, st.id());
                plates.preview(target);
                msg(s, "&aPlaca &f" + st.id() + " &apuesta" + (target == s ? "." : " a " + target.getName() + "."));
            }
            case "quitar", "off", "none" -> {
                Player target = target(s, a, 1);
                if (target == null) return true;
                plates.setStyle(target, null);
                msg(s, "&aPlaca quitada" + (target == s ? "." : " a " + target.getName() + "."));
            }
            case "ver", "preview" -> {
                if (!(s instanceof Player p)) return usage(s);
                plates.preview(p);
                msg(s, "&7Mostrando tu placa unos segundos (F5 para verla).");
            }
            case "ayuda", "help", "placeholders" -> {
                msg(s, "&6Placeholders de qsutils &7(placas y bossbars):");
                for (var e : HudText.VARS.entrySet()) msg(s, " &e{" + e.getKey() + "} &7- " + e.getValue());
                msg(s, "&7Iconos: &f<icono:nombre> &7(/" + label + " iconos)  Cajitas: &f<placa:id>texto</placa>");
                msg(s, "&7Guía completa: &fplugins/qsutils/nameplates/GUIA.txt");
            }
            case "iconos", "icons" -> {
                msg(s, "&6Iconos (" + NpFont.iconNames().size() + ") &7- úsalos con &f<icono:nombre>");
                for (String n : NpFont.iconNames()) {
                    s.sendMessage(HudText.parseResolved("<icono:" + n + "> &f" + n,
                            s instanceof Player p && BedrockCheck.isBedrock(p)));
                }
            }
            case "reload" -> {
                if (!s.hasPermission(ADMIN)) return noPerm(s);
                reloadAll(s);
            }
            default -> usage(s);
        }
        return true;
    }

    private boolean bossbar(CommandSender s, String[] a) {
        String sub = a.length == 0 ? "toggle" : a[0].toLowerCase(Locale.ROOT);
        if (sub.equals("reload")) {
            if (!s.hasPermission(ADMIN)) return noPerm(s);
            reloadAll(s);
            return true;
        }
        if (!(s instanceof Player p)) {
            msg(s, "&e/qsbar reload");
            return true;
        }
        boolean on = bars.toggle(p);
        msg(s, on ? "&aBossbars activadas." : "&7Bossbars ocultas. Usa &f/qsbar &7para verlas otra vez.");
        return true;
    }

    private Player target(CommandSender s, String[] a, int idx) {
        if (a.length > idx) {
            if (!s.hasPermission(ADMIN)) {
                noPerm(s);
                return null;
            }
            Player t = Bukkit.getPlayerExact(a[idx]);
            if (t == null) msg(s, "&cJugador no conectado.");
            return t;
        }
        if (s instanceof Player p) return p;
        msg(s, "&cIndica un jugador.");
        return null;
    }

    private boolean usage(CommandSender s) {
        msg(s, "&6/placa &7- menú de placas");
        msg(s, "&6/placa lista &7- ver las placas");
        msg(s, "&6/placa set <placa> &7- ponerte una placa");
        msg(s, "&6/placa quitar &7- quitar tu placa");
        msg(s, "&6/placa iconos &7- ver los iconos");
        msg(s, "&6/placa ayuda &7- placeholders para placas y bossbars");
        msg(s, "&6/placa ver &7- verte la placa unos segundos");
        msg(s, "&6/qsbar &7- ocultar/mostrar bossbars");
        if (s.hasPermission(ADMIN)) msg(s, "&6/placa reload &7| &6/placa set <placa> <jugador>");
        return true;
    }

    private boolean noPerm(CommandSender s) {
        msg(s, "&cNo tienes permiso.");
        return true;
    }

    private static void msg(CommandSender s, String text) {
        s.sendMessage(HoloText.parse(text, null));
    }

    // =====================================================================
    // Menú
    // =====================================================================

    private static final class Holder implements InventoryHolder {
        final int page;
        final List<String> ids = new ArrayList<>();
        Inventory inv;

        Holder(int page) {
            this.page = page;
        }

        @Override
        public Inventory getInventory() {
            return inv;
        }
    }

    public void open(Player p, int page) {
        List<NpFont.Style> all = new ArrayList<>(NpFont.styles().values());
        int per = 45;
        int pages = Math.max(1, (all.size() + per - 1) / per);
        page = Math.max(0, Math.min(page, pages - 1));
        Holder h = new Holder(page);
        Inventory inv = Bukkit.createInventory(h, 54, Component.text("Placas de nombre"));
        h.inv = inv;
        boolean bedrock = BedrockCheck.isBedrock(p);
        String current = plates.getStyleId(p);

        for (int i = 0; i < per && page * per + i < all.size(); i++) {
            NpFont.Style st = all.get(page * per + i);
            h.ids.add(st.id());
            boolean ok = plates.canUse(p, st);
            Material mat = Material.matchMaterial(st.material());
            ItemStack it = new ItemStack(ok ? (mat == null ? Material.NAME_TAG : mat) : Material.GRAY_DYE);
            ItemMeta m = it.getItemMeta();
            m.displayName(HoloText.parse(st.name(), p).decoration(TextDecoration.ITALIC, false));
            List<Component> lore = new ArrayList<>();
            lore.add(Component.empty());
            lore.add(plates.render(p, st.id(), bedrock).decoration(TextDecoration.ITALIC, false));
            lore.add(Component.empty());
            if (st.id().equals(current)) lore.add(line("&a✔ La estás usando"));
            else if (ok) lore.add(line("&eClick para ponértela"));
            else lore.add(line("&cNo la tienes desbloqueada"));
            m.lore(lore);
            if (st.id().equals(current)) m.setEnchantmentGlintOverride(true);
            it.setItemMeta(m);
            inv.setItem(i, it);
        }
        inv.setItem(49, button(Material.BARRIER, "&cQuitar placa"));
        inv.setItem(50, button(Material.SPYGLASS, "&bVerme la placa"));
        if (page > 0) inv.setItem(45, button(Material.ARROW, "&7« Anterior"));
        if (page < pages - 1) inv.setItem(53, button(Material.ARROW, "&7Siguiente »"));
        p.openInventory(inv);
    }

    private static Component line(String s) {
        return HoloText.parse(s, null).decoration(TextDecoration.ITALIC, false);
    }

    private static ItemStack button(Material mat, String name) {
        ItemStack it = new ItemStack(mat);
        ItemMeta m = it.getItemMeta();
        m.displayName(line(name));
        it.setItemMeta(m);
        return it;
    }

    @EventHandler
    public void onClick(InventoryClickEvent e) {
        if (!(e.getInventory().getHolder() instanceof Holder h)) return;
        e.setCancelled(true);
        if (!(e.getWhoClicked() instanceof Player p) || e.getClickedInventory() != e.getInventory()) return;
        int slot = e.getRawSlot();
        if (slot == 49) {
            plates.setStyle(p, null);
            p.closeInventory();
            msg(p, "&aPlaca quitada.");
        } else if (slot == 50) {
            p.closeInventory();
            plates.preview(p);
            msg(p, "&7Mostrando tu placa unos segundos (F5 para verla).");
        } else if (slot == 45 && h.page > 0) {
            open(p, h.page - 1);
        } else if (slot == 53) {
            open(p, h.page + 1);
        } else if (slot < h.ids.size()) {
            NpFont.Style st = NpFont.style(h.ids.get(slot));
            if (st == null) return;
            if (!plates.canUse(p, st)) {
                msg(p, "&cNo tienes esa placa desbloqueada.");
                return;
            }
            plates.setStyle(p, st.id());
            p.closeInventory();
            plates.preview(p);
            msg(p, "&aTe pusiste la placa " + st.name() + "&a.");
        }
    }

    @EventHandler
    public void onDrag(InventoryDragEvent e) {
        if (e.getInventory().getHolder() instanceof Holder) e.setCancelled(true);
    }

    @Override
    public List<String> onTabComplete(CommandSender s, Command cmd, String label, String[] a) {
        List<String> out = new ArrayList<>();
        if (cmd.getName().equalsIgnoreCase("qsbar")) {
            if (a.length == 1) out.addAll(List.of("toggle", "reload"));
        } else if (a.length == 1) {
            out.addAll(List.of("lista", "set", "quitar", "ver", "iconos", "ayuda"));
            if (s.hasPermission(ADMIN)) out.add("reload");
        } else if (a.length == 2 && a[0].equalsIgnoreCase("set")) {
            out.addAll(NpFont.styles().keySet());
        } else if (a.length == 3 && a[0].equalsIgnoreCase("set") && s.hasPermission(ADMIN)) {
            for (Player p : Bukkit.getOnlinePlayers()) out.add(p.getName());
        }
        String last = a.length == 0 ? "" : a[a.length - 1].toLowerCase(Locale.ROOT);
        out.removeIf(x -> !x.toLowerCase(Locale.ROOT).startsWith(last));
        return out;
    }
}
