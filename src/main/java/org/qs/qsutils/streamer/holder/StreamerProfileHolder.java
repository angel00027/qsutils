package org.qs.qsutils.streamer.holder;

import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.jetbrains.annotations.NotNull;

public class StreamerProfileHolder implements InventoryHolder {

    private final String streamerId;

    public StreamerProfileHolder(String streamerId) {
        this.streamerId = streamerId;
    }

    public String getStreamerId() {
        return streamerId;
    }

    @Override
    public @NotNull Inventory getInventory() {
        return null;
    }
}