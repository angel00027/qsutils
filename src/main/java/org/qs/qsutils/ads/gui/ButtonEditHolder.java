package org.qs.qsutils.ads.gui;

import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;

public class ButtonEditHolder implements InventoryHolder {

    private final String displayId;
    private final String buttonName;

    public ButtonEditHolder(String displayId, String buttonName) {
        this.displayId = displayId.toLowerCase();
        this.buttonName = buttonName.toLowerCase();
    }

    public String getDisplayId() {
        return displayId;
    }

    public String getButtonName() {
        return buttonName;
    }

    @Override
    public Inventory getInventory() {
        return null; // no lo usamos
    }
}