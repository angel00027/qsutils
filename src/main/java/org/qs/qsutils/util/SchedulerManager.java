package org.qs.qsutils.util;

import com.google.common.io.ByteArrayDataOutput;
import com.google.common.io.ByteStreams;
import org.bukkit.Bukkit;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.scheduler.BukkitRunnable;
import org.bukkit.scheduler.BukkitTask;
import org.qs.qsutils.Qsutils;
import org.qs.qsutils.action.ActionContext;
import org.qs.qsutils.action.ActionExecutor;
import org.qs.qsutils.action.BossBarAction;
import org.qs.qsutils.discord.DiscordWebhook;

import java.io.File;
import java.io.IOException;
import java.time.*;
import java.util.*;

public class SchedulerManager {

    private final Qsutils plugin;
    private final ZoneId zone;

    private BukkitTask task;
    private LocalDateTime lastExecution = null;
    private boolean initialized = false;
    private File dataFile;
    private FileConfiguration dataConfig;
    private final java.util.Map<String, List<Long>> countdownAnnounceCache = new java.util.HashMap<>();

    public SchedulerManager(Qsutils plugin) {
        this.plugin = plugin;
        this.zone = ZoneId.of(plugin.getConfig().getString("scheduler.timezone", "UTC"));

        loadDataFile();
    }

    private void loadDataFile() {
        dataFile = new File(plugin.getDataFolder(), "scheduler_data.yml");

        if (!dataFile.exists()) {
            try {
                dataFile.createNewFile();
            } catch (IOException e) {
                plugin.getLogger().warning("No se pudo crear scheduler_data.yml");
            }
        }

        dataConfig = YamlConfiguration.loadConfiguration(dataFile);
    }

