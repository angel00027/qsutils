package org.qs.qsutils.api.event;

import org.bukkit.entity.Player;
import org.bukkit.event.Cancellable;
import org.bukkit.event.HandlerList;
import org.bukkit.event.player.PlayerEvent;
import org.qs.qsutils.holomenu.HoloMenu;

/**
 * Se lanza antes de abrir un menú 3D (o su formulario de Bedrock), también al navegar con [open].
 * Cancelarlo impide que se abra.
 */
public final class HoloMenuOpenEvent extends PlayerEvent implements Cancellable {

    private static final HandlerList HANDLERS = new HandlerList();
    private final HoloMenu menu;
    private final boolean bedrock;
    private boolean cancelled;

    public HoloMenuOpenEvent(Player player, HoloMenu menu, boolean bedrock) {
        super(player);
        this.menu = menu;
        this.bedrock = bedrock;
    }

    /** Menú que se va a abrir (id "principal" o generado "kit:vip"). */
    public HoloMenu getMenu() {
        return menu;
    }

    public String getMenuId() {
        return menu.id;
    }

    /** true si el jugador es de Bedrock (verá un formulario en vez del panel 3D). */
    public boolean isBedrock() {
        return bedrock;
    }

    @Override
    public boolean isCancelled() {
        return cancelled;
    }

    @Override
    public void setCancelled(boolean cancel) {
        this.cancelled = cancel;
    }

    @Override
    public HandlerList getHandlers() {
        return HANDLERS;
    }

    public static HandlerList getHandlerList() {
        return HANDLERS;
    }
}
