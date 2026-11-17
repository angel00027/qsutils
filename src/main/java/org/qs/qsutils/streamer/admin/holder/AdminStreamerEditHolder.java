package org.qs.qsutils.streamer.admin.holder;

import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.jetbrains.annotations.NotNull;
import org.qs.qsutils.streamer.StreamerData;

public class AdminStreamerEditHolder implements InventoryHolder {

    private final StreamerData streamer;

    public AdminStreamerEditHolder(StreamerData streamer) {
        this.streamer = streamer;
    }

    public StreamerData getStreamer() {
        return streamer;
    }

    @Override
    public @NotNull Inventory getInventory() {
        return null;
    }
}