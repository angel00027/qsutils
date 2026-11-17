package org.qs.qsutils.nameplate;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.TextComponent;
import net.milkbowl.vault.chat.Chat;
import net.milkbowl.vault.economy.Economy;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Statistic;
import org.bukkit.World;
import org.bukkit.entity.Player;
import org.bukkit.plugin.RegisteredServiceProvider;
import org.qs.qsutils.holomenu.HoloText;

import java.util.*;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Texto de placas y bossbars:
 *  - placeholders propios {dinero} {rango} {ping} {hora}... (ver GUIA.txt), sin necesitar expansiones de PAPI
 *  - PlaceholderAPI (%...%)
 *  - &lt;icono:nombre&gt;  imagen de nameplates/iconos/nombre.png
 *  - &lt;placa:id&gt;texto&lt;/placa&gt;  caja con la imagen de un estilo detrás
 *  - &lt;espacio:N&gt;  N píxeles de espacio (negativo = hacia atrás)
 * Bedrock: los iconos salen si QSTexturs los lleva al .mcpack (si no, se quitan); las placas quedan como texto.
 */
public final class HudText {

    private static final Pattern VAR = Pattern.compile("\\{([a-z_]+)}");
    private static final Pattern BOX = Pattern.compile("<(?:placa|caja):([A-Za-z0-9_]+)>(.*?)</(?:placa|caja)>", Pattern.DOTALL);
    private static final Pattern ICON = Pattern.compile("<icono:([A-Za-z0-9_]+)>");
    private static final Pattern SPACE = Pattern.compile("<espacio:(-?\\d+)>");

    /** Nombres bonitos para {mundo} (bossbars.yml -> nombres-mundos). */
    static volatile Map<String, String> worldNames = Map.of();

    private HudText() {
    }

    /** Placeholders propios + PAPI + colores + iconos + placas. */
    public static Component parse(String raw, Player p, boolean bedrock) {
        return parseResolved(resolve(raw, p), bedrock);
    }

    /** Solo sustituye placeholders (propios y de PAPI). */
    public static String resolve(String raw, Player p) {
        return HoloText.placeholders(vars(raw, p), p);
    }

    /** Convierte un texto ya resuelto en componente. */
    public static Component parseResolved(String text, boolean bedrock) {
        if (text == null || text.isEmpty()) return Component.empty();
        Matcher m = BOX.matcher(text);
        if (!m.find()) return simple(text, bedrock);
        TextComponent.Builder b = Component.text();
        int last = 0;
        do {
            if (m.start() > last) b.append(simple(text.substring(last, m.start()), bedrock));
            Component inner = simple(m.group(2), bedrock);
            NpFont.Style s = NpFont.style(m.group(1));
            b.append(s == null || bedrock ? inner : NpFont.framed(s, inner));
            last = m.end();
        } while (m.find());
        if (last < text.length()) b.append(simple(text.substring(last), bedrock));
        return b.build();
    }

    private static Component simple(String t, boolean bedrock) {
        if (t.indexOf('<') >= 0) {
            t = ICON.matcher(t).replaceAll(r -> {
                String g = NpFont.icon(r.group(1));
                if (bedrock) return Matcher.quoteReplacement(BedrockCheck.bedrockIcon(g));
                return g == null ? "" : Matcher.quoteReplacement("<font:qsutils:np>" + g + "</font>");
            });
            t = SPACE.matcher(t).replaceAll(r -> {
                int px = Integer.parseInt(r.group(1));
                return bedrock ? (px > 0 ? " " : "") : Matcher.quoteReplacement("<font:qsutils:np>" + NpFont.space(px) + "</font>");
            });
            if (bedrock) t = t.strip();
        }
        // Los rangos de LuckPerms llegan como :vip: y se convierten en glifo dentro de HoloText.parse: hay que
        // convertirlos antes para que wideIcons los parta (si no, Bedrock solo dibuja el primer trozo).
        if (bedrock) t = BedrockCheck.wideIcons(org.qs.qsutils.util.QsTexturs.mini(t));
        return HoloText.parse(t, null);
    }

    // =====================================================================
    // Placeholders propios
    // =====================================================================

    /** Lista de placeholders propios con su descripción (para /placa ayuda). */
    public static final Map<String, String> VARS = new LinkedHashMap<>();

    static {
        VARS.put("jugador", "nombre del jugador");
        VARS.put("dinero", "dinero abreviado (12.5K, 3.1M)");
        VARS.put("dinero_exacto", "dinero completo (12,500.00)");
        VARS.put("rango", "prefijo del rango (LuckPerms vía Vault)");
        VARS.put("sufijo", "sufijo del rango");
        VARS.put("grupo", "grupo principal (LuckPerms vía Vault)");
        VARS.put("ping", "ping en ms");
        VARS.put("ping_color", "&a/&e/&c según el ping");
        VARS.put("mundo", "nombre del mundo (bossbars.yml -> nombres-mundos)");
        VARS.put("x", "coordenada X");
        VARS.put("y", "coordenada Y");
        VARS.put("z", "coordenada Z");
        VARS.put("hora", "hora del mundo (7:00 AM)");
        VARS.put("hora24", "hora del mundo (07:00)");
        VARS.put("clima", "Despejado / Lluvia / Tormenta");
        VARS.put("clima_icono", "icono sol/luna/lluvia según clima y hora");
        VARS.put("vida", "vida actual");
        VARS.put("vida_max", "vida máxima");
        VARS.put("comida", "nivel de comida");
        VARS.put("nivel", "nivel de experiencia");
        VARS.put("asesinatos", "jugadores matados");
        VARS.put("muertes", "veces que murió");
        VARS.put("online", "jugadores conectados");
        VARS.put("max_jugadores", "máximo de jugadores");
        VARS.put("tps", "TPS del servidor");
    }

