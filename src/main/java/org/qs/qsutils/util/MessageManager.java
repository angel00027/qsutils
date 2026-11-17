package org.qs.qsutils.util;

import net.kyori.adventure.text.Component;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.qs.qsutils.Qsutils;

import java.io.File;
import java.io.IOException;
import java.util.List;

public class MessageManager {

    private final Qsutils plugin;

    private File messagesFile;
    private FileConfiguration messages;

    public MessageManager(Qsutils plugin) {
        this.plugin = plugin;
        load();
    }

    // =========================
    // LOAD
    // =========================
    public void load() {
        if (!plugin.getDataFolder().exists()) {
            plugin.getDataFolder().mkdirs();
        }

        messagesFile = new File(plugin.getDataFolder(), "messages.yml");

        if (!messagesFile.exists()) {
            plugin.saveResource("messages.yml", false);
        }

        messages = YamlConfiguration.loadConfiguration(messagesFile);
    }

    // =========================
    // RELOAD (LO QUE TE FALTA)
    // =========================
    public void reload() {
        messages = YamlConfiguration.loadConfiguration(messagesFile);
    }

    // =========================
    // SAVE (OPCIONAL PERO PRO)
    // =========================
    public void save() {
        try {
            messages.save(messagesFile);
        } catch (IOException e) {
            e.printStackTrace();
        }
    }

    // =========================
    // GETTERS
    // =========================
    public String getRaw(String path) {
        return messages.getString(path, "&cMensaje no encontrado: " + path);
    }

    public String getPrefix() {
        return messages.getString("prefix", "");
    }

    public Component get(String path) {
        return ColorUtil2.parse(getRaw("messages." + path));
    }


    public List<String> getList(String path) {
        return messages.getStringList("messages." + path);
    }


    public Component apply(String text, String platform, String user, String owner) {

        String result = text
                .replace("%prefix%", getPrefix())
                .replace("%platform%", platform)
                .replace("%user%", user)
                .replace("%owner%", owner);

        return ColorUtil2.parse(result);
    }


    public List<Component> getComponentList(String path, String... replacements) {

        List<String> lines = messages.getStringList("messages." + path);

        return lines.stream().map(line -> {

            for (int i = 0; i < replacements.length; i += 2) {

                if (i + 1 >= replacements.length) break;

                line = line.replace(
                        replacements[i],
                        replacements[i + 1]
                );
            }

            return ColorUtil2.parse(line);

        }).toList();
    }

    public Component getComponent(String path, String... replacements) {
        String text = getRaw("messages." + path);

        for (int i = 0; i < replacements.length; i += 2) {
            if (i + 1 >= replacements.length) break;
            text = text.replace(replacements[i], replacements[i + 1]);
        }

        return ColorUtil2.parse(text);
    }

    public Component getComponent(String path) {
        return ColorUtil2.parse( getRaw("messages." + path));
    }
}