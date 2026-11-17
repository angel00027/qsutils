package org.qs.qsutils.codes.admin;

import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;

public class CodeAdminHolder implements InventoryHolder {

    private final int page;

    public CodeAdminHolder(int page) {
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
