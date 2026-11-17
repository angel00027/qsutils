package org.qs.qsutils.chat;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.JoinConfiguration;
import net.milkbowl.vault.chat.Chat;
import org.bukkit.Bukkit;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.plugin.RegisteredServiceProvider;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.scheduler.BukkitTask;
import org.qs.qsutils.nameplate.BedrockCheck;
import org.qs.qsutils.nameplate.HudText;

import java.io.File;
import java.io.IOException;
import java.lang.reflect.Method;
import java.util.*;

/**
 * Tablist (tablist.yml): cabecera y pie con placeholders, título animado, nombre de cada jugador
 * en la lista y orden por grupo de LuckPerms (Paper 1.21.2+).
 */
public class TabManager implements Listener {

    private final JavaPlugin plugin;
    private final Map<UUID, String> lastName = new HashMap<>();
    private final Map<UUID, Integer> lastOrder = new HashMap<>();
    private File file;
    private FileConfiguration cfg;
    private BukkitTask task;
    private boolean enabled;
    private List<String> header, footer, frames;
    private String nameFormat;
    private List<String> groups;
    private int frame;
    private Method setOrder;

    public TabManager(JavaPlugin plugin) {
        this.plugin = plugin;
        try {
            setOrder = Player.class.getMethod("setPlayerListOrder", int.class);
        } catch (NoSuchMethodException e) {
            setOrder = null;
        }
    }

    public void load() {
        file = new File(plugin.getDataFolder(), "tablist.yml");
        if (!file.exists()) plugin.saveResource("tablist.yml", false);
        cfg = YamlConfiguration.loadConfiguration(file);
        enabled = cfg.getBoolean("activado", true);
        header = cfg.getStringList("cabecera");
        footer = cfg.getStringList("pie");
        frames = cfg.getStringList("titulo-animado");
        nameFormat = cfg.getString("formato-nombre", "{rango}&f{jugador}");
        groups = new ArrayList<>();
        for (String g : cfg.getStringList("orden-grupos")) groups.add(g.toLowerCase(Locale.ROOT));
        int ticks = Math.max(2, cfg.getInt("intervalo-ticks", 20));

        if (task != null) task.cancel();
        task = null;
        lastName.clear();
        lastOrder.clear();
        if (!enabled) {
            for (Player p : Bukkit.getOnlinePlayers()) reset(p);
            return;
        }
        if (setOrder == null && !groups.isEmpty()) {
            plugin.getLogger().info("[Tablist] Este servidor no permite ordenar la tablist (necesita Paper 1.21.2+).");
        }
        task = Bukkit.getScheduler().runTaskTimer(plugin, this::tick, 5L, ticks);
    }

    public boolean isEnabled() {
        return enabled;
    }

    public void setEnabled(boolean on) {
        cfg.set("activado", on);
        try {
            cfg.save(file);
        } catch (IOException e) {
            plugin.getLogger().warning("[Tablist] No se pudo guardar tablist.yml: " + e.getMessage());
        }
        load();
    }

    public void shutdown() {
        if (task != null) task.cancel();
        task = null;
        for (Player p : Bukkit.getOnlinePlayers()) reset(p);
    }

    private void reset(Player p) {
        p.sendPlayerListHeaderAndFooter(Component.empty(), Component.empty());
        p.playerListName(null);
        order(p, 0);
    }

    private void tick() {
        frame++;
        String title = frames.isEmpty() ? "" : frames.get(frame % frames.size());
        Chat chat = chat();
        for (Player p : Bukkit.getOnlinePlayers()) update(p, title, chat);
    }

    private void update(Player p, String title, Chat chat) {
        boolean b = BedrockCheck.isBedrock(p);
        p.sendPlayerListHeaderAndFooter(join(header, p, b, title), join(footer, p, b, title));

        String name = HudText.resolve(nameFormat, p);
        if (!name.equals(lastName.get(p.getUniqueId()))) {
            lastName.put(p.getUniqueId(), name);
            p.playerListName(HudText.parseResolved(name, false));
        }

        if (setOrder != null && !groups.isEmpty()) {
            int o = 0;
            if (chat != null) {
                try {
                    String g = chat.getPrimaryGroup(p);
                    int i = g == null ? -1 : groups.indexOf(g.toLowerCase(Locale.ROOT));
                    if (i >= 0) o = groups.size() - i;
                } catch (Throwable ignored) {
                }
            }
            Integer last = lastOrder.get(p.getUniqueId());
            if (last == null || last != o) {
                lastOrder.put(p.getUniqueId(), o);
                order(p, o);
            }
        }
    }

    private void order(Player p, int o) {
        if (setOrder == null) return;
        try {
            setOrder.invoke(p, o);
        } catch (Throwable ignored) {
        }
    }

    private static Component join(List<String> lines, Player p, boolean b, String title) {
        if (lines.isEmpty()) return Component.empty();
        List<Component> out = new ArrayList<>(lines.size());
        for (String l : lines) out.add(HudText.parse(l.replace("{titulo}", title), p, b));
        return Component.join(JoinConfiguration.newlines(), out);
    }

    private static Chat chat() {
        RegisteredServiceProvider<Chat> rsp = Bukkit.getServicesManager().getRegistration(Chat.class);
        return rsp == null ? null : rsp.getProvider();
    }

    @EventHandler
    public void onJoin(PlayerJoinEvent e) {
        if (!enabled) return;
        Player p = e.getPlayer();
        Bukkit.getScheduler().runTaskLater(plugin, () -> {
            if (p.isOnline()) update(p, frames.isEmpty() ? "" : frames.get(frame % frames.size()), chat());
        }, 2L);
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent e) {
        lastName.remove(e.getPlayer().getUniqueId());
        lastOrder.remove(e.getPlayer().getUniqueId());
    }
}
