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
import org.qs.qsutils.discord.DiscordWebhook;

import java.io.File;
import java.io.IOException;
import java.time.*;
import java.util.List;

public class SchedulerManager {

    private final Qsutils plugin;
    private final ZoneId zone;

    private BukkitTask task;
    private LocalDateTime lastExecution = null;

    private File dataFile;
    private FileConfiguration dataConfig;

    public SchedulerManager(Qsutils plugin) {
        this.plugin = plugin;
        this.zone = ZoneId.of(plugin.getConfig().getString("scheduler.timezone", "UTC"));

        loadDataFile();
        start();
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

        task = new BukkitRunnable() {
            @Override
            public void run() {

                LocalDateTime now = LocalDateTime.now(zone).withNano(0);

                if (now.equals(lastExecution)) return;
                lastExecution = now;

                ConfigurationSection section = plugin.getConfig().getConfigurationSection("scheduler.tasks");
                if (section == null) return;

                for (String key : section.getKeys(false)) {

                    String path = "scheduler.tasks." + key;
                    boolean enabled = plugin.getConfig().getBoolean(path + ".enabled", false);
                    if (!enabled) continue;

                    String type = plugin.getConfig().getString(path + ".type");
                    String broadcast = plugin.getConfig().getString(path + ".broadcast");
                    var commands = plugin.getConfig().getStringList(path + ".commands");

                    if (type == null) continue;

                    try {

                        switch (type.toUpperCase()) {

                            // =================================================
                            // ONCE
                            // =================================================
                            case "ONCE" -> {
                                LocalDate date = LocalDate.parse(plugin.getConfig().getString(path + ".date"));
                                LocalTime time = LocalTime.parse(plugin.getConfig().getString(path + ".time"));

                                LocalDateTime target = LocalDateTime.of(date, time);

                                if (!isExecuted(key) && now.isAfter(target)) {

                                    if (broadcast != null) runBroadcast(broadcast);
                                    runCommands(commands);

                                    setExecuted(key);
                                    plugin.getLogger().info("[Scheduler] Ejecutado ONCE: " + key);
                                }
                            }

                            // =================================================
                            // DAILY
                            // =================================================
                            case "DAILY" -> {
                                LocalTime time = LocalTime.parse(plugin.getConfig().getString(path + ".time"));

                                if (now.getHour() == time.getHour()
                                        && now.getMinute() == time.getMinute()
                                        && now.getSecond() == 0) {

                                    if (broadcast != null) runBroadcast(broadcast);
                                    runCommands(commands);

                                    plugin.getLogger().info("[Scheduler] Ejecutado DAILY: " + key);
                                }
                            }

                            // =================================================
                            // WEEKLY
                            // =================================================
                            case "WEEKLY" -> {
                                DayOfWeek day = DayOfWeek.valueOf(
                                        plugin.getConfig().getString(path + ".day").toUpperCase()
                                );

                                LocalTime time = LocalTime.parse(plugin.getConfig().getString(path + ".time"));

                                if (now.getDayOfWeek() == day
                                        && now.getHour() == time.getHour()
                                        && now.getMinute() == time.getMinute()
                                        && now.getSecond() == 0) {

                                    if (broadcast != null) runBroadcast(broadcast);
                                    runCommands(commands);

                                    plugin.getLogger().info("[Scheduler] Ejecutado WEEKLY: " + key);
                                }
                            }

                            // =================================================
                            // INTERVAL
                            // =================================================
                            case "INTERVAL" -> {

                                String every = plugin.getConfig().getString(path + ".every");
                                boolean runOnStart = plugin.getConfig().getBoolean(path + ".run-on-start", false);

                                if (every == null) break;

                                long seconds = parseTimeToSeconds(every);

                                long last = getLastRun(key);
                                long nowSec = Instant.now().getEpochSecond();

                                // =========================================
                                // 🔥 PRIMERA EJECUCIÓN CONTROLADA
                                // =========================================
                                if (last == 0) {

                                    setLastRun(key, nowSec);

                                    if (runOnStart) {
                                        if (broadcast != null) runBroadcast(broadcast);
                                        runCommands(commands);
                                    }

                                    continue;
                                }

                                // =========================================
                                // 🔁 LOOP NORMAL
                                // =========================================
                                if (nowSec - last >= seconds) {

                                    if (broadcast != null) runBroadcast(broadcast);
                                    runCommands(commands);

                                    setLastRun(key, nowSec);
                                }
                            }

                            // =================================================
                            // MONTHLY
                            // =================================================
                            case "MONTHLY" -> {
                                int day = plugin.getConfig().getInt(path + ".day");
                                LocalTime time = LocalTime.parse(plugin.getConfig().getString(path + ".time"));

                                if (now.getDayOfMonth() == day
                                        && now.getHour() == time.getHour()
                                        && now.getMinute() == time.getMinute()
                                        && now.getSecond() == 0) {

                                    if (broadcast != null) runBroadcast(broadcast);
                                    runCommands(commands);

                                    plugin.getLogger().info("[Scheduler] Ejecutado MONTHLY: " + key);
                                }
                            }

                            case "COUNTDOWN" -> {

                                String time = plugin.getConfig().getString(path + ".time");
                                String duration = plugin.getConfig().getString(path + ".duration");

                                if (time == null || duration == null) continue;

                                LocalTime startTime = LocalTime.parse(time);

                                String cdKey = "countdown." + key;

                                long nowSec = System.currentTimeMillis() / 1000;

                                LocalDate today = now.toLocalDate();

                                // =================================================
                                // YA EJECUTADO HOY
                                // =================================================
                                String lastDay = dataConfig.getString(cdKey + ".last-day", "");

                                boolean alreadyExecutedToday =
                                        lastDay.equals(today.toString());

                                boolean started = dataConfig.getBoolean(cdKey + ".started", false);

                                // =================================================
                                // START COUNTDOWN
                                // =================================================
                                if (!started
                                        && !alreadyExecutedToday
                                        && now.getHour() == startTime.getHour()
                                        && now.getMinute() == startTime.getMinute()
                                        && now.getSecond() == 0) {

                                    long seconds = parseTimeToSeconds(duration);

                                    dataConfig.set(cdKey + ".end", nowSec + seconds);
                                    dataConfig.set(cdKey + ".started", true);

                                    // 🔥 evita doble announce inicial
                                    dataConfig.set(cdKey + ".last-announce", seconds);

                                    saveData();

                                    // broadcast inicial
                                    if (broadcast != null) {
                                        runBroadcastDirect(broadcast);
                                    }

                                    plugin.getLogger().info("[Scheduler] Countdown iniciado: " + key);
                                }

                                // =================================================
                                // RUN COUNTDOWN
                                // =================================================
                                if (dataConfig.contains(cdKey + ".end")) {

                                    long end = dataConfig.getLong(cdKey + ".end");

                                    long remaining = end - nowSec;

                                    // =================================================
                                    // AUTO ANNOUNCES
                                    // =================================================
                                    String announcePath = cdKey + ".last-announce";

                                    long lastAnnounce = dataConfig.getLong(announcePath, -1);

                                    if (remaining > 0 && remaining != lastAnnounce) {

                                        boolean shouldAnnounce = false;

                                        // =================================================
                                        // GRANDES INTERVALOS
                                        // =================================================

                                        // cada 30 minutos
                                        if (remaining > 1800 && remaining % 1800 == 0) {
                                            shouldAnnounce = true;
                                        }

                                        // cada 15 minutos
                                        else if (remaining > 900 && remaining % 900 == 0) {
                                            shouldAnnounce = true;
                                        }

                                        // cada 5 minutos
                                        else if (remaining > 300 && remaining % 300 == 0) {
                                            shouldAnnounce = true;
                                        }

                                        // =================================================
                                        // FINALES IMPORTANTES
                                        // =================================================

                                        else if (remaining == 180) { // 3m
                                            shouldAnnounce = true;
                                        }

                                        else if (remaining == 60) { // 1m
                                            shouldAnnounce = true;
                                        }

                                        else if (remaining == 30) {
                                            shouldAnnounce = true;
                                        }

                                        // 🔥 SOLO 10s Y 5s
                                        else if (remaining == 10) {
                                            shouldAnnounce = true;
                                        }


                                        if (shouldAnnounce) {

                                            if (broadcast != null) {
                                                runBroadcastDirect(broadcast);
                                            }

                                            dataConfig.set(announcePath, remaining);

                                            saveData();
                                        }
                                    }

                                    // =================================================
                                    // FINALIZAR COUNTDOWN
                                    // =================================================
                                    if (remaining <= 0) {
                                        // 🔥 avisar a velocity
                                        sendRestartToVelocity(key);
                                        // ejecutar comandos al terminar
                                        runCommands(commands);

                                        // marcar ejecutado hoy
                                        dataConfig.set(cdKey + ".last-day", today.toString());

                                        // cleanup completo
                                        dataConfig.set(cdKey, null);

                                        saveData();


                                        plugin.getLogger().info("[Scheduler] Countdown ejecutado: " + key);
                                    }
                                }
                            }
                        }

                    } catch (Exception e) {
                        plugin.getLogger().warning("Error en scheduler: " + key);
                    }
                }
            }
        }.runTaskTimer(plugin, 20L, 20L);
    }


