package org.qs.qsutils.codes.admin;

import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;

public class CodeCodeListHolder implements InventoryHolder {

    private final String eventName;
    private final int page;

    public CodeCodeListHolder(String eventName, int page) {
        this.eventName = eventName;
        this.page = page;
    }

    @Override
    public Inventory getInventory() {
        return null;
    }

    public String getEventName() {
        return eventName;
    }

    public int getPage() {
        return page;
    }
}