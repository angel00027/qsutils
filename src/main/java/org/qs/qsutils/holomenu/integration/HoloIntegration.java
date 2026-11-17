package org.qs.qsutils.holomenu.integration;

import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.entity.Player;
import org.qs.qsutils.holomenu.HoloMenu;

import java.util.List;

/**
 * Conecta un plugin externo (QsKit, QsCrates, QsPets... o un addon de terceros) con los menús 3D.
 *
 *  - source:  genera botones automáticos   (menu.source: qskit)
 *  - look:    aspecto vivo de un botón      (button.live: "kit:vip")
 *  - menu:    paneles generados             ([open] kit:vip  -> contenido del kit)
 *  - action:  acciones propias              ([kit-claim] vip, [crate-open] x, [pet-toggle] id)
 *
 * Los addons la registran con {@link org.qs.qsutils.api.HoloMenuAPI#registerIntegration}.
 * Solo {@link #id()} y {@link #prefix()} son obligatorios; el resto tiene una versión vacía.
 */
public interface HoloIntegration {

    /** Nombre en holomenus.yml (source: qskit) y sección integrations.&lt;id&gt;. */
    String id();

    /** Prefijo de live / menús generados / acciones ("kit" para "kit:vip" y "[kit-claim]"). */
    String prefix();

    /** Botones automáticos para un menú con {@code source: id()}. */
    default List<HoloMenu.Button> source(Player player, ConfigurationSection options) {
        return List.of();
    }

    /** Aspecto actual de un botón "live" (o null si la clave no existe). */
    default HoloLook look(Player player, String key) {
        return null;
    }

    /** Panel generado (ej. contenido de un kit). Null si no existe. */
    default HoloMenu menu(Player player, String key) {
        return null;
    }

    /**
     * Ejecuta una acción "[tag] arg" si la reconoce (tag sin corchetes y en minúsculas, ej. "kit-claim").
     * @return true si la ha gestionado
     */
    default boolean action(Player player, String tag, String arg) {
        return false;
    }

    /**
     * Se llama al registrarla y en cada /holomenu reload con la sección
     * {@code integrations.<id>} de holomenus.yml (nunca null).
     */
    default void reload(ConfigurationSection config) {
    }
}
