package org.qs.qsutils.item;

import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.inventory.ItemStack;
import org.bukkit.plugin.java.JavaPlugin;
import org.qs.qsutils.util.ItemSerializer;

import java.io.File;
import java.util.Set;

public class ItemStorageManager {

    private final JavaPlugin plugin;
    private File file;
    private YamlConfiguration config;

    public ItemStorageManager(JavaPlugin plugin) {
        this.plugin = plugin;
        load();
    }

    public void load() {
        file = new File(plugin.getDataFolder(), "items_storage.yml");

        if (!file.exists()) {
            try {
                file.createNewFile();
            } catch (Exception ignored) {}
        }

        config = YamlConfiguration.loadConfiguration(file);
    }

    public void saveItem(String id, ItemStack item) {

        String base64 = ItemSerializer.toBase64(item);

        config.set("items." + id + ".data", base64);

        try {
            config.save(file);
        } catch (Exception e) {
            e.printStackTrace();
        }
    }

    public ItemStack getItem(String id) {

        String data = config.getString("items." + id + ".data");

        if (data == null) return null;

        return ItemSerializer.fromBase64(data);
    }

    public Set<String> getItems() {
        if (!config.isConfigurationSection("items")) return Set.of();
        return config.getConfigurationSection("items").getKeys(false);
    }

    public void removeItem(String id) {

        config.set("items." + id, null);

        try {
            config.save(file);
        } catch (Exception e) {
            e.printStackTrace();
        }
    }
}
