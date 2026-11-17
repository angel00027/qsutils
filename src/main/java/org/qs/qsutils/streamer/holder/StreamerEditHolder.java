package org.qs.qsutils.streamer.holder;

import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.jetbrains.annotations.NotNull;
import org.qs.qsutils.streamer.StreamerData;

public class StreamerEditHolder implements InventoryHolder {

    private final StreamerData streamer;

    public StreamerEditHolder(StreamerData streamer) {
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