package org.qs.qsutils.shop;

import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;

public class ShopHolder implements InventoryHolder {

    private final String id = "points_shop";

    @Override
    public Inventory getInventory() {
        return null;
    }

    public String getId() {
        return id;
    }
}