    private void sendRestartToVelocity(String serverName) {

        Player player = Bukkit.getOnlinePlayers()
                .stream()
                .findFirst()
                .orElse(null);

        if (player == null) {

            plugin.getLogger().warning(
                    "No players online to send plugin message."
            );

            return;
        }

        ByteArrayDataOutput out =
                ByteStreams.newDataOutput();

        out.writeUTF("restart");
        out.writeUTF(serverName);

        player.sendPluginMessage(
                plugin,
                "qsutils:main",
                out.toByteArray()
        );

        plugin.getLogger().info(
                "Sent restart packet for " + serverName
        );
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

    private boolean isExecuted(String key) {
        return dataConfig.getBoolean("executed." + key, false);
    }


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

    private void setExecuted(String key) {
        dataConfig.set("executed." + key, true);
        saveData();
    }

    private void saveData() {
        try {
            dataConfig.save(dataFile);
        } catch (IOException e) {
            plugin.getLogger().warning("No se pudo guardar scheduler_data.yml");
        }
    }

    // =========================================================
    // ACTIONS
    // =========================================================

    private void runBroadcast(String type) {
        Bukkit.dispatchCommand(
                Bukkit.getConsoleSender(),
                "qsutils discord broadcast " + type
        );
    }

    private void runCommands(java.util.List<String> commands) {
        if (commands == null || commands.isEmpty()) return;

        for (String cmd : commands) {
            Bukkit.dispatchCommand(Bukkit.getConsoleSender(), cmd);
        }
    }


    public void reloadData() {
        dataConfig = YamlConfiguration.loadConfiguration(dataFile);
    }

    // =========================================================
    // CONTROL
    // =========================================================

    public void stop() {
        if (task != null && !task.isCancelled()) {
            task.cancel();
        }
    }

    public void resetTask(String key) {
        dataConfig.set("executed." + key, false);
        dataConfig.set("countdown." + key, null);
        saveData();
    }

    // =========================================================
    // TIME PARSER
    // =========================================================

    private long parseTimeToSeconds(String input) {

        if (input == null || input.isEmpty()) return 60;

        input = input.trim().toLowerCase();

        try {
            if (input.endsWith("s")) return Long.parseLong(input.replace("s", ""));
            if (input.endsWith("m")) return Long.parseLong(input.replace("m", "")) * 60;
            if (input.endsWith("h")) return Long.parseLong(input.replace("h", "")) * 3600;
            if (input.endsWith("d")) return Long.parseLong(input.replace("d", "")) * 86400;

            return Long.parseLong(input);

        } catch (Exception e) {
            plugin.getLogger().warning("Formato inválido: " + input);
            return 60;
        }
    }



    private void runBroadcastDirect(String type) {

        String base = "discord.broadcasts." + type;

        String webhook = plugin.getConfig().getString(base + ".webhook");

        if (webhook == null || webhook.isEmpty()) {
            webhook = plugin.getConfig().getString("discord.webhook");
        }

        boolean mc = plugin.getConfig().getBoolean(
                base + ".send-to-minecraft",
                false
        );

        // =========================
        // MESSAGE
        // =========================
        if (plugin.getConfig().isSet(base + ".message")) {

            List<String> lines = plugin.getConfig().isList(base + ".message")
                    ? plugin.getConfig().getStringList(base + ".message")
                    : List.of(plugin.getConfig().getString(base + ".message"));

            // =========================
            // DISCORD
            // =========================
            String discordMessage = String.join("\n", lines);

            // 🔥 placeholders countdown
            discordMessage = applyCountdownPlaceholders(discordMessage);

            new DiscordWebhook(webhook).sendMessage(
                    ColorUtil2.toDiscord(discordMessage)
            );

            // =========================
            // MINECRAFT
            // =========================
            if (mc) {

                for (String line : lines) {

                    line = applyCountdownPlaceholders(line);

                    Bukkit.broadcast(
                            ColorUtil2.parse(line)
                    );
                }
            }

            return;
        }

        // =========================
        // EMBED
        // =========================
        if (plugin.getConfig().isConfigurationSection(base + ".embed")) {

            String title = plugin.getConfig().getString(
                    base + ".embed.title",
                    ""
            );

            // 🔥 placeholders countdown
            title = applyCountdownPlaceholders(title);

            List<String> desc = plugin.getConfig().getStringList(
                    base + ".embed.description"
            );

            String description = String.join("\n", desc);

            // 🔥 placeholders countdown
            description = applyCountdownPlaceholders(description);

            int color = plugin.getConfig().getInt(
                    base + ".embed.color",
                    16777215
            );

            // =========================
            // DISCORD
            // =========================
            new DiscordWebhook(webhook).sendEmbed(
                    ColorUtil2.strip(title),
                    ColorUtil2.toDiscord(description),
                    color,
                    null,
                    null,
                    null,
                    null
            );

            // =========================
            // MINECRAFT
            // =========================
            if (mc) {

                Bukkit.broadcast(
                        ColorUtil2.parse(title)
                );

                for (String line : desc) {

                    line = applyCountdownPlaceholders(line);

                    Bukkit.broadcast(
                            ColorUtil2.parse(line)
                    );
                }
            }
        }
    }

    private String applyCountdownPlaceholders(String line) {

        if (line == null) return "";

        String prefix = "%qsutils_countdown_";

        while (line.contains(prefix)) {

            int start = line.indexOf(prefix);

            int end = line.indexOf("%", start + prefix.length());

            if (start == -1 || end == -1) {
                break;
            }

            String key = line.substring(
                    start + prefix.length(),
                    end
            );

            String value = getCountdownFormatted(key);

            if (value == null) {
                value = "0s";
            }

            String placeholder = prefix + key + "%";

            line = line.replace(placeholder, value);
        }

        return line;
    }


}