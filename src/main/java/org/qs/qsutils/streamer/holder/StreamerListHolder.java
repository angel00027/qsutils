package org.qs.qsutils.streamer.holder;

import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.jetbrains.annotations.NotNull;

public class StreamerListHolder implements InventoryHolder {

    @Override
    public @NotNull Inventory getInventory() {
        return null; // no lo usamos directamente
    }
}
