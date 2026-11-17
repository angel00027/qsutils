package org.qs.qsutils.codes.admin;

import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.qs.qsutils.Qsutils;
import org.qs.qsutils.codes.EventCodeData;
import org.qs.qsutils.codes.EventCodeManager;
import org.qs.qsutils.util.ColorUtil2;

import java.util.ArrayList;
import java.util.List;

public class CodeAdminEditGUI {

    private final Qsutils plugin;
    private static final Material FILLER = Material.GRAY_STAINED_GLASS_PANE;
    private static final Material LABEL = Material.BLACK_STAINED_GLASS_PANE;

    public CodeAdminEditGUI(Qsutils plugin) {
        this.plugin = plugin;
    }

    public void open(Player player, String eventName) {
        EventCodeManager manager = plugin.getEventCodeManager();
        EventCodeData event = manager.getEvent(eventName);
        if (event == null) {
            player.sendMessage(ColorUtil2.parseLegacy("&cEvento no encontrado."));
            return;
        }

        Inventory inv = Bukkit.createInventory(
                new CodeAdminEditHolder(eventName),
                36,
                ColorUtil2.parseLegacy("&e&lEditar: &f" + eventName)
        );

        inv.setItem(0, createInfoItem(event, manager));
        inv.setItem(1, createButton(Material.ARROW, "&7&lVolver",
                List.of("&7Vuelve al listado de eventos.",
                        "&eClick -> Abrir listado")));

        // ============ SECCION: CONFIGURACION ============
        inv.setItem(9, createLabel("&#999999&l● &fCONFIGURACION DEL EVENTO"));

        inv.setItem(10, createButton(
                event.isEnabled() ? Material.LIME_WOOL : Material.RED_WOOL,
                (event.isEnabled() ? "&aHabilitado" : "&cDeshabilitado"),
                List.of(
                        "&7Estado actual: " + (event.isEnabled() ? "&aHABILITADO" : "&cDESHABILITADO"),
                        " ",
                        event.isEnabled()
                                ? "&7Click -> &cDeshabilitar &7el evento."
                                : "&7Click -> &aHabilitar &7el evento.",
                        "&8Si esta deshabilitado nadie podra canjear",
                        "&8sus codigos, ni aparecera en /code generate all."
                )));

        inv.setItem(11, createButton(
                event.isReusable() ? Material.REPEATER : Material.PAPER,
                "&eReutilizable: " + (event.isReusable() ? "&a&lSI" : "&c&lNO"),
                List.of(
                        "&7Un evento NO reutilizable genera codigos",
                        "&7individuales que se entregan a 1 jugador.",
                        "&7Un evento REUTILIZABLE genera codigos",
                        "&7globales que pueden usar varios jugadores",
                        "&7(hasta el limite de usos).",
                        " ",
                        "&eClick -> Cambiar a " + (event.isReusable() ? "NO reutilizable" : "reutilizable")
                )));

        inv.setItem(12, createButton(
                Material.GLOBE_BANNER_PATTERN,
                "&eGeneracion masiva: " + (event.isIncludeInAll() ? "&a&lSI" : "&c&lNO"),
                List.of(
                        "&7Controla si este evento puede aparecer",
                        "&7al usar &f/code generate all&7.",
                        " ",
                        "&eClick -> " + (event.isIncludeInAll() ? "Quitar de /code generate all" : "Incluir en /code generate all")
                )));

        inv.setItem(13, createButton(Material.ARROW, "&ePeso: &f" + event.getWeight(),
                List.of("&7El peso es la probabilidad de que este evento",
                        "&7salga elegido en &f/code generate all&7.",
                        "&7A mayor peso, mas probabilidad.",
                        " ",
                        "&eClick -> Escribir nuevo peso en el chat")));

        inv.setItem(14, createButton(Material.PAPER,
                "&eUsos max por codigo: &f" + (event.getMaxUses() < 0 ? "Ilimitado" : event.getMaxUses()),
                List.of("&7Este es el limite por defecto de cada codigo",
                        "&7de este evento (cuantos jugadores lo pueden usar).",
                        "&7Usa &f-1 &7para ilimitado.",
                        " ",
                        "&9Consejo: puedes cambiar la capacidad de un",
                        "&9codigo individual desde 'Gestionar codigos'.",
                        " ",
                        "&eClick -> Escribir nuevo numero en el chat")));

        inv.setItem(15, createButton(Material.NAME_TAG, "&eCambiar nombre del evento",
                List.of("&7Actual: &f" + eventName,
                        " ",
                        "&eClick -> Escribir el nuevo nombre en el chat")));

        // ============ SECCION: RECOMPENSAS ============
        inv.setItem(18, createLabel("&#999999&l● &fRECOMPENSAS (ACCIONES)"));

        inv.setItem(20, createButton(Material.BOOK, "&bAgregar accion",
                List.of("&7Las acciones son las recompensas que recibe",
                        "&7el jugador al canjear un codigo del evento.",
                        "&7Ejemplos: [MESSAGE] Hola, [CONSOLE] give...,",
                        "&7[TITLE]..., [SOUND]..., etc.",
                        " ",
                        "&eClick -> Elegir tipo de accion")));

        inv.setItem(21, createButton(Material.BARRIER, "&cRemover accion",
                List.of("&7Elimina una de las acciones configuradas.",
                        " ",
                        "&eClick -> Elegir la accion a eliminar")));

        inv.setItem(22, createButton(Material.WRITABLE_BOOK, "&eVer acciones",
                List.of("&7Muestra la lista de acciones configuradas",
                        "&7sin modificar nada.",
                        " ",
                        "&eClick -> Ver lista en el chat")));

        // ============ SECCION: CODIGOS ============
        inv.setItem(27, createLabel("&#999999&l● &fCODIGOS"));

        inv.setItem(29, createButton(Material.CHEST, "&dGestionar codigos",
                List.of("&7Abre la lista de todos los codigos del evento.",
                        "&7Desde ahi podras:",
                        "&8- &fVer cuantos jugadores lo canjearon",
                        "&8- &fAmpliar la capacidad de un codigo concreto",
                        "&8  &8(ej: era para 3 y lo quieres para 6)",
                        "&8- &fHabilitar o deshabilitar un codigo",
                        " ",
                        "&eClick -> Abrir gestion de codigos")));

        inv.setItem(30, createButton(Material.EMERALD, "&aAgregar codigo",
                List.of("&7Agrega un codigo manualmente al evento.",
                        "&7Para codigos reutilizables tambien puedes",
                        "&7usar &f/code generate&7 para crear nuevos.",
                        " ",
                        "&eClick -> Escribir el codigo en el chat")));

        inv.setItem(31, createButton(Material.RED_WOOL, "&cQuitar codigo",
                List.of("&7Elimina un codigo del evento.",
                        "&7Tambien borra sus usos y jugadores asignados.",
                        " ",
                        "&eClick -> Elegir el codigo a eliminar")));

        inv.setItem(33, createButton(Material.FLINT_AND_STEEL, "&6&lBorrar codigos de este evento",
                List.of("&7Elimina TODOS los codigos del evento,",
                        "&7sus usos, capacidades y asignaciones.",
                        " ",
                        "&c&lADVERTENCIA: &7Requiere confirmacion.",
                        "&eClick -> Pedir confirmacion")));

        inv.setItem(35, createButton(Material.TNT, "&c&lEliminar evento",
                List.of("&7Elimina el evento completo junto con",
                        "&7sus codigos, acciones y usos.",
                        " ",
                        "&c&lADVERTENCIA: &7Esta accion no se puede deshacer.",
                        "&eClick -> Pedir confirmacion")));

        fillEmpty(inv);

        player.openInventory(inv);
    }

