package org.qs.qsutils.chat;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.TextDecoration;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemFlag;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.plugin.java.JavaPlugin;
import org.qs.qsutils.nameplate.HudText;

import java.util.*;
import java.util.function.Consumer;

/** Menús del chat: /chat (jugador) y /chat admin. */
public class ChatMenu implements Listener {

    private static final int[] GRID = {10, 11, 12, 13, 14, 15, 16, 19, 20, 21, 22, 23, 24, 25, 28, 29, 30, 31, 32, 33, 34, 37, 38, 39, 40, 41, 42, 43};

    private static final class Menu implements InventoryHolder {
        final Map<Integer, Consumer<Player>> actions = new HashMap<>();
        Inventory inv;

        @Override
        public Inventory getInventory() {
            return inv;
        }
    }

    private final JavaPlugin plugin;
    private final ChatManager chat;
    private final TabManager tab;

    public ChatMenu(JavaPlugin plugin, ChatManager chat, TabManager tab) {
        this.plugin = plugin;
        this.chat = chat;
        this.tab = tab;
    }

    // =====================================================================
    // Menú del jugador
    // =====================================================================

    public void openMain(Player p) {
        Menu m = menu(27, "&8Chat");
        ChatManager.Channel ch = chat.channelOf(p);
        set(m, p, 10, ch.icon(), "&a&lCanal: " + ch.name(), List.of(
                "&7Dónde escribes y qué mensajes ves.", "", "&eClick para cambiar"), false, this::openChannels);

        ChatManager.ChatColorOpt c = chat.colorOf(p);
        List<Component> colorLore = new ArrayList<>();
        colorLore.add(txt("&7El color de tus mensajes.", p));
        colorLore.add(Component.empty());
        colorLore.add(txt("&7Ahora: ", p).append(ChatManager.colorPreview(c == null ? "&f" : c.color(), "¡Hola a todos!")));
        colorLore.add(Component.empty());
        colorLore.add(txt("&eClick para cambiar", p));
        setRaw(m, 12, item(c == null ? Material.WHITE_DYE : c.icon(), txt("&b&lColor del chat", p), colorLore, false),
                pl -> openColors(pl, 0));

        ChatManager.Tag t = chat.tagOf(p);
        set(m, p, 14, t == null ? Material.NAME_TAG : t.icon(), "&d&lTag", List.of(
                "&7Un icono al lado de tu nombre.", "", "&7Ahora: " + (t == null ? "&8ninguno" : t.text() + " " + t.name()),
                "", "&eClick para cambiar"), false, pl -> openTags(pl, 0));

        boolean ann = chat.receivesAnnouncements(p);
        set(m, p, 16, Material.BELL, "&6&lAnuncios: " + (ann ? "&aSí" : "&cNo"), List.of(
                "&7Recibir los anuncios del servidor.", "", "&eClick para " + (ann ? "desactivar" : "activar")), ann, pl -> {
            chat.setReceivesAnnouncements(pl, !chat.receivesAnnouncements(pl));
            openMain(pl);
        });

        set(m, p, 22, Material.SPONGE, "&f&lLimpiar mi chat", List.of("&7Borra los mensajes de tu pantalla."), false, pl -> {
            pl.closeInventory();
            chat.clearOwn(pl);
        });
        if (p.hasPermission(ChatManager.ADMIN)) {
            set(m, p, 26, Material.COMMAND_BLOCK, "&c&lAdministrar chat", List.of("&7Silenciar, limpiar, anuncios..."),
                    false, this::openAdmin);
        }
        open(p, m);
    }

