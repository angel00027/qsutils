package org.qs.qsutils.chat;

import io.papermc.paper.event.player.AsyncChatEvent;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.JoinConfiguration;
import net.kyori.adventure.text.event.ClickEvent;
import net.kyori.adventure.text.event.HoverEvent;
import net.kyori.adventure.text.minimessage.MiniMessage;
import net.kyori.adventure.text.minimessage.tag.resolver.Placeholder;
import net.kyori.adventure.text.minimessage.tag.resolver.TagResolver;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.command.CommandSender;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.persistence.PersistentDataContainer;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.scheduler.BukkitTask;
import org.qs.qsutils.holomenu.HoloText;
import org.qs.qsutils.nameplate.BedrockCheck;
import org.qs.qsutils.nameplate.HudText;
import org.qs.qsutils.nameplate.NpFont;

import java.io.File;
import java.io.IOException;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ThreadLocalRandom;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Chat de qsutils (chat.yml):
 *  - formato con tag + rango + nombre (hover con info, click para enviar /msg) + mensaje
 *  - tags (iconos que elige cada jugador), colores de chat, iconos :nombre: en el mensaje, menciones @jugador
 *  - canales (global, staff, aventura = solo anuncios...)
 *  - anuncios automáticos, limpiar chat, silenciar chat, modo lento
 */
public class ChatManager implements Listener {

    public static final String ADMIN = "qsutils.chat.admin";
    public static final String BYPASS = "qsutils.chat.bypass";
    private static final MiniMessage MINI = MiniMessage.miniMessage();
    private static final Pattern EMOJI = Pattern.compile(":([a-z0-9_]+):");

    public record Channel(String id, String name, String prefix, String permission, boolean write,
                          boolean alwaysHear, boolean hideOthers, int radius, String shortcut,
                          Material icon, List<String> description) {
    }

    public record Tag(String id, String name, String text, String permission, Material icon, List<String> description) {
    }

    public record ChatColorOpt(String id, String name, String color, String permission, Material icon) {
    }

    public record Announcement(String id, List<String> lines, String permission) {
    }

    private record Format(String permission, String format) {
    }

    /** Lo que eligió cada jugador (se guarda en el propio jugador). */
    static final class Data {
        volatile String channel, tag, color;
        volatile boolean noAnnouncements;
    }

    private final JavaPlugin plugin;
    private final NamespacedKey kChannel, kTag, kColor, kAnn;
    private final Map<UUID, Data> data = new ConcurrentHashMap<>();
    private final Set<UUID> bedrock = ConcurrentHashMap.newKeySet();
    private final Map<UUID, Long> lastMessage = new ConcurrentHashMap<>();

    private File file;
    private FileConfiguration cfg;
    private volatile boolean enabled;
    private volatile Map<String, Channel> channels = Map.of();
    private volatile Map<String, Tag> tags = Map.of();
    private volatile Map<String, ChatColorOpt> colors = Map.of();
    private volatile Map<String, Announcement> announcements = Map.of();
    private volatile List<Format> formats = List.of();
    private volatile String defaultChannel = "global";
    private volatile String nameFormat, click, mentionColor, mentionSound;
    private volatile List<String> hover = List.of();
    private volatile boolean mentions, emojis, tagHover;
    private volatile boolean muted;
    private volatile int slowSeconds;
    private int clearLines;

    private boolean annEnabled, annRandom;
    private int annInterval, annIndex;
    private String annSound, annManual;
    private BukkitTask annTask;

    public ChatManager(JavaPlugin plugin) {
        this.plugin = plugin;
        kChannel = new NamespacedKey(plugin, "chat_channel");
        kTag = new NamespacedKey(plugin, "chat_tag");
        kColor = new NamespacedKey(plugin, "chat_color");
        kAnn = new NamespacedKey(plugin, "chat_no_ann");
    }

    // =====================================================================
    // Carga
    // =====================================================================