    static String vars(String raw, Player p) {
        if (raw == null) return "";
        if (p == null || raw.indexOf('{') < 0) return raw;
        Matcher m = VAR.matcher(raw);
        StringBuilder sb = new StringBuilder();
        while (m.find()) {
            String v;
            try {
                v = value(m.group(1), p);
            } catch (Throwable e) {
                v = "?";
            }
            m.appendReplacement(sb, Matcher.quoteReplacement(v == null ? m.group() : v));
        }
        m.appendTail(sb);
        return sb.toString();
    }

    private static String value(String key, Player p) {
        Location l = p.getLocation();
        World w = p.getWorld();
        return switch (key) {
            case "jugador" -> p.getName();
            case "dinero" -> money(p, true);
            case "dinero_exacto" -> money(p, false);
            case "rango" -> {
                Chat c = chat();
                yield c == null ? "" : nz(c.getPlayerPrefix(p));
            }
            case "sufijo" -> {
                Chat c = chat();
                yield c == null ? "" : nz(c.getPlayerSuffix(p));
            }
            case "grupo" -> {
                Chat c = chat();
                String g = c == null ? "" : nz(c.getPrimaryGroup(p));
                yield g.isEmpty() ? g : Character.toUpperCase(g.charAt(0)) + g.substring(1);
            }
            case "ping" -> String.valueOf(p.getPing());
            case "ping_color" -> p.getPing() < 80 ? "&a" : p.getPing() < 160 ? "&e" : "&c";
            case "mundo" -> worldNames.getOrDefault(w.getName().toLowerCase(Locale.ROOT), w.getName());
            case "x" -> String.valueOf(l.getBlockX());
            case "y" -> String.valueOf(l.getBlockY());
            case "z" -> String.valueOf(l.getBlockZ());
            case "hora" -> {
                int[] hm = time(w);
                int h12 = hm[0] % 12 == 0 ? 12 : hm[0] % 12;
                yield h12 + ":" + two(hm[1]) + (hm[0] < 12 ? " AM" : " PM");
            }
            case "hora24" -> {
                int[] hm = time(w);
                yield two(hm[0]) + ":" + two(hm[1]);
            }
            case "clima" -> w.isThundering() ? "Tormenta" : w.hasStorm() ? "Lluvia" : "Despejado";
            case "clima_icono" -> {
                long t = w.getTime();
                yield w.hasStorm() ? "<icono:lluvia>" : (t >= 13000 && t < 23000) ? "<icono:luna>" : "<icono:sol>";
            }
            case "vida" -> String.valueOf((int) Math.ceil(p.getHealth()));
            case "vida_max" -> String.valueOf((int) Math.round(p.getMaxHealth()));
            case "comida" -> String.valueOf(p.getFoodLevel());
            case "nivel" -> String.valueOf(p.getLevel());
            case "asesinatos" -> String.valueOf(p.getStatistic(Statistic.PLAYER_KILLS));
            case "muertes" -> String.valueOf(p.getStatistic(Statistic.DEATHS));
            case "online" -> String.valueOf(Bukkit.getOnlinePlayers().size());
            case "max_jugadores" -> String.valueOf(Bukkit.getMaxPlayers());
            case "tps" -> String.format(Locale.ROOT, "%.1f", Math.min(20, Bukkit.getTPS()[0]));
            default -> null;
        };
    }

    private static int[] time(World w) {
        long t = w.getTime();
        int h = (int) ((t / 1000 + 6) % 24);
        int m = (int) (t % 1000 * 60 / 1000);
        return new int[]{h, m};
    }

    private static String two(int n) {
        return n < 10 ? "0" + n : String.valueOf(n);
    }

    private static String nz(String s) {
        return s == null ? "" : s;
    }

    private static String money(Player p, boolean shortFmt) {
        RegisteredServiceProvider<Economy> rsp = Bukkit.getServicesManager().getRegistration(Economy.class);
        if (rsp == null) return "0";
        double v = rsp.getProvider().getBalance(p);
        if (!shortFmt) return String.format(Locale.US, "%,.2f", v);
        double a = Math.abs(v);
        if (a >= 1e12) return fmt(v / 1e12) + "T";
        if (a >= 1e9) return fmt(v / 1e9) + "B";
        if (a >= 1e6) return fmt(v / 1e6) + "M";
        if (a >= 1e3) return fmt(v / 1e3) + "K";
        return fmt(v);
    }

    private static String fmt(double v) {
        String s = String.format(Locale.US, "%.1f", v);
        return s.endsWith(".0") ? s.substring(0, s.length() - 2) : s;
    }

    private static Chat chat() {
        RegisteredServiceProvider<Chat> rsp = Bukkit.getServicesManager().getRegistration(Chat.class);
        return rsp == null ? null : rsp.getProvider();
    }
}