    public void openChannels(Player p) {
        Menu m = menu(36, "&8Canales de chat");
        ChatManager.Channel cur = chat.channelOf(p);
        int i = 0;
        for (ChatManager.Channel c : chat.channels().values()) {
            if (i >= 14) break;
            boolean can = chat.canJoin(p, c);
            if (!can && !p.hasPermission(ChatManager.ADMIN)) continue;
            List<String> lore = new ArrayList<>(c.description());
            lore.add("");
            if (!c.shortcut().isEmpty()) lore.add("&7Atajo: empieza el mensaje con &f" + c.shortcut());
            if (!c.write()) lore.add("&7Aquí no se escribe: solo ves anuncios.");
            if (c.radius() > 0) lore.add("&7Alcance: &f" + c.radius() + " bloques");
            lore.add(c == cur ? "&a✔ Estás aquí" : can ? "&eClick para entrar" : "&cSin permiso");
            set(m, p, GRID[i++], c.icon(), c.name(), lore, c == cur, pl -> {
                if (!chat.canJoin(pl, c)) return;
                chat.setChannel(pl, c);
                chat.msg(pl, "canal-cambiado", "{canal}", c.name());
                openChannels(pl);
            });
        }
        back(m, p, 31);
        open(p, m);
    }

    public void openColors(Player p, int page) {
        Menu m = menu(54, "&8Color del chat");
        List<ChatManager.ChatColorOpt> list = new ArrayList<>(chat.colors().values());
        ChatManager.ChatColorOpt cur = chat.colorOf(p);
        int from = page * GRID.length;
        for (int i = 0; i < GRID.length && from + i < list.size(); i++) {
            ChatManager.ChatColorOpt c = list.get(from + i);
            boolean can = ChatManager.canUse(p, c.permission());
            List<Component> lore = new ArrayList<>();
            lore.add(txt("&7Así se verá:", p));
            lore.add(ChatManager.colorPreview(c.color(), "¡Hola a todos!"));
            lore.add(Component.empty());
            lore.add(txt(c == cur ? "&a✔ Seleccionado" : can ? "&eClick para usarlo" : "&cBloqueado", p));
            setRaw(m, GRID[i], item(can ? c.icon() : Material.GRAY_DYE, txt(c.name(), p), lore, c == cur), pl -> {
                if (!ChatManager.canUse(pl, c.permission())) return;
                chat.setColor(pl, c);
                openColors(pl, page);
            });
        }
        pages(m, p, page, list.size(), pg -> openColors(p, pg));
        set(m, p, 50, Material.BARRIER, "&cQuitar color", List.of(), false, pl -> {
            chat.setColor(pl, null);
            openColors(pl, page);
        });
        back(m, p, 49);
        open(p, m);
    }

    public void openTags(Player p, int page) {
        Menu m = menu(54, "&8Tags");
        List<ChatManager.Tag> list = new ArrayList<>(chat.tags().values());
        ChatManager.Tag cur = chat.tagOf(p);
        boolean b = chat.isBedrock(p);
        int from = page * GRID.length;
        for (int i = 0; i < GRID.length && from + i < list.size(); i++) {
            ChatManager.Tag t = list.get(from + i);
            boolean can = ChatManager.canUse(p, t.permission());
            List<Component> lore = new ArrayList<>();
            for (String d : t.description()) lore.add(txt(d, p));
            lore.add(txt("&7Vista previa:", p));
            lore.add(HudText.parse(t.text() + " &f" + p.getName() + " &8» &fhola", p, b));
            lore.add(Component.empty());
            lore.add(txt(t == cur ? "&a✔ Seleccionado" : can ? "&eClick para usarlo" : "&cBloqueado", p));
            setRaw(m, GRID[i], item(can ? t.icon() : Material.GRAY_DYE,
                    HudText.parse(t.text() + " " + t.name(), p, b), lore, t == cur), pl -> {
                if (!ChatManager.canUse(pl, t.permission())) return;
                chat.setTag(pl, t);
                openTags(pl, page);
            });
        }
        pages(m, p, page, list.size(), pg -> openTags(p, pg));
        set(m, p, 50, Material.BARRIER, "&cQuitar tag", List.of(), false, pl -> {
            chat.setTag(pl, null);
            openTags(pl, page);
        });
        back(m, p, 49);
        open(p, m);
    }

    // =====================================================================
    // Menú de admin
    // =====================================================================