    public void start() {


        if (task != null) {
            task.cancel();
            task = null;
        }

        initialized = false;


        task = new BukkitRunnable() {
            @Override
            public void run() {

                LocalDateTime now = LocalDateTime.now(zone).withNano(0);

                if (now.equals(lastExecution)) return;
                lastExecution = now;

                ConfigurationSection section =
                        plugin.getConfig().getConfigurationSection("scheduler.tasks");

                if (section == null) return;

                for (String key : section.getKeys(false)) {

                    String path = "scheduler.tasks." + key;

                    boolean enabled =
                            plugin.getConfig().getBoolean(path + ".enabled", false);

                    if (!enabled) continue;

                    String type =
                            plugin.getConfig().getString(path + ".type");

                    if (type == null) continue;

                    try {

                        switch (type.toUpperCase()) {

                            // =================================================
                            // ONCE
                            // =================================================
                            case "ONCE" -> {

                                String dateString =
                                        plugin.getConfig().getString(path + ".date");

                                String timeString =
                                        plugin.getConfig().getString(path + ".time");

                                if (dateString == null || timeString == null) {
                                    break;
                                }

                                LocalDate date = LocalDate.parse(dateString);

                                LocalTime time = LocalTime.parse(timeString);

                                LocalDateTime target =
                                        LocalDateTime.of(date, time);

                                if (!isExecuted(key)
                                        && (now.isAfter(target) || now.isEqual(target))) {

                                    // =====================================
                                    // RESTART/OMISION: si el momento ya
                                    // paso hace mas de 3s (servidor apagado
                                    // o reinicio), se marca como ejecutada
                                    // sin correr para no repetir tareas
                                    // con horario unico.
                                    // =====================================
                                    boolean missed = now.isAfter(target.plusSeconds(3));

                                    if (missed && plugin.getConfig()
                                            .getBoolean("scheduler.skip-missed-once", true)) {

                                        setExecuted(key);

                                        plugin.getLogger().info(
                                                "[Scheduler] ONCE omitida (fuera de tiempo/restart): "
                                                        + key
                                        );

                                    } else {

                                        executeActions(path + ".actions");

                                        setExecuted(key);

                                        plugin.getLogger().info(
                                                "[Scheduler] Ejecutado ONCE: " + key
                                        );
                                    }
                                }
                            }

// =================================================
// DAILY
// =================================================
                            case "DAILY" -> {

                                String timeString =
                                        plugin.getConfig().getString(path + ".time");

                                if (timeString == null) {
                                    break;
                                }

                                LocalTime time = LocalTime.parse(timeString);

                                String lastDay = getLastRunDay(key);

                                boolean ranToday =
                                        lastDay.equals(now.toLocalDate().toString());

                                if (!ranToday
                                        && now.getHour() == time.getHour()
                                        && now.getMinute() == time.getMinute()
                                        && now.getSecond() < 3) {

                                    executeActions(path + ".actions");

                                    setLastRunDay(key,
                                            now.toLocalDate().toString());

                                    plugin.getLogger().info(
                                            "[Scheduler] Ejecutado DAILY: " + key
                                    );
                                }
                            }

                            // =================================================
                            // WEEKLY
                            // =================================================
                            case "WEEKLY" -> {

                                String dayString =
                                        plugin.getConfig().getString(path + ".day");

                                String timeString =
                                        plugin.getConfig().getString(path + ".time");

                                if (dayString == null || timeString == null) {
                                    break;
                                }

                                DayOfWeek day = DayOfWeek.valueOf(
                                        dayString.toUpperCase()
                                );

                                LocalTime time = LocalTime.parse(timeString);

                                String lastDay = getLastRunDay(key);

                                boolean ranToday =
                                        lastDay.equals(now.toLocalDate().toString());

                                if (now.getDayOfWeek() == day
                                        && !ranToday
                                        && now.getHour() == time.getHour()
                                        && now.getMinute() == time.getMinute()
                                        && now.getSecond() < 3) {

                                    executeActions(path + ".actions");

                                    setLastRunDay(key,
                                            now.toLocalDate().toString());

                                    plugin.getLogger().info(
                                            "[Scheduler] Ejecutado WEEKLY: " + key
                                    );
                                }
                            }

                        // =================================================
                        // INTERVAL
                        // =================================================
                            case "INTERVAL" -> {

                                String every =
                                        plugin.getConfig().getString(path + ".every");

                                boolean runOnStart =
                                        plugin.getConfig().getBoolean(
                                                path + ".run-on-start",
                                                false
                                        );

                                if (every == null) {
                                    break;
                                }

                                long seconds = parseTimeToSeconds(every);

                                long last = getLastRun(key);

                                long nowSec =
                                        Instant.now().getEpochSecond();


                                // 🔥 FIX IMPORTANTE
                                if (!initialized) {
                                    setLastRun(key, nowSec);
                                    initialized = true;
                                    continue;
                                }

                                // =========================================
                                // PRIMERA EJECUCIÓN
                                // =========================================
                                if (last == 0) {

                                    setLastRun(key, nowSec);

                                    if (runOnStart) {

                                        executeActions(path + ".actions");

                                        plugin.getLogger().info(
                                                "[Scheduler] Ejecutado INTERVAL (startup): " + key
                                        );
                                    }

                                    continue;
                                }

                                // =========================================
                                // LOOP NORMAL
                                // =========================================
                                if (nowSec - last >= seconds) {

                                    executeActions(path + ".actions");

                                    setLastRun(key, nowSec);

                                    plugin.getLogger().info(
                                            "[Scheduler] Ejecutado INTERVAL: " + key
                                    );
                                }
                            }

                            // =================================================
                            // MONTHLY
                            // =================================================
                            case "MONTHLY" -> {

                                int day =
                                        plugin.getConfig().getInt(path + ".day");

                                String timeString =
                                        plugin.getConfig().getString(path + ".time");

                                if (timeString == null) {
                                    break;
                                }

                                LocalTime time = LocalTime.parse(timeString);

                                String lastDay = getLastRunDay(key);

                                boolean ranToday =
                                        lastDay.equals(now.toLocalDate().toString());

                                if (now.getDayOfMonth() == day
                                        && !ranToday
                                        && now.getHour() == time.getHour()
                                        && now.getMinute() == time.getMinute()
                                        && now.getSecond() < 3) {

                                    executeActions(path + ".actions");

                                    setLastRunDay(key,
                                            now.toLocalDate().toString());

                                    plugin.getLogger().info(
                                            "[Scheduler] Ejecutado MONTHLY: " + key
                                    );
                                }
                            }

                            case "COUNTDOWN" -> {

                                String duration = plugin.getConfig().getString(path + ".duration");
                                String timeString = plugin.getConfig().getString(path + ".time");

                                if (duration == null || timeString == null) {
                                    continue;
                                }

                                LocalTime startTime = LocalTime.parse(timeString);

                                String cdKey = "countdown." + key;

                                long nowSec = System.currentTimeMillis() / 1000;
                                LocalDate today = now.toLocalDate();

                                long endTime = dataConfig.getLong(cdKey + ".end", 0);

                                // 🔥 SI NO HAY COUNTDOWN ACTIVO, SOLO CHECK START
                                boolean active = endTime > 0;

                                String lastDay = dataConfig.getString(cdKey + ".last-day", "");
                                boolean alreadyExecutedToday = lastDay.equals(today.toString());

                                boolean validSecond = now.getSecond() < 2;

                                // =================================================
                                // START
                                // =================================================
                                boolean shouldStart = false;

                                if (plugin.getConfig().contains(path + ".date")) {

                                    LocalDate date = LocalDate.parse(plugin.getConfig().getString(path + ".date"));

                                    shouldStart =
                                            now.toLocalDate().equals(date)
                                                    && now.getHour() == startTime.getHour()
                                                    && now.getMinute() == startTime.getMinute()
                                                    && validSecond
                                                    && !active;
                                }

                                else if (plugin.getConfig().contains(path + ".month")
                                        && plugin.getConfig().contains(path + ".day")) {

                                    int month = plugin.getConfig().getInt(path + ".month");
                                    int dayOfMonth = plugin.getConfig().getInt(path + ".day");

                                    shouldStart =
                                            now.getMonthValue() == month
                                                    && now.getDayOfMonth() == dayOfMonth
                                                    && now.getHour() == startTime.getHour()
                                                    && now.getMinute() == startTime.getMinute()
                                                    && validSecond
                                                    && !alreadyExecutedToday
                                                    && !active;
                                }

                                else if (plugin.getConfig().contains(path + ".day")) {

                                    DayOfWeek day = DayOfWeek.valueOf(
                                            plugin.getConfig().getString(path + ".day").toUpperCase()
                                    );

                                    shouldStart =
                                            now.getDayOfWeek() == day
                                                    && now.getHour() == startTime.getHour()
                                                    && now.getMinute() == startTime.getMinute()
                                                    && validSecond
                                                    && !alreadyExecutedToday
                                                    && !active;
                                }

                                else {

                                    shouldStart =
                                            !alreadyExecutedToday
                                                    && !active
                                                    && now.getHour() == startTime.getHour()
                                                    && now.getMinute() == startTime.getMinute()
                                                    && validSecond;
                                }

                                if (shouldStart) {

                                    long seconds = parseTimeToSeconds(duration);
                                    long end = nowSec + seconds;

                                    dataConfig.set(cdKey + ".end", end);
                                    dataConfig.set(cdKey + ".last-announce", -1);
                                    dataConfig.set(cdKey + ".last-day", today.toString());

                                    saveData();

                                    // 🔥 IMPORTANTE
                                    endTime = end;

                                    plugin.getLogger().info("[Scheduler] Countdown iniciado: " + key);

                                    executeActions(path + ".start-actions");
                                }

                                // =================================================
                                // RUN (IMPORTANTE: NO CONTINUE GLOBAL)
                                // =================================================
                                if (endTime <= 0) {
                                    break; // 🔥 en switch es mejor break, no continue
                                }

                                long remaining = endTime - nowSec;

                                // =================================================
                                // END ACTIONS (FIX CLAVE)
                                // =================================================
                                if (remaining <= 0) {

                                    plugin.getLogger().info("[Scheduler] Countdown finalizado: " + key);

                                    executeActions(path + ".end-actions");

                                    dataConfig.set(cdKey + ".end", null);
                                    dataConfig.set(cdKey + ".last-announce", null);

                                    saveData();
                                    break;
                                }

                                // =================================================
                                // ANNOUNCE (SIN SPAM 30,29,28...)
                                // =================================================

                                String announcePath = cdKey + ".last-announce";
                                long lastAnnounce = dataConfig.getLong(announcePath, -1);

                                List<Long> milestones = getAnnounceMilestones(key, parseTimeToSeconds(duration));

                                for (long m : milestones) {

                                    boolean crossed =
                                            remaining <= m
                                                    && remaining >= (m - 2);

                                    if (crossed && lastAnnounce != m) {

                                        executeActions(path + ".announce-actions");

                                        dataConfig.set(announcePath, m);
                                        saveData();

                                        break;
                                    }
                                }
                            }
                        }

                    } catch (Exception e) {

                        plugin.getLogger().warning(
                                "Error en scheduler: " + key
                        );

                        e.printStackTrace();
                    }
                }
            }
        }.runTaskTimer(plugin, 20L, 20L);
    }

