package org.qs.qsutils.craft;

import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.inventory.ItemStack;
import org.bukkit.plugin.java.JavaPlugin;
import org.qs.qsutils.util.ItemSerializer;

import java.io.File;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.UUID;

public class CraftQueueManager {

    public static class PendingCraft {
        private final UUID player;
        private final String recipeId;
        private final long readyAt;
        private final String resultBase64;

        public PendingCraft(UUID player, String recipeId, long readyAt, String resultBase64) {
            this.player = player;
            this.recipeId = recipeId;
            this.readyAt = readyAt;
            this.resultBase64 = resultBase64;
        }

        public UUID getPlayer() {
            return player;
        }

        public String getRecipeId() {
            return recipeId;
        }

        public long getReadyAt() {
            return readyAt;
        }

        public String getResultBase64() {
            return resultBase64;
        }

        public boolean isReady() {
            return System.currentTimeMillis() >= readyAt;
        }
    }

    private final JavaPlugin plugin;
    private final File file;
    private final List<PendingCraft> queue = new ArrayList<>();
    private YamlConfiguration config;

    public CraftQueueManager(JavaPlugin plugin) {
        this.plugin = plugin;
        this.file = new File(plugin.getDataFolder(), "craft_queue.yml");
        load();
    }

    public void load() {
        if (!file.exists()) {
            try {
                file.createNewFile();
            } catch (Exception ignored) {}
        }
        config = YamlConfiguration.loadConfiguration(file);
        queue.clear();

        for (String entry : config.getStringList("queue")) {
            String[] parts = entry.split(";", 4);
            if (parts.length < 4) continue;
            try {
                UUID uuid = UUID.fromString(parts[0]);
                long readyAt = Long.parseLong(parts[2]);
                queue.add(new PendingCraft(uuid, parts[1], readyAt, parts[3]));
            } catch (Exception ignored) {}
        }
    }

    public void save() {
        List<String> out = new ArrayList<>();
        for (PendingCraft p : queue) {
            out.add(p.getPlayer() + ";" + p.getRecipeId() + ";" + p.getReadyAt() + ";" + p.getResultBase64());
        }
        config.set("queue", out);
        try {
            config.save(file);
        } catch (Exception e) {
            e.printStackTrace();
        }
    }

    public void start(UUID player, String recipeId, long readyAt, ItemStack result) {
        String base64 = ItemSerializer.toBase64(result);
        if (base64 == null) return;
        queue.add(new PendingCraft(player, recipeId, readyAt, base64));
        save();
    }

    /** Primer craft pendiente (aun no reclamado) de ese jugador y receta. */
    public PendingCraft getPending(UUID player, String recipeId) {
        PendingCraft found = null;
        for (PendingCraft p : queue) {
            if (!p.getPlayer().equals(player)) continue;
            if (!p.getRecipeId().equalsIgnoreCase(recipeId)) continue;
            if (found == null || p.getReadyAt() < found.getReadyAt()) {
                found = p;
            }
        }
        return found;
    }

    /** Primer craft ya listo para reclamar, o null. */
    public PendingCraft getReady(UUID player, String recipeId) {
        PendingCraft pending = getPending(player, recipeId);
        if (pending == null || !pending.isReady()) return null;
        return pending;
    }

    public List<PendingCraft> getFor(UUID player) {
        List<PendingCraft> list = new ArrayList<>();
        for (PendingCraft p : queue) {
            if (p.getPlayer().equals(player)) list.add(p);
        }
        return list;
    }

    public boolean hasPending(UUID player) {
        for (PendingCraft p : queue) {
            if (p.getPlayer().equals(player)) return true;
        }
        return false;
    }

    public void remove(PendingCraft pending) {
        queue.remove(pending);
        save();
    }

    // =========================================================
    // FORMATO Y PARSEO DE TIEMPO
    // =========================================================
    public static final long SECOND = 1000L;
    public static final long MINUTE = 60 * SECOND;
    public static final long HOUR = 60 * MINUTE;
    public static final long DAY = 24 * HOUR;
    public static final long MONTH = 30 * DAY;
    public static final long YEAR = 365 * DAY;

    public static String formatDuration(long millis) {
        long totalSeconds = Math.max(0, millis / SECOND);
        long years = totalSeconds / (YEAR / SECOND);
        long rem = totalSeconds % (YEAR / SECOND);
        long months = rem / (MONTH / SECOND);
        rem %= (MONTH / SECOND);
        long days = rem / (DAY / SECOND);
        rem %= (DAY / SECOND);
        long hours = rem / (HOUR / SECOND);
        rem %= (HOUR / SECOND);
        long minutes = rem / (MINUTE / SECOND);
        long seconds = rem % (MINUTE / SECOND);

        List<String> parts = new ArrayList<>();
        if (years > 0) parts.add(years == 1 ? "1año" : years + "años");
        if (months > 0) parts.add(months == 1 ? "1mes" : months + "meses");
        if (days > 0) parts.add(days == 1 ? "1día" : days + "días");
        if (hours > 0) parts.add(hours + "h");
        if (minutes > 0) parts.add(minutes + "m");
        if (seconds > 0) parts.add(seconds + "s");
        if (parts.isEmpty()) parts.add("0s");

        if (parts.size() > 3) {
            parts = new ArrayList<>(parts.subList(0, 3));
        }
        return String.join(" ", parts);
    }

    /** Convierte texto como "90", "1h 30m", "5d", "1mes", "1año" a milisegundos. Devuelve -1 si es invalido. */
    public static long parseDurationToMillis(String input) {
        if (input == null) return -1;
        String s = input.toLowerCase(Locale.ROOT).trim().replace(',', ' ');
        String[] tokens = s.split("\\s+");

        long totalMillis = 0;
        boolean any = false;

        for (String token : tokens) {
            if (token.isEmpty()) continue;
            token = token.replace("+", "");

            int k = 0;
            while (k < token.length()
                    && (Character.isDigit(token.charAt(k)) || token.charAt(k) == '.')) {
                k++;
            }
            if (k == 0) return -1;

            double num;
            try {
                num = Double.parseDouble(token.substring(0, k));
            } catch (NumberFormatException ex) {
                return -1;
            }

            String unit = token.substring(k).trim();
            long unitMillis = unitToMillis(unit);
            if (unitMillis < 0) return -1;

            totalMillis += (long) (num * unitMillis);
            any = true;
        }

        if (!any) return -1;
        return totalMillis >= 0 ? totalMillis : -1;
    }

    private static long unitToMillis(String unit) {
        switch (unit) {
            case "":
            case "s":
            case "seg":
            case "segundo":
            case "segundos":
                return SECOND;
            case "m":
            case "min":
            case "minuto":
            case "minutos":
                return MINUTE;
            case "h":
            case "hora":
            case "horas":
                return HOUR;
            case "d":
            case "dia":
            case "días":
            case "dias":
                return DAY;
            case "mes":
            case "meses":
                return MONTH;
            case "a":
            case "anio":
            case "año":
            case "anios":
            case "años":
                return YEAR;
            default:
                return -1;
        }
    }
}