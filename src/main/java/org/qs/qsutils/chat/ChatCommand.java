package org.qs.qsutils.chat;

import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabExecutor;
import org.bukkit.entity.Player;
import org.qs.qsutils.holomenu.HoloText;

import java.util.*;

/** /chat, /tags, /chatcolor, /canal */
public class ChatCommand implements TabExecutor {

    private final ChatManager chat;
    private final TabManager tab;
    private final ChatMenu menu;

    public ChatCommand(ChatManager chat, TabManager tab, ChatMenu menu) {
        this.chat = chat;
        this.tab = tab;
        this.menu = menu;
    }

    @Override
    public boolean onCommand(CommandSender s, Command cmd, String label, String[] a) {
        String name = cmd.getName().toLowerCase(Locale.ROOT);
        switch (name) {
            case "tags" -> {
                return a.length == 0 ? openOr(s, p -> menu.openTags(p, 0)) : sub(s, label, prepend("tag", a));
            }
            case "chatcolor" -> {
                return a.length == 0 ? openOr(s, p -> menu.openColors(p, 0)) : sub(s, label, prepend("color", a));
            }
            case "canal" -> {
                return a.length == 0 ? openOr(s, menu::openChannels) : sub(s, label, prepend("canal", a));
            }
            default -> {
                return a.length == 0 ? openOr(s, menu::openMain) : sub(s, label, a);
            }
        }
    }

    private static String[] prepend(String first, String[] a) {
        String[] r = new String[a.length + 1];
        r[0] = first;
        System.arraycopy(a, 0, r, 1, a.length);
        return r;
    }

    private boolean openOr(CommandSender s, java.util.function.Consumer<Player> open) {
        if (s instanceof Player p) open.accept(p);
        else help(s);
        return true;
    }

    private boolean sub(CommandSender s, String label, String[] a) {
        String sub = a[0].toLowerCase(Locale.ROOT);
        boolean admin = s.hasPermission(ChatManager.ADMIN);
        Player p = s instanceof Player pl ? pl : null;
        switch (sub) {
            case "canal", "channel" -> {
                if (p == null || a.length < 2) return usage(s, "/canal <" + String.join("|", chat.channels().keySet()) + ">");
                ChatManager.Channel c = chat.channels().get(a[1].toLowerCase(Locale.ROOT));
                if (c == null) return usage(s, "/canal <" + String.join("|", chat.channels().keySet()) + ">");
                if (!chat.canJoin(p, c)) return perm(s);
                chat.setChannel(p, c);
                chat.msg(p, "canal-cambiado", "{canal}", c.name());
            }
            case "color" -> {
                if (p == null || a.length < 2) return usage(s, "/chatcolor <color|quitar>");
                if (a[1].equalsIgnoreCase("quitar")) {
                    chat.setColor(p, null);
                    return ok(s, "&aColor quitado.");
                }
                ChatManager.ChatColorOpt c = chat.colors().get(a[1].toLowerCase(Locale.ROOT));
                if (c == null) return usage(s, "/chatcolor <" + String.join("|", chat.colors().keySet()) + ">");
                if (!ChatManager.canUse(p, c.permission())) return perm(s);
                chat.setColor(p, c);
                s.sendMessage(HoloText.parse("&aColor puesto: ", null).append(ChatManager.colorPreview(c.color(), c.id())));
            }
            case "tag" -> {
                if (p == null || a.length < 2) return usage(s, "/tags <tag|quitar>");
                if (a[1].equalsIgnoreCase("quitar")) {
                    chat.setTag(p, null);
                    return ok(s, "&aTag quitado.");
                }
                ChatManager.Tag t = chat.tags().get(a[1].toLowerCase(Locale.ROOT));
                if (t == null) return usage(s, "/tags <" + String.join("|", chat.tags().keySet()) + ">");
                if (!ChatManager.canUse(p, t.permission())) return perm(s);
                chat.setTag(p, t);
                ok(s, "&aTag puesto: " + t.text() + " " + t.name());
            }
            case "anuncios" -> {
                if (p == null) return true;
                boolean on = !chat.receivesAnnouncements(p);
                chat.setReceivesAnnouncements(p, on);
                ok(s, on ? "&aVuelves a recibir anuncios." : "&eYa no recibirás anuncios automáticos.");
            }
            case "limpiar", "clear" -> {
                if (a.length > 1 && a[1].equalsIgnoreCase("yo") || !admin) {
                    if (p != null) chat.clearOwn(p);
                    return true;
                }
                chat.clearChat(s);
            }
            case "silenciar", "mute" -> {
                if (!admin) return perm(s);
                chat.setMuted(!chat.isMuted(), s);
            }
            case "lento", "slow" -> {
                if (!admin) return perm(s);
                int sec;
                try {
                    sec = a.length > 1 ? Integer.parseInt(a[1]) : 0;
                } catch (NumberFormatException e) {
                    return usage(s, "/chat lento <segundos>");
                }
                chat.setSlow(sec);
                ok(s, sec == 0 ? "&aModo lento desactivado." : "&aModo lento: &f" + sec + "s");
            }
            case "anuncio", "announce" -> {
                if (!admin) return perm(s);
                if (a.length < 2) return usage(s, "/chat anuncio <id|texto...>");
                ChatManager.Announcement an = chat.announcements().get(a[1]);
                if (an != null && a.length == 2) chat.sendAnnouncement(an);
                else chat.sendManual(String.join(" ", Arrays.copyOfRange(a, 1, a.length)));
            }
            case "admin" -> {
                if (!admin) return perm(s);
                if (p != null) menu.openAdmin(p);
            }
            case "reload", "recargar" -> {
                if (!admin) return perm(s);
                chat.load();
                tab.load();
                chat.msg(s, "recargado");
            }
            default -> help(s);
        }
        return true;
    }