    private List<Long> getAnnounceMilestones(String key, long durationSeconds) {

        return countdownAnnounceCache.computeIfAbsent(key, k -> {

            String path =
                    "scheduler.tasks." + key + ".announce-at";

            List<String> values =
                    plugin.getConfig().getStringList(path);

            Set<Long> milestones = new HashSet<>();

            for (String value : values) {

                long seconds = parseTimeToSeconds(value);

                // válido y evita instant announce
                if (seconds > 0 && seconds < durationSeconds) {
                    milestones.add(seconds);
                }
            }

            List<Long> result = new ArrayList<>(milestones);

            result.sort(Comparator.reverseOrder());

            return result;
        });
    }

// =========================================================
// ACTIONS SYSTEM
// =========================================================

    private boolean isGlobalAction(String action) {

        return action.startsWith("[DISCORD]")
                || action.startsWith("[CONSOLE]")
                || action.startsWith("[BROADCAST]")
                || action.startsWith("[VELOCITY]")
                || action.startsWith("[BOSSBAR]");
    }

    private void executeActions(String path) {

        List<String> actions;

        if (plugin.getConfig().isString(path)) {
            actions = List.of(plugin.getConfig().getString(path));
        } else {
            actions = plugin.getConfig().getStringList(path);
        }

        if (actions == null || actions.isEmpty()) {
            return;
        }

        for (String action : actions) {

            if (action == null || action.isEmpty()) {
                continue;
            }

            // =================================================
            // GLOBAL ACTIONS
            // =================================================
            if (isGlobalAction(action)) {

                ActionContext globalContext =
                        new ActionContext(plugin, null, null);

                ActionExecutor.execute(
                        globalContext,
                        List.of(action)
                );

                continue;
            }

            // =================================================
            // PLAYER ACTIONS
            // =================================================
            for (Player player : Bukkit.getOnlinePlayers()) {

                ActionContext context =
                        new ActionContext(plugin, player, player);

                ActionExecutor.execute(
                        context,
                        List.of(action)
                );
            }
        }
    }