    private ItemStack createInfoItem(EventCodeData event, EventCodeManager manager) {
        ItemStack item = new ItemStack(Material.PAPER);
        ItemMeta meta = item.getItemMeta();

        meta.displayName(ColorUtil2.parseLegacy("&f&l" + event.getEventName()));

        List<Component> lore = new ArrayList<>();
        lore.add(ColorUtil2.parseLegacy("&7Estado: " + (event.isEnabled() ? "&aHabilitado" : "&cDeshabilitado")));
        lore.add(ColorUtil2.parseLegacy("&7Tipo: " + (event.isReusable() ? "&aReutilizable" : "&cPrivado")));
        lore.add(ColorUtil2.parseLegacy("&7Usos max por codigo: &f"
                + (event.getMaxUses() < 0 ? "Ilimitado" : event.getMaxUses())));
        lore.add(ColorUtil2.parseLegacy("&7Peso: &f" + event.getWeight()));
        lore.add(ColorUtil2.parseLegacy("&7Incluir en /code generate all: "
                + (event.isIncludeInAll() ? "&aSi" : "&cNo")));
        lore.add(ColorUtil2.parseLegacy(" "));
        lore.add(ColorUtil2.parseLegacy("&7Codigos activos: &f" + event.getCodes().size()));
        lore.add(ColorUtil2.parseLegacy("&7Acciones configuradas: &f" + event.getActions().size()));

        if (!event.getCodes().isEmpty()) {
            lore.add(ColorUtil2.parseLegacy(" "));
            lore.add(ColorUtil2.parseLegacy("&8Codigos:"));
            int shown = 0;
            for (String code : event.getCodes()) {
                if (shown >= 5) {
                    lore.add(ColorUtil2.parseLegacy("&8... y " + (event.getCodes().size() - 5) + " mas"));
                    break;
                }
                String suffix = manager.isCodeDisabled(code) ? " &c[DESHABILITADO]" : "";
                lore.add(ColorUtil2.parseLegacy("&7- &f" + code + suffix));
                shown++;
            }
        }

        if (!event.getActions().isEmpty()) {
            lore.add(ColorUtil2.parseLegacy(" "));
            lore.add(ColorUtil2.parseLegacy("&8Acciones:"));
            int shown = 0;
            for (String action : event.getActions()) {
                if (shown >= 5) {
                    lore.add(ColorUtil2.parseLegacy("&8... y " + (event.getActions().size() - 5) + " mas"));
                    break;
                }
                String shortAction = action.length() > 40 ? action.substring(0, 40) + "..." : action;
                lore.add(ColorUtil2.parseLegacy("&7- &f" + shortAction));
                shown++;
            }
        }

        lore.add(ColorUtil2.parseLegacy(" "));
        lore.add(ColorUtil2.parseLegacy("&8Recompensas sin acciones = no dan premio."));

        meta.lore(lore);
        item.setItemMeta(meta);
        return item;
    }

    private ItemStack createButton(Material material, String name, List<String> loreLines) {
        ItemStack item = new ItemStack(material);
        ItemMeta meta = item.getItemMeta();
        meta.displayName(ColorUtil2.parseLegacy(name));
        List<Component> lore = new ArrayList<>();
        for (String line : loreLines) {
            lore.add(ColorUtil2.parseLegacy(line));
        }
        meta.lore(lore);
        item.setItemMeta(meta);
        return item;
    }

    private ItemStack createLabel(String name) {
        ItemStack item = new ItemStack(LABEL);
        ItemMeta meta = item.getItemMeta();
        meta.displayName(ColorUtil2.parseLegacy(name));
        item.setItemMeta(meta);
        return item;
    }

    private void fillEmpty(Inventory inv) {
        for (int i = 0; i < inv.getSize(); i++) {
            if (inv.getItem(i) == null) {
                ItemStack filler = new ItemStack(FILLER);
                ItemMeta meta = filler.getItemMeta();
                meta.displayName(ColorUtil2.parseLegacy(""));
                filler.setItemMeta(meta);
                inv.setItem(i, filler);
            }
        }
    }
}