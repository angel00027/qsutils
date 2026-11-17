package org.qs.qsutils.ads.listener;

import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.world.ChunkLoadEvent;
import org.bukkit.event.world.ChunkUnloadEvent;
import org.qs.qsutils.Qsutils;

public class ChunkListener implements Listener {

    private final Qsutils plugin;

    public ChunkListener(Qsutils plugin) {
        this.plugin = plugin;
    }

    @EventHandler
    public void onChunkLoad(ChunkLoadEvent event) {

        if (plugin.getAdManager() == null) {
            return;
        }

        plugin.getAdManager().handleChunkLoad(event.getChunk());

        // Re-registra los renderers de los pósters colocados por jugadores
        // (no se guardan en disco y se pierden al reiniciar el servidor).
        plugin.getAdManager().repairPosterFramesInChunk(event.getChunk());
    }

    @EventHandler
    public void onChunkUnload(ChunkUnloadEvent event) {

        if (plugin.getAdManager() == null) {
            return;
        }

        plugin.getAdManager().handleChunkUnload(
                event.getWorld().getName(),
                event.getChunk().getX(),
                event.getChunk().getZ()
        );
    }
}