    public void openAdmin(Player p) {
        if (!p.hasPermission(ChatManager.ADMIN)) return;
        Menu m = menu(36, "&8Administrar chat");
        boolean muted = chat.isMuted();
        set(m, p, 10, muted ? Material.RED_DYE : Material.LIME_DYE, "&f&lChat: " + (muted ? "&cSilenciado" : "&aAbierto"),
                List.of("&7Solo quien tenga &f" + ChatManager.BYPASS, "&7puede hablar si está silenciado.", "",
                        "&eClick para " + (muted ? "abrirlo" : "silenciarlo")), muted, pl -> {
                    chat.setMuted(!chat.isMuted(), pl);
                    openAdmin(pl);
                });
        set(m, p, 11, Material.SPONGE, "&b&lLimpiar el chat", List.of("&7Borra el chat a todos", "&7(menos al staff).", "",
                "&eClick para limpiar"), false, pl -> {
            chat.clearChat(pl);
            openAdmin(pl);
        });
        int slow = chat.slowSeconds();
        set(m, p, 12, Material.CLOCK, "&e&lModo lento: " + (slow == 0 ? "&cNo" : "&a" + slow + "s"),
                List.of("&7Segundos entre mensajes.", "", "&eClick para cambiar &7(0, 3, 5, 10, 30)"), slow > 0, pl -> {
                    int[] steps = {0, 3, 5, 10, 30};
                    int next = 0;
                    for (int i = 0; i < steps.length; i++) if (steps[i] == chat.slowSeconds()) next = steps[(i + 1) % steps.length];
                    chat.setSlow(next);
                    openAdmin(pl);
                });
        boolean ann = chat.announcementsEnabled();
        set(m, p, 13, Material.BELL, "&6&lAnuncios automáticos: " + (ann ? "&aSí" : "&cNo"),
                List.of("&7Cada &f" + chat.announcementInterval() + "s&7, " + chat.announcements().size() + " anuncios.",
                        "&7Se editan en &fchat.yml", "", "&eClick para " + (ann ? "desactivar" : "activar")), ann, pl -> {
                    chat.setAnnouncementsEnabled(!chat.announcementsEnabled());
                    openAdmin(pl);
                });
        set(m, p, 14, Material.PAPER, "&f&lEnviar un anuncio ahora", List.of("&7Elige cuál enviar.", "",
                "&7O escribe uno: &f/chat anuncio <texto>"), false, pl -> openAnnouncements(pl, 0));
        boolean tb = tab.isEnabled();
        set(m, p, 15, Material.PLAYER_HEAD, "&a&lTablist: " + (tb ? "&aSí" : "&cNo"),
                List.of("&7Cabecera, pie y orden de la lista.", "&7Se edita en &ftablist.yml", "",
                        "&eClick para " + (tb ? "desactivar" : "activar")), tb, pl -> {
                    tab.setEnabled(!tab.isEnabled());
                    openAdmin(pl);
                });
        set(m, p, 16, Material.COMPARATOR, "&c&lRecargar", List.of("&7Recarga chat.yml y tablist.yml"), false, pl -> {
            chat.load();
            tab.load();
            chat.msg(pl, "recargado");
            openAdmin(pl);
        });
        set(m, p, 22, Material.OAK_SIGN, "&e&lCanales", List.of("&7Ver y entrar a los canales", "&7(staff, aventura...)"),
                false, this::openChannels);
        back(m, p, 31);
        open(p, m);
    }

