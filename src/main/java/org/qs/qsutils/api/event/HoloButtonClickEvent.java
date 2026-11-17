package org.qs.qsutils.api.event;

import org.bukkit.entity.Player;
import org.bukkit.event.Cancellable;
import org.bukkit.event.HandlerList;
import org.bukkit.event.player.PlayerEvent;
import org.qs.qsutils.holomenu.HoloMenu;

import java.util.List;

/**
 * Se lanza cuando un jugador pulsa un botón de contenido de un menú 3D (no ◀ ▶ Cerrar/Volver),
 * en Java o en el formulario de Bedrock, ANTES de ejecutar sus acciones.
 * Cancelarlo impide que se ejecuten. {@link #getActions()} es modificable.
 */
public final class HoloButtonClickEvent extends PlayerEvent implements Cancellable {

    private static final HandlerList HANDLERS = new HandlerList();
    private final HoloMenu menu;
    private final HoloMenu.Button button;
    private final boolean bedrock;
    private boolean cancelled;

    public HoloButtonClickEvent(Player player, HoloMenu menu, HoloMenu.Button button, boolean bedrock) {
        super(player);
        this.menu = menu;
        this.button = button;
        this.bedrock = bedrock;
    }

    public HoloMenu getMenu() {
        return menu;
    }

    public String getMenuId() {
        return menu == null ? null : menu.id;
    }

    public HoloMenu.Button getButton() {
        return button;
    }

    public String getButtonId() {
        return button.id;
    }

    /** Acciones que se van a ejecutar (se pueden cambiar). */
    public List<String> getActions() {
        return button.actions;
    }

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