    public boolean runTaskNow(String key) {

        String path = "scheduler.tasks." + key;

        if (!plugin.getConfig().isConfigurationSection(path)) {
            return false;
        }

        String type = plugin.getConfig().getString(path + ".type");

        if (type == null) {
            return false;
        }

        try {

            switch (type.toUpperCase()) {

                // =================================================
                // COUNTDOWN
                // =================================================
                case "COUNTDOWN" -> {

                    String duration =
                            plugin.getConfig().getString(path + ".duration");

                    if (duration == null || duration.isEmpty()) {
                        return false;
                    }

                    long seconds =
                            parseTimeToSeconds(duration);

                    long nowSec =
                            System.currentTimeMillis() / 1000;

                    long end =
                            nowSec + seconds;

                    String cdKey =
                            "countdown." + key;

                    // =================================================
                    // GUARDAR COUNTDOWN
                    // =================================================
                    dataConfig.set(cdKey + ".end", end);
                    dataConfig.set(cdKey + ".last-announce", -1);
                    dataConfig.set(
                            cdKey + ".last-day",
                            LocalDate.now(zone).toString()
                    );

                    saveData();

                    // =================================================
                    // START ACTIONS
                    // =================================================
                    executeActions(path + ".start-actions");

                    plugin.getLogger().info(
                            "[Scheduler] Ejecutado manual COUNTDOWN: "
                                    + key
                                    + " (" + duration + ")"
                    );
                }

                // =================================================
                // NORMAL TASKS
                // =================================================
                case "ONCE",
                     "DAILY",
                     "WEEKLY",
                     "MONTHLY",
                     "INTERVAL" -> {

                    executeActions(path + ".actions");

                    plugin.getLogger().info(
                            "[Scheduler] Ejecutado manual: " + key
                    );
                }

                default -> {
                    return false;
                }
            }

            return true;

        } catch (Exception e) {

            e.printStackTrace();
            return false;
        }
    }
    public boolean stopTask(String key) {

        String path = "scheduler.tasks." + key;

        if (!plugin.getConfig().isConfigurationSection(path)) {
            return false;
        }

        String type = plugin.getConfig().getString(path + ".type");

        if (type == null) {
            return false;
        }

        try {

            switch (type.toUpperCase()) {

                // =================================================
                // COUNTDOWN
                // =================================================
                case "COUNTDOWN" -> {

                    String cdKey = "countdown." + key;

                    dataConfig.set(cdKey + ".end", null);
                    dataConfig.set(cdKey + ".last-announce", null);
                    dataConfig.set(cdKey + ".last-day", null);

                    countdownAnnounceCache.remove(key);
                    // 🔥 detener bossbars activas
                    BossBarAction.stopAll();
                    saveData();

                    plugin.getLogger().info(
                            "[Scheduler] Countdown detenido: " + key
                    );
                }

                // =================================================
                // INTERVAL
                // =================================================
                case "INTERVAL" -> {

                    dataConfig.set("interval." + key, null);

                    saveData();

                    plugin.getLogger().info(
                            "[Scheduler] Interval detenido: " + key
                    );
                }

                // =================================================
                // ONCE
                // =================================================
                case "ONCE" -> {

                    dataConfig.set("executed." + key, true);

                    saveData();



                    plugin.getLogger().info(
                            "[Scheduler] ONCE marcado como ejecutado: " + key
                    );
                }

                default -> {

                    plugin.getLogger().info(
                            "[Scheduler] Stop manual ignorado para: " + key
                    );
                }
            }

            return true;

        } catch (Exception e) {

            e.printStackTrace();
            return false;
        }
    }


