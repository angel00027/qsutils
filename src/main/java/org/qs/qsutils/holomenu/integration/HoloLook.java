package org.qs.qsutils.holomenu.integration;

import net.kyori.adventure.text.Component;
import org.bukkit.inventory.ItemStack;

/**
 * Aspecto de un botón calculado en tiempo real (estado de un kit, llaves de una caja, mascota activa...).
 *
 * @param icon     item que se muestra (null = sin icono)
 * @param label    texto bajo el icono (admite colores)
 * @param tooltip  texto de la actionbar al mirarlo (String con colores)
 * @param tooltipC alternativa en Component (nombres traducidos de items); tiene prioridad si no es null
 * @param disabled no se puede pulsar
 * @param dim      se ve apagado (pero se puede pulsar, ej. para ver el contenido de un kit bloqueado)
 */
public record HoloLook(ItemStack icon, String label, String tooltip, Component tooltipC,
                       boolean disabled, boolean dim) {

    public HoloLook(ItemStack icon, String label, String tooltip, boolean disabled, boolean dim) {
        this(icon, label, tooltip, null, disabled, dim);
    }

    /** Firma para saber si ha cambiado algo visible. */
    public String signature() {
        String ic = icon == null ? "-" : icon.getType() + "/" + icon.getAmount() + "/"
                + (icon.hasItemMeta() ? icon.getItemMeta().hashCode() : 0);
        return ic + "|" + label + "|" + tooltip + "|" + disabled + "|" + dim;
    }
}
