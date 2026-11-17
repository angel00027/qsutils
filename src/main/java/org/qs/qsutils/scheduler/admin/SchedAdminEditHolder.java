package org.qs.qsutils.scheduler.admin;

import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;

public class SchedAdminEditHolder implements InventoryHolder {

    private final String taskKey;

    public SchedAdminEditHolder(String taskKey) {
        this.taskKey = taskKey;
    }

    @Override
    public Inventory getInventory() {
        return null;
    }

    public String getTaskKey() {
        return taskKey;
    }
}