    // =========================================================
    // DATA STORAGE
    // =========================================================

    private long getLastRun(String key) {
        return dataConfig.getLong("interval." + key, 0);
    }

    private void setLastRun(String key, long time) {
        dataConfig.set("interval." + key, time);
        saveData();
    }

    private String getLastRunDay(String key) {
        return dataConfig.getString("lastrun." + key, "");
    }

    private boolean isExecuted(String key) {
        return dataConfig.getBoolean("executed." + key, false);
    }

    private void setExecuted(String key) {
        dataConfig.set("executed." + key, true);
        saveData();
    }

    private void setLastRunDay(String key, String day) {
        dataConfig.set("lastrun." + key, day);
        saveData();
    }

    public void resetTask(String key) {
        String cdKey = "countdown." + key;

        dataConfig.set("executed." + key, false);
        dataConfig.set("interval." + key, null);
        dataConfig.set("lastrun." + key, null);

        dataConfig.set(cdKey + ".end", null);
        dataConfig.set(cdKey + ".last-announce", null);
        dataConfig.set(cdKey + ".last-day", null);

        countdownAnnounceCache.remove(key);

        saveData();

        plugin.getLogger().info("[Scheduler] Task reseteada completamente: " + key);
    }

    private void saveData() {

        try {
            dataConfig.save(dataFile);

        } catch (IOException e) {

            plugin.getLogger().warning(
                    "No se pudo guardar scheduler_data.yml"
            );
        }
    }

    // =========================================================
    // UTIL
    // =========================================================

