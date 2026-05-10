package org.qs.qsutils.item;

import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemFlag;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.plugin.java.JavaPlugin;
import org.qs.qsutils.util.ColorUtil2;
import org.qs.qsutils.util.HeadUtil;

import java.io.File;
import java.util.*;

public class ItemManager {

    private final JavaPlugin plugin;
    private final Map<String, YamlConfiguration> categories = new HashMap<>();
    private File itemsFolder;

    public ItemManager(JavaPlugin plugin) {
        this.plugin = plugin;
        load();
    }

    // =========================================================
    // LOAD
    // =========================================================
    public void load() {

        categories.clear();

        itemsFolder = new File(plugin.getDataFolder(), "items");
        if (!itemsFolder.exists()) itemsFolder.mkdirs();

        File[] files = itemsFolder.listFiles();
        if (files == null) return;

        for (File file : files) {

            if (!file.getName().endsWith(".yml")) continue;

            String category = file.getName().replace(".yml", "").toLowerCase();

            YamlConfiguration config = YamlConfiguration.loadConfiguration(file);
            categories.put(category, config);

            plugin.getLogger().info("[Items] Categoria cargada: " + category);
        }
    }

    // =========================================================
    // BUILD ITEM
    // =========================================================
    public ItemStack buildItem(String category, String id, Player viewer) {

        YamlConfiguration config = getCategory(category);
        if (config == null) return new ItemStack(Material.BARRIER);

        String path = "items." + id;

        if (!config.contains(path)) return new ItemStack(Material.BARRIER);

        String rawMaterial = config.getString(path + ".material", "STONE");

        ItemStack item;

        // =====================================================
        // 🔹 HEAD SYSTEM (IMPORTANTE)
        // =====================================================
        if (rawMaterial.equalsIgnoreCase("PLAYER_HEAD") ||
                rawMaterial.equalsIgnoreCase("HEAD")) {

            item = HeadUtil.customHead(
                    config.getString(path + ".name"),
                    config.getString(path + ".texture"),
                    viewer
            );

        } else {

            Material material;

            try {
                material = Material.valueOf(rawMaterial.toUpperCase());
            } catch (Exception e) {
                plugin.getLogger().warning("[Items] Material invalido: " + rawMaterial);
                material = Material.STONE;
            }

            item = new ItemStack(material);
            item.setAmount(Math.max(1, config.getInt(path + ".amount", 1)));
        }

        // =====================================================
        // META (HEADS + ITEMS)
        // =====================================================
        ItemMeta meta = item.getItemMeta();
        if (meta == null) return item;

        applyMeta(meta, config, path);

        item.setItemMeta(meta);
        return item;
    }

    // =========================================================
    // META SHARED (HEAD + ITEMS)
    // =========================================================
    private void applyMeta(ItemMeta meta, YamlConfiguration config, String path) {

        // NAME
        String name = config.getString(path + ".name");
        if (name != null) {
            meta.displayName(ColorUtil2.parse(name));
        }

        // CUSTOM MODEL DATA
        if (config.contains(path + ".custom-model-data")) {
            meta.setCustomModelData(config.getInt(path + ".custom-model-data"));
        }

        // UNBREAKABLE
        if (config.contains(path + ".unbreakable")) {
            meta.setUnbreakable(config.getBoolean(path + ".unbreakable"));
        }

        // LORE
        List<String> lore = config.getStringList(path + ".lore");
        if (!lore.isEmpty()) {
            meta.lore(
                    lore.stream()
                            .map(ColorUtil2::parse)
                            .toList()
            );
        }

        // ENCHANTS
        if (config.isConfigurationSection(path + ".enchants")) {

            ConfigurationSection enchants = config.getConfigurationSection(path + ".enchants");

            for (String key : enchants.getKeys(false)) {

                Enchantment enchant = Enchantment.getByKey(
                        NamespacedKey.minecraft(key.toLowerCase())
                );

                if (enchant != null) {
                    meta.addEnchant(enchant, enchants.getInt(key), true);
                }
            }
        }

        // GLOW
        if (config.getBoolean(path + ".glow", false)) {
            meta.addEnchant(Enchantment.UNBREAKING, 1, true);
            meta.addItemFlags(ItemFlag.HIDE_ENCHANTS);
        }

        // FLAGS
        for (String flagName : config.getStringList(path + ".flags")) {
            try {
                meta.addItemFlags(ItemFlag.valueOf(flagName.toUpperCase()));
            } catch (Exception ignored) {}
        }
    }

    // =========================================================
    // OVERLOAD
    // =========================================================
    public ItemStack buildItem(String category, String id) {
        return buildItem(category, id, null);
    }

    // =========================================================
    // CATEGORY
    // =========================================================
    public YamlConfiguration getCategory(String category) {
        return categories.get(category.toLowerCase());
    }

    public boolean existsCategory(String category) {
        return categories.containsKey(category.toLowerCase());
    }

    public Set<String> getCategories() {
        return categories.keySet();
    }

    public Set<String> getItems(String category) {

        YamlConfiguration config = getCategory(category);
        if (config == null) return Set.of();

        if (!config.isConfigurationSection("items")) return Set.of();

        return config.getConfigurationSection("items").getKeys(false);
    }

    public void reload() {
        load();
    }
}