    public void load() {
        file = new File(plugin.getDataFolder(), "chat.yml");
        if (!file.exists()) plugin.saveResource("chat.yml", false);
        cfg = YamlConfiguration.loadConfiguration(file);

        enabled = cfg.getBoolean("activado", true);

        Map<String, Channel> ch = new LinkedHashMap<>();
        ConfigurationSection cs = cfg.getConfigurationSection("canales");
        if (cs != null) {
            for (String id : cs.getKeys(false)) {
                ConfigurationSection c = cs.getConfigurationSection(id);
                if (c == null) continue;
                ch.put(id.toLowerCase(Locale.ROOT), new Channel(id.toLowerCase(Locale.ROOT),
                        c.getString("nombre", id), c.getString("prefijo", ""), c.getString("permiso", ""),
                        c.getBoolean("escribir", true), c.getBoolean("escuchar-siempre", false),
                        c.getBoolean("ocultar-otros", false), c.getInt("radio", -1), c.getString("atajo", ""),
                        mat(c.getString("material"), Material.PAPER), c.getStringList("descripcion")));
            }
        }
        if (ch.isEmpty()) {
            ch.put("global", new Channel("global", "&aGlobal", "", "", true, true, false, -1, "",
                    Material.GRASS_BLOCK, List.of()));
        }
        channels = ch;
        String dc = cfg.getString("canal-por-defecto", "global").toLowerCase(Locale.ROOT);
        defaultChannel = ch.containsKey(dc) ? dc : ch.keySet().iterator().next();

        Map<String, Tag> tg = new LinkedHashMap<>();
        ConfigurationSection ts = cfg.getConfigurationSection("tags");
        if (ts != null) {
            for (String id : ts.getKeys(false)) {
                ConfigurationSection c = ts.getConfigurationSection(id);
                if (c == null) continue;
                String key = id.toLowerCase(Locale.ROOT);
                tg.put(key, new Tag(key, c.getString("nombre", id), c.getString("tag", ""),
                        c.contains("permiso") ? c.getString("permiso", "") : "qsutils.chat.tag." + key,
                        mat(c.getString("material"), Material.NAME_TAG), c.getStringList("descripcion")));
            }
        }
        tags = tg;

        Map<String, ChatColorOpt> co = new LinkedHashMap<>();
        ConfigurationSection ccs = cfg.getConfigurationSection("colores");
        if (ccs != null) {
            for (String id : ccs.getKeys(false)) {
                ConfigurationSection c = ccs.getConfigurationSection(id);
                if (c == null) continue;
                String key = id.toLowerCase(Locale.ROOT);
                co.put(key, new ChatColorOpt(key, c.getString("nombre", id), c.getString("color", "&f"),
                        c.contains("permiso") ? c.getString("permiso", "") : "qsutils.chat.color." + key,
                        mat(c.getString("material"), Material.WHITE_DYE)));
            }
        }
        colors = co;

        List<Format> fm = new ArrayList<>();
        ConfigurationSection fs = cfg.getConfigurationSection("formatos");
        if (fs != null) {
            for (String id : fs.getKeys(false)) {
                ConfigurationSection c = fs.getConfigurationSection(id);
                if (c != null && c.getString("formato") != null) {
                    fm.add(new Format(c.getString("permiso", ""), c.getString("formato")));
                }
            }
        }
        if (fm.isEmpty()) fm.add(new Format("", "{tag}{rango}{nombre} &8» &f{mensaje}"));
        formats = fm;

        nameFormat = cfg.getString("formato-nombre", "&f{jugador}");
        hover = cfg.getStringList("hover-nombre");
        click = cfg.getString("click-nombre", "sugerir:/msg {jugador} ");
        tagHover = cfg.getBoolean("hover-tag", true);
        mentions = cfg.getBoolean("menciones.activado", true);
        mentionColor = cfg.getString("menciones.color", "&e&l");
        mentionSound = cfg.getString("menciones.sonido", "entity.experience_orb.pickup");
        emojis = cfg.getBoolean("iconos-en-mensajes", true);
        slowSeconds = Math.max(0, cfg.getInt("espera-segundos", 0));
        clearLines = Math.max(1, cfg.getInt("lineas-limpiar", 100));

        Map<String, Announcement> an = new LinkedHashMap<>();
        ConfigurationSection as = cfg.getConfigurationSection("anuncios.mensajes");
        if (as != null) {
            for (String id : as.getKeys(false)) {
                List<String> lines;
                String perm = "";
                if (as.isConfigurationSection(id)) {
                    lines = as.getStringList(id + ".lineas");
                    perm = as.getString(id + ".permiso", "");
                } else {
                    lines = as.getStringList(id);
                }
                if (!lines.isEmpty()) an.put(id, new Announcement(id, lines, perm));
            }
        }
        announcements = an;
        annEnabled = cfg.getBoolean("anuncios.activado", true);
        annRandom = cfg.getBoolean("anuncios.aleatorio", false);
        annInterval = Math.max(10, cfg.getInt("anuncios.intervalo-segundos", 300));
        annSound = cfg.getString("anuncios.sonido", "block.note_block.pling");
        annManual = cfg.getString("anuncios.formato-manual", "&6&lANUNCIO &8» &f{texto}");
        restartAnnouncements();

        for (Player p : Bukkit.getOnlinePlayers()) loadData(p);
    }