    private String formatTime(long seconds) {

        if (seconds <= 0) return "0s";

        long m = seconds / 60;
        long s = seconds % 60;

        if (m > 0) {
            return m + "m " + s + "s";
        }

        return s + "s";
    }


    public String getCountdownFormatted(String key) {

        String cdKey = "countdown." + key;

        if (!dataConfig.contains(cdKey + ".end")) {
            return "0s";
        }

        long end = dataConfig.getLong(cdKey + ".end");

        long now = System.currentTimeMillis() / 1000;

        long remaining = end - now;

        if (remaining <= 0) return "0s";

        return formatTime(remaining);
    }


    public void stop() {

        if (task != null) {
            task.cancel();
            task = null;
        }

        // limpiar estado runtime
        lastExecution = null;
        initialized = false;

        countdownAnnounceCache.clear();


        // 🔥 IMPORTANTE: guardar estado final en disco
        saveData();

        plugin.getLogger().info("[Scheduler] detenido correctamente");
    }

    public void reload() {

        stop();

        loadDataFile();

        // limpiar estado persistente en memoria
        countdownAnnounceCache.clear();

        lastExecution = null;
        initialized = false;

        start();

        plugin.getLogger().info("[Scheduler] Reload completo");
    }

    // =========================================================
    // ADMIN: CRUD TASKS
    // =========================================================

    public void createTask(String key, String type) {
        String path = "scheduler.tasks." + key;
        plugin.getConfig().set(path + ".enabled", false);
        plugin.getConfig().set(path + ".type", type.toUpperCase());

        switch (type.toUpperCase()) {
            case "ONCE" -> {
                plugin.getConfig().set(path + ".date", "2026-01-01");
                plugin.getConfig().set(path + ".time", "00:00:00");
                plugin.getConfig().set(path + ".actions", List.of("[BROADCAST] &aTarea ONCE ejecutada"));
            }
            case "DAILY" -> {
                plugin.getConfig().set(path + ".time", "00:00:00");
                plugin.getConfig().set(path + ".actions", List.of("[BROADCAST] &aTarea DAILY ejecutada"));
            }
            case "WEEKLY" -> {
                plugin.getConfig().set(path + ".day", "MONDAY");
                plugin.getConfig().set(path + ".time", "00:00:00");
                plugin.getConfig().set(path + ".actions", List.of("[BROADCAST] &aTarea WEEKLY ejecutada"));
            }
            case "MONTHLY" -> {
                plugin.getConfig().set(path + ".day", 1);
                plugin.getConfig().set(path + ".time", "00:00:00");
                plugin.getConfig().set(path + ".actions", List.of("[BROADCAST] &aTarea MONTHLY ejecutada"));
            }
            case "INTERVAL" -> {
                plugin.getConfig().set(path + ".every", "30m");
                plugin.getConfig().set(path + ".run-on-start", false);
                plugin.getConfig().set(path + ".actions", List.of("[BROADCAST] &aTarea INTERVAL ejecutada"));
            }
            case "COUNTDOWN" -> {
                plugin.getConfig().set(path + ".duration", "1h");
                plugin.getConfig().set(path + ".time", "00:00:00");
                plugin.getConfig().set(path + ".announce-at", List.of("4m", "3m", "2m", "1m"));
                plugin.getConfig().set(path + ".start-actions", List.of("[BROADCAST] &aCountdown iniciado"));
                plugin.getConfig().set(path + ".announce-actions", List.of("[BROADCAST] &eTiempo restante: %qsutils_countdown_" + key + "%"));
                plugin.getConfig().set(path + ".end-actions", List.of("[BROADCAST] &cCountdown finalizado"));
            }
        }

        plugin.saveConfig();
    }

    public void deleteTask(String key) {
        plugin.getConfig().set("scheduler.tasks." + key, null);
        plugin.saveConfig();
        resetTask(key);
    }

    public void toggleTaskEnabled(String key) {
        String path = "scheduler.tasks." + key + ".enabled";
        boolean current = plugin.getConfig().getBoolean(path, false);
        plugin.getConfig().set(path, !current);
        plugin.saveConfig();
    }

