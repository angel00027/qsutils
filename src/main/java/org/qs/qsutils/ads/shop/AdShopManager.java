package org.qs.qsutils.ads.shop;

import org.bukkit.Bukkit;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.qs.qsutils.Qsutils;
import org.qs.qsutils.ads.AdDisplay;
import org.qs.qsutils.ads.AdManager;
import org.qs.qsutils.ads.shop.data.AdPurchase;

import java.io.File;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;

public class AdShopManager {

    private final Qsutils plugin;

    // THREAD SAFE REAL
    private final Map<String, CopyOnWriteArrayList<AdPurchase>> purchases = new ConcurrentHashMap<>();

    private final File file;
    private final YamlConfiguration config;

    public AdShopManager(Qsutils plugin) {
        this.plugin = plugin;

        this.file = new File(plugin.getDataFolder(), "adshop.yml");
        this.config = YamlConfiguration.loadConfiguration(file);

        load();
    }

    // ==============================
    // BUY AD
    // ==============================
    public AdPurchase buyAd(String player,
                            AdDisplay display,
                            String image,
                            int minutes,
                            double price) {

        long expireAt = System.currentTimeMillis() + (minutes * 60L * 1000L);

        AdPurchase purchase = new AdPurchase(
                player,
                display.getId(),
                display.getCategory(),
                image,
                price,
                expireAt
        );

        purchases
                .computeIfAbsent(display.getId(), k -> new CopyOnWriteArrayList<>())
                .add(purchase);

        save();
        return purchase;
    }

    // ==============================
    // ACTIVE ADS
    // ==============================
    public List<AdPurchase> getActiveAds(String displayId) {

        List<AdPurchase> list = purchases.get(displayId);

        if (list == null) return Collections.emptyList();

        // CopyOnWrite => safe iteration
        List<AdPurchase> active = new ArrayList<>();

        for (AdPurchase p : list) {
            if (!p.isExpired()) active.add(p);
        }

        return active;
    }

    // ==============================
    // CLEAN EXPIRED
    // ==============================
    public void clean(AdManager adManager) {

        for (Map.Entry<String, CopyOnWriteArrayList<AdPurchase>> entry : purchases.entrySet()) {

            String displayId = entry.getKey();
            AdDisplay display = adManager.getDisplay(displayId);

            if (display == null) continue;

            CopyOnWriteArrayList<AdPurchase> list = entry.getValue();

            for (AdPurchase p : list) {

                if (!p.isExpired()) continue;

                display.getImages().remove(p.getImage());

                Player player = Bukkit.getPlayer(p.getPlayer());
                if (player != null && player.isOnline()) {
                    player.sendMessage("§7Tu anuncio en §6" + displayId + " §7ha expirado.");
                }

                list.remove(p);
            }
        }

        save();
    }

    // ==============================
    // SAVE (SAFE SNAPSHOT)
    // ==============================
    public void save() {

        config.set("purchases", null);

        for (Map.Entry<String, CopyOnWriteArrayList<AdPurchase>> entry : purchases.entrySet()) {

            String displayId = entry.getKey();
            List<AdPurchase> list = entry.getValue();

            for (int i = 0; i < list.size(); i++) {

                AdPurchase p = list.get(i);

                String path = "purchases." + displayId + "." + i;

                config.set(path + ".player", p.getPlayer());
                config.set(path + ".displayId", p.getDisplayId());
                config.set(path + ".category", p.getCategory());
                config.set(path + ".image", p.getImage());
                config.set(path + ".price", p.getPrice());
                config.set(path + ".expireAt", p.getExpireAt());
            }
        }

        try {
            config.save(file);
        } catch (Exception e) {
            e.printStackTrace();
        }
    }

    // ==============================
    // LOAD
    // ==============================
    private void load() {

        purchases.clear();

        if (!file.exists()) return;

        if (config.getConfigurationSection("purchases") == null) return;

        for (String displayId : config.getConfigurationSection("purchases").getKeys(false)) {

            var section = config.getConfigurationSection("purchases." + displayId);
            if (section == null) continue;

            CopyOnWriteArrayList<AdPurchase> list = new CopyOnWriteArrayList<>();

            for (String key : section.getKeys(false)) {

                String path = "purchases." + displayId + "." + key;

                list.add(new AdPurchase(
                        config.getString(path + ".player"),
                        config.getString(path + ".displayId"),
                        config.getString(path + ".category"),
                        config.getString(path + ".image"),
                        config.getDouble(path + ".price"),
                        config.getLong(path + ".expireAt")
                ));
            }

            purchases.put(displayId, list);
        }
    }
}