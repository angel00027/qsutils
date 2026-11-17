package org.qs.qsutils.command;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import net.kyori.adventure.text.event.ClickEvent;
import org.bukkit.Bukkit;
import org.bukkit.command.*;
import org.bukkit.entity.Player;
import org.qs.qsutils.Qsutils;
import org.qs.qsutils.discord.DiscordWebhook;
import org.qs.qsutils.streamer.StreamerData;
import org.qs.qsutils.util.ColorUtil2;
import org.qs.qsutils.util.MessageManager;

import java.util.*;

public class LiveCommand implements CommandExecutor, TabCompleter {

    private final Qsutils plugin;
    private final MessageManager messages;
    private final Map<UUID, Long> cooldowns;

    private long cachedCooldown;
    private long lastReload = 0;

    public LiveCommand(Qsutils plugin) {
        this.plugin = plugin;
        this.messages = plugin.getMessageManager();
        this.cooldowns = plugin.getLiveCooldownMap();
        reloadCooldown();
    }

    private void reloadCooldown() {
        this.cachedCooldown = parseTime(
                plugin.getConfig().getString("live.cooldown", "30s")
        );
        this.lastReload = System.currentTimeMillis();
    }

    private long getCooldownTime() {
        if (System.currentTimeMillis() - lastReload > 10_000) {
            reloadCooldown();
        }
        return cachedCooldown;
    }

    private String clean(String s) {
        return (s == null || s.isBlank()) ? null : s;
    }

    private String apply(String text, StreamerData data, String owner) {
        if (text == null) return "";

        return text
                .replace("%owner%", owner)
                .replace("%user%", data.user())
                .replace("%platform%", data.platform())
                .replace("%url%", data.url())
                .replace("%image%", data.image() == null ? "" : data.image());
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {

        if (!(sender instanceof Player player)) {
            sender.sendMessage("Solo jugadores.");
            return true;
        }

        if (!player.hasPermission("qsutils.live")) {
            player.sendMessage("§cNo tienes permiso.");
            return true;
        }

        UUID uuid = player.getUniqueId();
        long now = System.currentTimeMillis();

        long last = cooldowns.getOrDefault(uuid, 0L);
        long cooldownTime = getCooldownTime();

        if (now - last < cooldownTime) {
            long left = (cooldownTime - (now - last)) / 1000;
            player.sendMessage("§cEspera " + left + "s para usar /live");
            return true;
        }

        if (args.length < 1) {
            player.sendMessage(messages.get("live-usage"));
            return true;
        }

        String platform = args[0];
        String owner = player.getName();

        StreamerData data = plugin.getStreamerManager()
                .getStreamer(owner, platform);

        if (data == null) {
            player.sendMessage(messages.get("no-stream"));
            return true;
        }

        cooldowns.put(uuid, now);

        // ================================
        // MINECRAFT BROADCAST
        // ================================
        String raw = apply(messages.getRaw("messages.live-broadcast"), data, owner);

        Component msg = ColorUtil2.parse(raw)
                .clickEvent(ClickEvent.openUrl(data.url()));

        Bukkit.getOnlinePlayers().forEach(p -> p.sendMessage(msg));

        // ================================
        // DISCORD EMBED
        // ================================
        String base = "discord.broadcasts.live";

        if (!plugin.getConfig().isConfigurationSection(base)) return true;

        String webhook = plugin.getConfig().getString(base + ".webhook");
        if (webhook == null || webhook.isBlank()) {
            webhook = plugin.getConfig().getString("discord.webhook");
        }
        if (webhook == null || webhook.isBlank()) return true;

        // TITLE
        String title = apply(
                plugin.getConfig().getString(base + ".embed.title", ""),
                data,
                owner
        );

        // DESCRIPTION
        List<String> descList = plugin.getConfig().getStringList(base + ".embed.description");

        StringBuilder desc = new StringBuilder();
        for (String line : descList) {
            desc.append(apply(line, data, owner)).append("\n");
        }

        int color = plugin.getConfig().getInt(base + ".embed.color", 16711680);

        String footer = clean(plugin.getConfig().getString(base + ".embed.footer"));
        String author = clean(plugin.getConfig().getString(base + ".embed.author"));

        // ================================
        // SOLO THUMBNAIL (FIX FINAL)
        // ================================
        String thumbnailRaw = plugin.getConfig().getString(base + ".embed.thumbnail");

        String thumbnail = apply(thumbnailRaw, data, owner);

        // FIX %image% literal
        if ("%image%".equalsIgnoreCase(thumbnailRaw)) {
            thumbnail = data.image();
        }

        thumbnail = clean(thumbnail);

        // DISCORD SAFE
        if (thumbnail != null && thumbnail.isBlank()) {
            thumbnail = null;
        }

        String titleText = PlainTextComponentSerializer.plainText()
                .serialize(ColorUtil2.parse(title));

        String descText = PlainTextComponentSerializer.plainText()
                .serialize(ColorUtil2.parse(desc.toString()));

        new DiscordWebhook(webhook).sendEmbed(
                titleText,
                descText,
                color,
                footer,
                null,        // ❌ image eliminado completamente
                thumbnail,
                author
        );

        return true;
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {

        if (!(sender instanceof Player player)) return Collections.emptyList();
        if (args.length != 1) return Collections.emptyList();

        String input = args[0].toLowerCase();
        List<String> result = new ArrayList<>();

        for (StreamerData data : plugin.getStreamerManager().getStreamersByOwner(player.getName())) {
            if (data.platform().toLowerCase().startsWith(input)) {
                result.add(data.platform());
            }
        }

        return result;
    }

    private long parseTime(String input) {
        if (input == null) return 30000;

        input = input.toLowerCase();
        long multiplier;

        if (input.endsWith("s")) multiplier = 1000;
        else if (input.endsWith("m")) multiplier = 60000;
        else if (input.endsWith("h")) multiplier = 3600000;
        else return 30000;

        long value;
        try {
            value = Long.parseLong(input.replaceAll("[^0-9]", ""));
        } catch (Exception e) {
            return 30000;
        }

        return value * multiplier;
    }
}