    public void setTaskType(String key, String type) {
        String path = "scheduler.tasks." + key;
        if (!plugin.getConfig().isConfigurationSection(path)) return;

        // Limpiar campos especificos del tipo anterior
        plugin.getConfig().set(path + ".date", null);
        plugin.getConfig().set(path + ".time", null);
        plugin.getConfig().set(path + ".day", null);
        plugin.getConfig().set(path + ".month", null);
        plugin.getConfig().set(path + ".duration", null);
        plugin.getConfig().set(path + ".every", null);
        plugin.getConfig().set(path + ".run-on-start", null);
        plugin.getConfig().set(path + ".announce-at", null);
        plugin.getConfig().set(path + ".start-actions", null);
        plugin.getConfig().set(path + ".announce-actions", null);
        plugin.getConfig().set(path + ".end-actions", null);
        plugin.getConfig().set(path + ".actions", null);

        resetTask(key);

        plugin.getConfig().set(path + ".type", type.toUpperCase());
        boolean wasEnabled = plugin.getConfig().getBoolean(path + ".enabled", false);

        switch (type.toUpperCase()) {
            case "ONCE" -> {
                plugin.getConfig().set(path + ".date", "2026-01-01");
                plugin.getConfig().set(path + ".time", "00:00:00");
                plugin.getConfig().set(path + ".actions", List.of("[BROADCAST] &aTarea ONCE ejecutada"));
            }
            case "DAILY" -> {
                plugin.getConfig().set(path + ".time", "00:00:00");
                plugin.getConfig().set(path + ".actions", List.of("[BROADCAST] &aTarea DAILY ejecutada"));
            }
            case "WEEKLY" -> {
                plugin.getConfig().set(path + ".day", "MONDAY");
                plugin.getConfig().set(path + ".time", "00:00:00");
                plugin.getConfig().set(path + ".actions", List.of("[BROADCAST] &aTarea WEEKLY ejecutada"));
            }
            case "MONTHLY" -> {
                plugin.getConfig().set(path + ".day", 1);
                plugin.getConfig().set(path + ".time", "00:00:00");
                plugin.getConfig().set(path + ".actions", List.of("[BROADCAST] &aTarea MONTHLY ejecutada"));
            }
            case "INTERVAL" -> {
                plugin.getConfig().set(path + ".every", "30m");
                plugin.getConfig().set(path + ".run-on-start", false);
                plugin.getConfig().set(path + ".actions", List.of("[BROADCAST] &aTarea INTERVAL ejecutada"));
            }
            case "COUNTDOWN" -> {
                plugin.getConfig().set(path + ".duration", "1h");
                plugin.getConfig().set(path + ".time", "00:00:00");
                plugin.getConfig().set(path + ".announce-at", List.of("4m", "3m", "2m", "1m"));
                plugin.getConfig().set(path + ".start-actions", List.of("[BROADCAST] &aCountdown iniciado"));
                plugin.getConfig().set(path + ".announce-actions", List.of("[BROADCAST] &eTiempo restante: %qsutils_countdown_" + key + "%"));
                plugin.getConfig().set(path + ".end-actions", List.of("[BROADCAST] &cCountdown finalizado"));
            }
        }

        plugin.getConfig().set(path + ".enabled", wasEnabled);
        plugin.saveConfig();
    }

    public void removeAnnounceAt(String key, int index) {
        String path = "scheduler.tasks." + key + ".announce-at";
        List<String> list = new ArrayList<>(plugin.getConfig().getStringList(path));
        if (index >= 0 && index < list.size()) {
            list.remove(index);
            plugin.getConfig().set(path, list);
            plugin.saveConfig();
        }
    }