    public void shutdown() {
        if (annTask != null) annTask.cancel();
        annTask = null;
    }

    private void restartAnnouncements() {
        if (annTask != null) annTask.cancel();
        annTask = null;
        if (!annEnabled || announcements.isEmpty()) return;
        long t = annInterval * 20L;
        annTask = Bukkit.getScheduler().runTaskTimer(plugin, this::nextAnnouncement, t, t);
    }

    private void save() {
        try {
            cfg.save(file);
        } catch (IOException e) {
            plugin.getLogger().warning("[Chat] No se pudo guardar chat.yml: " + e.getMessage());
        }
    }

    private static Material mat(String s, Material def) {
        if (s == null) return def;
        Material m = Material.matchMaterial(s);
        return m == null || !m.isItem() ? def : m;
    }

    // =====================================================================
    // Datos del jugador
    // =====================================================================

    private void loadData(Player p) {
        PersistentDataContainer pdc = p.getPersistentDataContainer();
        Data d = new Data();
        d.channel = pdc.get(kChannel, PersistentDataType.STRING);
        d.tag = pdc.get(kTag, PersistentDataType.STRING);
        d.color = pdc.get(kColor, PersistentDataType.STRING);
        d.noAnnouncements = pdc.has(kAnn, PersistentDataType.BYTE);
        data.put(p.getUniqueId(), d);
        if (BedrockCheck.isBedrock(p)) bedrock.add(p.getUniqueId());
    }