    private void help(CommandSender s) {
        ok(s, "&6/chat &7- menú del chat (canal, color, tag)");
        ok(s, "&6/canal <id> &7- cambiar de canal   &6/tags &7- elegir tag   &6/chatcolor &7- color");
        ok(s, "&6/chat anuncios &7- activar/desactivar anuncios   &6/chat limpiar yo &7- limpiar tu chat");
        if (s.hasPermission(ChatManager.ADMIN)) {
            ok(s, "&c/chat admin &7- menú de staff   &c/chat limpiar &7- limpiar a todos");
            ok(s, "&c/chat silenciar &7- silenciar/abrir   &c/chat lento <seg> &7- modo lento");
            ok(s, "&c/chat anuncio <id|texto> &7- enviar anuncio   &c/chat reload");
        }
    }

    private static boolean ok(CommandSender s, String t) {
        s.sendMessage(HoloText.parse(t, null));
        return true;
    }

    private static boolean usage(CommandSender s, String u) {
        return ok(s, "&cUso: &f" + u);
    }

    private boolean perm(CommandSender s) {
        chat.msg(s, "sin-permiso");
        return true;
    }

    @Override
    public List<String> onTabComplete(CommandSender s, Command cmd, String label, String[] a) {
        String name = cmd.getName().toLowerCase(Locale.ROOT);
        List<String> opts = new ArrayList<>();
        String cur = a[a.length - 1].toLowerCase(Locale.ROOT);
        Player p = s instanceof Player pl ? pl : null;
        String sub;
        int idx;
        switch (name) {
            case "tags" -> { sub = "tag"; idx = 0; }
            case "chatcolor" -> { sub = "color"; idx = 0; }
            case "canal" -> { sub = "canal"; idx = 0; }
            default -> {
                if (a.length == 1) {
                    opts.addAll(List.of("canal", "color", "tag", "anuncios", "limpiar"));
                    if (s.hasPermission(ChatManager.ADMIN)) opts.addAll(List.of("admin", "silenciar", "lento", "anuncio", "reload"));
                    return filter(opts, cur);
                }
                sub = a[0].toLowerCase(Locale.ROOT);
                idx = 1;
            }
        }
        if (a.length != idx + 1) return List.of();
        switch (sub) {
            case "canal" -> chat.channels().values().forEach(c -> { if (p == null || chat.canJoin(p, c)) opts.add(c.id()); });
            case "color" -> {
                chat.colors().values().forEach(c -> { if (p == null || ChatManager.canUse(p, c.permission())) opts.add(c.id()); });
                opts.add("quitar");
            }
            case "tag" -> {
                chat.tags().values().forEach(t -> { if (p == null || ChatManager.canUse(p, t.permission())) opts.add(t.id()); });
                opts.add("quitar");
            }
            case "anuncio" -> opts.addAll(chat.announcements().keySet());
            case "limpiar" -> opts.add("yo");
            case "lento" -> opts.addAll(List.of("0", "3", "5", "10", "30"));
            default -> {
            }
        }
        return filter(opts, cur);
    }

    private static List<String> filter(List<String> l, String cur) {
        List<String> out = new ArrayList<>();
        for (String s : l) if (s.toLowerCase(Locale.ROOT).startsWith(cur)) out.add(s);
        return out;
    }
}
