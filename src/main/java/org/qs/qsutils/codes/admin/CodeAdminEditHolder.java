package org.qs.qsutils.codes.admin;

import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;

public class CodeAdminEditHolder implements InventoryHolder {

    private final String eventName;

    public CodeAdminEditHolder(String eventName) {
        this.eventName = eventName;
    }

    @Override
    public Inventory getInventory() {
        return null;
    }

    public String getEventName() {
        return eventName;
    }
}