    public void openAnnouncements(Player p, int page) {
        if (!p.hasPermission(ChatManager.ADMIN)) return;
        Menu m = menu(54, "&8Enviar anuncio");
        List<ChatManager.Announcement> list = new ArrayList<>(chat.announcements().values());
        boolean b = chat.isBedrock(p);
        int from = page * GRID.length;
        for (int i = 0; i < GRID.length && from + i < list.size(); i++) {
            ChatManager.Announcement a = list.get(from + i);
            List<Component> lore = new ArrayList<>();
            for (String l : a.lines()) lore.add(HudText.parse(l.replace("<centrar>", ""), p, b));
            lore.add(Component.empty());
            lore.add(txt("&eClick para enviarlo ahora", p));
            setRaw(m, GRID[i], item(Material.PAPER, txt("&f" + a.id(), p), lore, false), pl -> {
                chat.sendAnnouncement(a);
                pl.closeInventory();
            });
        }
        pages(m, p, page, list.size(), pg -> openAnnouncements(p, pg));
        set(m, p, 49, Material.ARROW, "&7Volver", List.of(), false, this::openAdmin);
        open(p, m);
    }

    // =====================================================================
    // Utilidades
    // =====================================================================

    private Menu menu(int size, String title) {
        Menu m = new Menu();
        m.inv = Bukkit.createInventory(m, size, txt(title, null));
        ItemStack pane = item(Material.GRAY_STAINED_GLASS_PANE, Component.text(" "), List.of(), false);
        for (int i = 0; i < size; i++) {
            if (i < 9 || i >= size - 9 || i % 9 == 0 || i % 9 == 8) m.inv.setItem(i, pane);
        }
        return m;
    }

    private void open(Player p, Menu m) {
        p.openInventory(m.inv);
    }

    private void back(Menu m, Player p, int slot) {
        set(m, p, slot, Material.ARROW, "&7Volver", List.of(), false, this::openMain);
    }

    private void pages(Menu m, Player p, int page, int total, Consumer<Integer> go) {
        if (page > 0) set(m, p, 45, Material.SPECTRAL_ARROW, "&ePágina anterior", List.of(), false, pl -> go.accept(page - 1));
        if ((page + 1) * GRID.length < total) {
            set(m, p, 53, Material.SPECTRAL_ARROW, "&ePágina siguiente", List.of(), false, pl -> go.accept(page + 1));
        }
    }

    private void set(Menu m, Player p, int slot, Material mat, String name, List<String> lore, boolean glow, Consumer<Player> action) {
        List<Component> l = new ArrayList<>();
        for (String s : lore) l.add(txt(s, p));
        setRaw(m, slot, item(mat, txt(name, p), l, glow), action);
    }

    private void setRaw(Menu m, int slot, ItemStack it, Consumer<Player> action) {
        m.inv.setItem(slot, it);
        if (action != null) m.actions.put(slot, action);
    }

    private Component txt(String s, Player p) {
        return HudText.parse(s, p, p != null && chat.isBedrock(p));
    }

    private static ItemStack item(Material mat, Component name, List<Component> lore, boolean glow) {
        ItemStack it = new ItemStack(mat);
        ItemMeta meta = it.getItemMeta();
        if (meta != null) {
            meta.displayName(name.decorationIfAbsent(TextDecoration.ITALIC, TextDecoration.State.FALSE));
            List<Component> l = new ArrayList<>(lore.size());
            for (Component c : lore) l.add(c.decorationIfAbsent(TextDecoration.ITALIC, TextDecoration.State.FALSE));
            meta.lore(l);
            meta.addItemFlags(ItemFlag.values());
            if (glow) {
                try {
                    meta.setEnchantmentGlintOverride(true);
                } catch (Throwable ignored) {
                }
            }
            it.setItemMeta(meta);
        }
        return it;
    }

    @EventHandler
    public void onClick(InventoryClickEvent e) {
        if (!(e.getInventory().getHolder() instanceof Menu m)) return;
        e.setCancelled(true);
        if (!(e.getWhoClicked() instanceof Player p)) return;
        if (e.getClickedInventory() != e.getInventory()) return;
        Consumer<Player> a = m.actions.get(e.getRawSlot());
        if (a != null) Bukkit.getScheduler().runTask(plugin, () -> a.accept(p));
    }

    @EventHandler
    public void onDrag(InventoryDragEvent e) {
        if (e.getInventory().getHolder() instanceof Menu) e.setCancelled(true);
    }
}