    public boolean setTaskField(String key, String field, String value) {
        String path = "scheduler.tasks." + key + "." + field;
        String type = plugin.getConfig().getString("scheduler.tasks." + key + ".type", "");

        try {
            switch (field) {
                case "time" -> {
                    String normalized = normalizeTime(value);
                    if (normalized == null) return false;
                    plugin.getConfig().set(path, normalized);
                }
                case "date" -> {
                    if (!value.matches("\\d{4}-\\d{2}-\\d{2}")) return false;
                    try {
                        LocalDate.parse(value.trim());
                    } catch (Exception e) {
                        return false;
                    }
                    plugin.getConfig().set(path, value.trim());
                }
                case "day" -> {
                    if (type.equalsIgnoreCase("MONTHLY")) {
                        try {
                            int dayInt = Integer.parseInt(value);
                            if (dayInt < 1 || dayInt > 31) return false;
                            plugin.getConfig().set(path, dayInt);
                        } catch (NumberFormatException e) {
                            return false;
                        }
                    } else {
                        String d = value.trim().toUpperCase();
                        if (!List.of("MONDAY", "TUESDAY", "WEDNESDAY", "THURSDAY", "FRIDAY", "SATURDAY", "SUNDAY").contains(d)) {
                            return false;
                        }
                        plugin.getConfig().set(path, d);
                    }
                }
                case "duration", "every" -> {
                    if (parseTimeToSeconds(value) <= 0) return false;
                    plugin.getConfig().set(path, value.trim());
                }
                case "run-on-start" -> {
                    String v = value.toLowerCase();
                    if (!v.equals("true") && !v.equals("false")) return false;
                    plugin.getConfig().set(path, Boolean.parseBoolean(v));
                }
                case "month" -> {
                    try {
                        int month = Integer.parseInt(value);
                        if (month < 1 || month > 12) return false;
                        plugin.getConfig().set(path, month);
                    } catch (NumberFormatException e) {
                        return false;
                    }
                }
                default -> plugin.getConfig().set(path, value);
            }
        } catch (Exception e) {
            return false;
        }

        plugin.saveConfig();
        return true;
    }

    public String normalizeTime(String input) {
        if (input == null) return null;
        String t = input.trim();
        if (t.isEmpty()) return null;

        if (t.matches("\\d{2}:\\d{2}:\\d{2}")) {
            return parseValidatedTime(t);
        }
        if (t.matches("\\d{1,2}:\\d{1,2}")) {
            return parseValidatedTime(t + ":00");
        }
        return null;
    }

    private String parseValidatedTime(String hms) {
        try {
            LocalTime.parse(hms);
        } catch (Exception e) {
            return null;
        }
        return hms;
    }

    public void addAction(String key, String actionType, String action) {
        String path = "scheduler.tasks." + key + "." + actionType;
        List<String> actions = new ArrayList<>(plugin.getConfig().getStringList(path));
        actions.add(action);
        plugin.getConfig().set(path, actions);
        plugin.saveConfig();
    }

    public void removeAction(String key, String actionType, int index) {
        String path = "scheduler.tasks." + key + "." + actionType;
        List<String> actions = new ArrayList<>(plugin.getConfig().getStringList(path));
        if (index >= 0 && index < actions.size()) {
            actions.remove(index);
            plugin.getConfig().set(path, actions);
            plugin.saveConfig();
        }
    }

    public void addAnnounceAt(String key, String value) {
        String path = "scheduler.tasks." + key + ".announce-at";
        List<String> list = new ArrayList<>(plugin.getConfig().getStringList(path));
        list.add(value);
        plugin.getConfig().set(path, list);
        plugin.saveConfig();
    }
    // =========================================================
    // TIME PARSER
    // =========================================================

    public long parseTimeToSeconds(String input) {

        if (input == null || input.isEmpty()) {
            return 60;
        }

        input = input.trim().toLowerCase();

        try {

            if (input.endsWith("s")) {
                return Long.parseLong(input.replace("s", ""));
            }

            if (input.endsWith("m")) {
                return Long.parseLong(input.replace("m", "")) * 60;
            }

            if (input.endsWith("h")) {
                return Long.parseLong(input.replace("h", "")) * 3600;
            }

            if (input.endsWith("d")) {
                return Long.parseLong(input.replace("d", "")) * 86400;
            }

            return Long.parseLong(input);

        } catch (Exception e) {

            plugin.getLogger().warning(
                    "Formato inválido: " + input
            );

            return 60;
        }
    }

}