    private Data data(Player p) {
        return data.computeIfAbsent(p.getUniqueId(), u -> new Data());
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void onJoin(PlayerJoinEvent e) {
        loadData(e.getPlayer());
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent e) {
        UUID u = e.getPlayer().getUniqueId();
        data.remove(u);
        bedrock.remove(u);
        lastMessage.remove(u);
    }

    public boolean isBedrock(Player p) {
        return bedrock.contains(p.getUniqueId());
    }

    public Map<String, Channel> channels() {
        return channels;
    }

    public Map<String, Tag> tags() {
        return tags;
    }

    public Map<String, ChatColorOpt> colors() {
        return colors;
    }

    public Map<String, Announcement> announcements() {
        return announcements;
    }

    public Channel channelOf(Player p) {
        String id = data(p).channel;
        Channel c = id == null ? null : channels.get(id);
        if (c == null || !canJoin(p, c)) c = channels.get(defaultChannel);
        return c;
    }

    public Tag tagOf(Player p) {
        String id = data(p).tag;
        Tag t = id == null ? null : tags.get(id);
        return t != null && canUse(p, t.permission()) ? t : null;
    }

    public ChatColorOpt colorOf(Player p) {
        String id = data(p).color;
        ChatColorOpt c = id == null ? null : colors.get(id);
        return c != null && canUse(p, c.permission()) ? c : null;
    }

    public boolean canJoin(Player p, Channel c) {
        return canUse(p, c.permission());
    }

    public static boolean canUse(Player p, String perm) {
        return perm == null || perm.isEmpty() || p.hasPermission(perm);
    }

    public void setChannel(Player p, Channel c) {
        data(p).channel = c.id();
        p.getPersistentDataContainer().set(kChannel, PersistentDataType.STRING, c.id());
    }

    public void setTag(Player p, Tag t) {
        data(p).tag = t == null ? null : t.id();
        if (t == null) p.getPersistentDataContainer().remove(kTag);
        else p.getPersistentDataContainer().set(kTag, PersistentDataType.STRING, t.id());
    }

    public void setColor(Player p, ChatColorOpt c) {
        data(p).color = c == null ? null : c.id();
        if (c == null) p.getPersistentDataContainer().remove(kColor);
        else p.getPersistentDataContainer().set(kColor, PersistentDataType.STRING, c.id());
    }

    public boolean receivesAnnouncements(Player p) {
        return !data(p).noAnnouncements;
    }

    public void setReceivesAnnouncements(Player p, boolean on) {
        data(p).noAnnouncements = !on;
        if (on) p.getPersistentDataContainer().remove(kAnn);
        else p.getPersistentDataContainer().set(kAnn, PersistentDataType.BYTE, (byte) 1);
    }

    // =====================================================================
    // Chat
    // =====================================================================

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onChat(AsyncChatEvent e) {
        if (!enabled) return;
        Player p = e.getPlayer();
        String raw = PlainTextComponentSerializer.plainText().serialize(e.message());
        Channel ch = channelOf(p);

        // Atajo: "#hola" -> canal staff
        for (Channel c : channels.values()) {
            String s = c.shortcut();
            if (!s.isEmpty() && raw.startsWith(s) && raw.length() > s.length() && canJoin(p, c) && c.write()) {
                ch = c;
                raw = raw.substring(s.length()).strip();
                break;
            }
        }
        if (raw.isBlank()) {
            e.setCancelled(true);
            return;
        }
        if (!ch.write()) {
            e.setCancelled(true);
            msg(p, "canal-sin-escribir", "{canal}", ch.name());
            return;
        }
        boolean bypass = p.hasPermission(BYPASS);
        if (muted && !bypass) {
            e.setCancelled(true);
            msg(p, "chat-silenciado");
            return;
        }
        if (slowSeconds > 0 && !bypass) {
            long now = System.currentTimeMillis();
            Long last = lastMessage.get(p.getUniqueId());
            if (last != null && now - last < slowSeconds * 1000L) {
                e.setCancelled(true);
                long left = (slowSeconds * 1000L - (now - last) + 999) / 1000;
                msg(p, "modo-lento", "{segundos}", String.valueOf(left));
                return;
            }
            lastMessage.put(p.getUniqueId(), now);
        }

        final Channel fch = ch;
        e.viewers().removeIf(a -> a instanceof Player v && !hears(v, fch, p));

        List<Player> mentioned = mentions ? mentioned(p, raw, fch) : List.of();
        Component java = build(p, fch, raw, false, mentioned);
        Component bed = bedrock.isEmpty() ? java : build(p, fch, raw, true, mentioned);
        e.renderer((source, displayName, message, viewer) ->
                viewer instanceof Player v && bedrock.contains(v.getUniqueId()) ? bed : java);

        if (!mentioned.isEmpty()) {
            Bukkit.getScheduler().runTask(plugin, () -> {
                for (Player v : mentioned) {
                    if (!v.isOnline()) continue;
                    if (!mentionSound.isEmpty()) {
                        try {
                            v.playSound(v.getLocation(), mentionSound, 1f, 1.3f);
                        } catch (Throwable ignored) {
                        }
                    }
                    v.sendActionBar(HoloText.parse(text("mencion", "&e{jugador} &7te mencionó en el chat")
                            .replace("{jugador}", p.getName()), null));
                }
            });
        }
    }

    /** ¿v ve un mensaje del canal ch? */
    private boolean hears(Player v, Channel ch, Player sender) {
        if (v.equals(sender)) return true;
        if (!canJoin(v, ch)) return false;
        Channel vc = channelOf(v);
        if (vc != ch && (!ch.alwaysHear() || vc.hideOthers())) return false;
        if (ch.radius() > 0) {
            if (!v.getWorld().equals(sender.getWorld())) return false;
            return v.getLocation().distanceSquared(sender.getLocation()) <= (double) ch.radius() * ch.radius();
        }
        return true;
    }

    private List<Player> mentioned(Player p, String raw, Channel ch) {
        if (raw.indexOf('@') < 0) return List.of();
        String low = raw.toLowerCase(Locale.ROOT);
        List<Player> out = new ArrayList<>();
        for (Player v : Bukkit.getOnlinePlayers()) {
            if (v.equals(p)) continue;
            if (low.contains("@" + v.getName().toLowerCase(Locale.ROOT)) && hears(v, ch, p)) out.add(v);
        }
        return out;
    }

    private String formatFor(Player p) {
        for (Format f : formats) if (canUse(p, f.permission())) return f.format();
        return formats.get(formats.size() - 1).format();
    }

    /** Línea completa del chat para un tipo de cliente. */
    public Component build(Player p, Channel ch, String raw, boolean bedrockView, List<Player> mentioned) {
        Tag t = tagOf(p);
        String fmt = (ch == null ? "" : ch.prefix()) + formatFor(p);
        fmt = fmt.replace("{tag}", t == null || t.text().isEmpty() ? "" : "{tagc} ")
                .replace("{canal}", ch == null ? "" : ch.name());
        Component base = HudText.parse(fmt, p, bedrockView);

        Component name = HudText.parse(nameFormat, p, bedrockView);
        if (!hover.isEmpty()) name = name.hoverEvent(HoverEvent.showText(lines(hover, p, bedrockView)));
        ClickEvent ce = clickEvent(click, p);
        if (ce != null) name = name.clickEvent(ce);
        Component msg = message(p, raw, bedrockView, mentioned);

        if (t != null) {
            Component tc = HudText.parse(t.text(), p, bedrockView);
            if (tagHover) {
                List<String> h = new ArrayList<>();
                h.add(t.name());
                h.addAll(t.description());
                tc = tc.hoverEvent(HoverEvent.showText(lines(h, p, bedrockView)));
            }
            final Component ftc = tc;
            base = base.replaceText(b -> b.matchLiteral("{tagc}").once().replacement(ftc));
        }
        final Component fn = name;
        base = base.replaceText(b -> b.matchLiteral("{nombre}").once().replacement(fn))
                .replaceText(b -> b.matchLiteral("{mensaje}").once().replacement(msg));
        return base;
    }

    private static Component lines(List<String> lines, Player p, boolean bedrockView) {
        List<Component> out = new ArrayList<>(lines.size());
        for (String l : lines) out.add(HudText.parse(l, p, bedrockView));
        return Component.join(JoinConfiguration.newlines(), out);
    }

    static ClickEvent clickEvent(String spec, Player p) {
        if (spec == null || spec.isBlank()) return null;
        int i = spec.indexOf(':');
        if (i < 0) return null;
        String type = spec.substring(0, i).strip().toLowerCase(Locale.ROOT);
        String v = HudText.resolve(spec.substring(i + 1), p);
        return switch (type) {
            case "sugerir", "suggest" -> ClickEvent.suggestCommand(v);
            case "ejecutar", "run" -> ClickEvent.runCommand(v);
            case "url" -> ClickEvent.openUrl(v);
            case "copiar", "copy" -> ClickEvent.copyToClipboard(v);
            default -> null;
        };
    }

    /** El mensaje del jugador: escapado (no puede meter clicks ni etiquetas), con su color, iconos y menciones. */
    private Component message(Player p, String raw, boolean bedrockView, List<Player> mentioned) {
        String body = MINI.escapeTags(raw);
        if (p.hasPermission("qsutils.chat.colores")) body = HoloText.legacyToMini(body);
        if (emojis && body.indexOf(':') >= 0 && p.hasPermission("qsutils.chat.iconos")) {
            body = EMOJI.matcher(body).replaceAll(r -> {
                String g = NpFont.icon(r.group(1));
                if (g == null) return Matcher.quoteReplacement(r.group());
                if (bedrockView) return Matcher.quoteReplacement(BedrockCheck.bedrockIcon(g));
                return Matcher.quoteReplacement("<font:qsutils:np>" + g + "</font>");
            });
        }
        List<TagResolver> res = new ArrayList<>();
        for (int i = 0; i < mentioned.size(); i++) {
            Player v = mentioned.get(i);
            String tag = "qsmention" + i;
            body = body.replaceAll("(?i)@" + Pattern.quote(v.getName()) + "\\b", Matcher.quoteReplacement("<" + tag + ">"));
            res.add(Placeholder.component(tag, HoloText.parse(mentionColor + "@" + v.getName(), null)));
        }
        ChatColorOpt c = colorOf(p);
        String col = c == null ? "" : HoloText.legacyToMini(c.color());
        try {
            return MINI.deserialize(col + body, TagResolver.resolver(res));
        } catch (Exception ex) {
            return Component.text(raw);
        }
    }

    /** Vista previa de un color para los menús. */
    public static Component colorPreview(String color, String text) {
        try {
            return MINI.deserialize(HoloText.legacyToMini(color) + MINI.escapeTags(text));
        } catch (Exception e) {
            return Component.text(text);
        }
    }

    // =====================================================================
    // Herramientas de admin
    // =====================================================================

    public void clearChat(CommandSender by) {
        for (Player v : Bukkit.getOnlinePlayers()) {
            if (v.hasPermission(BYPASS)) continue;
            for (int i = 0; i < clearLines; i++) v.sendMessage(Component.empty());
        }
        broadcast(text("chat-limpiado", "&aEl chat fue limpiado por &f{staff}").replace("{staff}", by.getName()));
    }

    public void clearOwn(Player p) {
        for (int i = 0; i < clearLines; i++) p.sendMessage(Component.empty());
    }

    public boolean isMuted() {
        return muted;
    }

    public void setMuted(boolean m, CommandSender by) {
        muted = m;
        broadcast(text(m ? "silencio-activado" : "silencio-desactivado",
                m ? "&cEl chat fue silenciado por &f{staff}" : "&aEl chat vuelve a estar abierto")
                .replace("{staff}", by.getName()));
    }

    public int slowSeconds() {
        return slowSeconds;
    }

    public void setSlow(int s) {
        slowSeconds = Math.max(0, s);
        cfg.set("espera-segundos", slowSeconds);
        save();
    }

    public boolean announcementsEnabled() {
        return annEnabled;
    }

    public int announcementInterval() {
        return annInterval;
    }

    public void setAnnouncementsEnabled(boolean on) {
        annEnabled = on;
        cfg.set("anuncios.activado", on);
        save();
        restartAnnouncements();
    }

    public void nextAnnouncement() {
        List<Announcement> list = new ArrayList<>(announcements.values());
        if (list.isEmpty()) return;
        Announcement a = annRandom ? list.get(ThreadLocalRandom.current().nextInt(list.size()))
                : list.get(annIndex++ % list.size());
        sendAnnouncement(a);
    }

    public void sendAnnouncement(Announcement a) {
        for (Player v : Bukkit.getOnlinePlayers()) {
            if (!receivesAnnouncements(v) || !canUse(v, a.permission())) continue;
            boolean b = isBedrock(v);
            for (String line : a.lines()) v.sendMessage(line(line, v, b));
            sound(v, annSound);
        }
    }

    /** Anuncio escrito a mano (/chat anuncio texto...). Lo ven todos, también quien los tiene desactivados. */
    public void sendManual(String txt) {
        String l = annManual.replace("{texto}", txt);
        for (Player v : Bukkit.getOnlinePlayers()) {
            v.sendMessage(line(l, v, isBedrock(v)));
            sound(v, annSound);
        }
        Bukkit.getConsoleSender().sendMessage(HudText.parseResolved(l, true));
    }

    /** Una línea de anuncio: placeholders del que la ve, y &lt;centrar&gt; al principio para centrarla. */
    private static Component line(String l, Player v, boolean b) {
        boolean center = l.startsWith("<centrar>");
        if (center) l = l.substring("<centrar>".length());
        Component c = HudText.parse(l, v, b);
        if (!center) return c;
        int w = NpFont.width(c);
        int spaces = Math.max(0, (154 - w / 2) / 4);
        return Component.text(" ".repeat(spaces)).append(c);
    }

    private static void sound(Player v, String s) {
        if (s == null || s.isEmpty()) return;
        try {
            v.playSound(v.getLocation(), s, 0.7f, 1f);
        } catch (Throwable ignored) {
        }
    }

    // =====================================================================
    // Mensajes
    // =====================================================================

    public String text(String key, String def) {
        return cfg == null ? def : cfg.getString("mensajes." + key, def);
    }

    public void msg(CommandSender s, String key, String... rep) {
        String t = text(key, DEFAULTS.getOrDefault(key, key));
        if (t.isEmpty()) return;
        for (int i = 0; i + 1 < rep.length; i += 2) t = t.replace(rep[i], rep[i + 1]);
        s.sendMessage(HoloText.parse(text("prefijo", "") + t, null));
    }

    private void broadcast(String t) {
        Component c = HoloText.parse(text("prefijo", "") + t, null);
        for (Player v : Bukkit.getOnlinePlayers()) v.sendMessage(c);
        Bukkit.getConsoleSender().sendMessage(c);
    }

    private static final Map<String, String> DEFAULTS = Map.of(
            "canal-sin-escribir", "&cEn el canal {canal} &cno se puede escribir. Cambia de canal con &f/canal",
            "chat-silenciado", "&cEl chat está silenciado.",
            "modo-lento", "&cEspera &f{segundos}s &cpara volver a escribir.",
            "canal-cambiado", "&aAhora escribes en {canal}",
            "sin-permiso", "&cNo tienes permiso.",
            "recargado", "&aChat y tablist recargados.");
}
