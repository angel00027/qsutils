package org.qs.qsutils.scheduler.admin;

import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;

public class SchedAdminHolder implements InventoryHolder {

    private final int page;

    public SchedAdminHolder(int page) {
        this.page = page;
    }

    @Override
    public Inventory getInventory() {
        return null;
    }

    public int getPage() {
        return page;
    }
}
