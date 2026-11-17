package org.qs.qsutils.ads.shop;

import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.qs.qsutils.ads.AdDisplay;

import java.util.List;

public class AdMarketHolder implements InventoryHolder {

    private final String category;
    private final int page;
    private final List<AdDisplay> displays;

    public AdMarketHolder(String category, int page, List<AdDisplay> displays) {
        this.category = category;
        this.page = page;
        this.displays = displays;
    }

    public String getCategory() {
        return category;
    }

    public int getPage() {
        return page;
    }

    public List<AdDisplay> getDisplays() {
        return displays;
    }

    @Override
    public Inventory getInventory() {
        return null;
    }
}