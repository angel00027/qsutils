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
import java.util.Collection;
import java.util.List;

public class CodeAdminGUI {

    private static final int ITEMS_PER_PAGE = 45;
    private static final Material FILLER = Material.GRAY_STAINED_GLASS_PANE;
    private final Qsutils plugin;

    public CodeAdminGUI(Qsutils plugin) {
        this.plugin = plugin;
    }

    public void open(Player player) {
        open(player, 0);
    }

    public void open(Player player, int page) {
        EventCodeManager manager = plugin.getEventCodeManager();
        Collection<EventCodeData> events = manager.getEvents();
        List<EventCodeData> eventList = new ArrayList<>(events);

        int maxPage = Math.max(0, (int) Math.ceil((double) eventList.size() / ITEMS_PER_PAGE) - 1);
        page = Math.max(0, Math.min(page, maxPage));

        Inventory inv = Bukkit.createInventory(
                new CodeAdminHolder(page),
                54,
                ColorUtil2.parseLegacy("&#FFD166&lCode Admin &7| Pagina " + (page + 1))
        );

        int start = page * ITEMS_PER_PAGE;
        int end = Math.min(start + ITEMS_PER_PAGE, eventList.size());

        int slot = 0;
        for (int i = start; i < end; i++) {
            EventCodeData event = eventList.get(i);
            inv.setItem(slot++, createEventItem(event, manager));
        }

        fillEmpty(inv);

        inv.setItem(46, createStatsItem(eventList, manager));

        inv.setItem(47, createButton(Material.RED_WOOL, "&c&lBorrar TODOS los codigos",
                List.of("&7Elimina TODOS los codigos del servidor.",
                        "&7Tambien borra usos, capacidades y jugadores asignados.",
                        " ",
                        "&c&lADVERTENCIA: &7Esta accion no se puede deshacer.",
                        "&eClick -> Pedir confirmacion")));

        inv.setItem(49, createButton(Material.BARRIER, "&cCerrar",
                List.of("&7Cierra el panel de administracion.")));

        inv.setItem(50, createButton(Material.NETHER_STAR, "&b&lCrear nuevo evento",
                List.of("&7Crea un evento nuevo con las recompensas vacias.",
                        "&7Despues podras agregarle recompensas y codigos.",
                        " ",
                        "&eClick -> Escribir el nombre en el chat")));

        inv.setItem(52, createButton(Material.EMERALD, "&aActualizar vista",
                List.of("&7Refresca la informacion del panel.",
                        "&7Util si otro administrador hizo cambios.")));

        if (page > 0) {
            inv.setItem(45, createButton(Material.ARROW, "&ePagina anterior",
                    List.of("&7Ir a la pagina anterior.")));
        }
        if (page < maxPage) {
            inv.setItem(53, createButton(Material.ARROW, "&aSiguiente pagina",
                    List.of("&7Ir a la pagina siguiente.")));
        }

        player.openInventory(inv);
    }

    private ItemStack createEventItem(EventCodeData event, EventCodeManager manager) {
        boolean enabled = event.isEnabled();
        boolean reusable = event.isReusable();

        Material material;
        if (!enabled) {
            material = Material.GRAY_DYE;
        } else {
            material = reusable ? Material.REPEATER : Material.PAPER;
        }

        ItemStack item = new ItemStack(material);
        ItemMeta meta = item.getItemMeta();

        meta.displayName(ColorUtil2.parseLegacy(
                "&e&l" + event.getEventName() + (enabled ? "" : " &c&l[DESHABILITADO]")
        ));

        String maxUses = event.getMaxUses() < 0 ? "Ilimitado" : String.valueOf(event.getMaxUses());

        List<Component> lore = new ArrayList<>();
        lore.add(ColorUtil2.parseLegacy("&7Estado: " + (enabled ? "&aHabilitado" : "&cDeshabilitado")));
        lore.add(ColorUtil2.parseLegacy("&7Tipo: "
                + (reusable ? "&aReutilizable &8(lo pueden usar varios jugadores)"
                : "&cPrivado &8(codigos individuales por jugador)")));
        lore.add(ColorUtil2.parseLegacy("&7Usos max por codigo: &f" + maxUses));
        lore.add(ColorUtil2.parseLegacy("&7Peso (probabilidad /code generate all): &f" + event.getWeight()));
        lore.add(ColorUtil2.parseLegacy("&7Generacion masiva: "
                + (event.isIncludeInAll() ? "&aSi" : "&cNo")));
        lore.add(ColorUtil2.parseLegacy("&7Codigos activos: &f" + event.getCodes().size()));
        lore.add(ColorUtil2.parseLegacy("&7Acciones configuradas: &f" + event.getActions().size()));
        lore.add(ColorUtil2.parseLegacy(" "));
        lore.add(ColorUtil2.parseLegacy("&eClick izquierdo &8-> &eAbrir edicion del evento"));

        meta.lore(lore);
        item.setItemMeta(meta);
        return item;
    }

    private ItemStack createStatsItem(List<EventCodeData> events, EventCodeManager manager) {
        ItemStack item = new ItemStack(Material.BOOK);
        ItemMeta meta = item.getItemMeta();
        meta.displayName(ColorUtil2.parseLegacy("&6&lResumen del sistema"));

        int enabled = 0, disabled = 0, reusable = 0, totalCodes = 0, totalActions = 0;
        for (EventCodeData event : events) {
            if (event.isEnabled()) enabled++; else disabled++;
            if (event.isReusable()) reusable++;
            totalCodes += event.getCodes().size();
            totalActions += event.getActions().size();
        }

        List<Component> lore = new ArrayList<>();
        lore.add(ColorUtil2.parseLegacy("&7Eventos totales: &f" + events.size()));
        lore.add(ColorUtil2.parseLegacy("&7  &aHabilitados: &f" + enabled + "  &cDeshabilitados: &f" + disabled));
        lore.add(ColorUtil2.parseLegacy("&7Reutilizables: &f" + reusable));
        lore.add(ColorUtil2.parseLegacy("&7Codigos activos: &f" + totalCodes));
        lore.add(ColorUtil2.parseLegacy("&7Acciones configuradas: &f" + totalActions));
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