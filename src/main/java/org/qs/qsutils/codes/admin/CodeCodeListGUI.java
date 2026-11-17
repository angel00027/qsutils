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

public class CodeCodeListGUI {

    private static final int ITEMS_PER_PAGE = 45;
    private static final Material FILLER = Material.GRAY_STAINED_GLASS_PANE;
    private final Qsutils plugin;

    public CodeCodeListGUI(Qsutils plugin) {
        this.plugin = plugin;
    }

    public void open(Player player, String eventName) {
        open(player, eventName, 0);
    }

    public void open(Player player, String eventName, int page) {
        EventCodeManager manager = plugin.getEventCodeManager();
        EventCodeData event = manager.getEvent(eventName);
        if (event == null) {
            player.sendMessage(ColorUtil2.parseLegacy("&cEvento no encontrado."));
            return;
        }

        List<String> codes = new ArrayList<>(event.getCodes());
        int maxPage = Math.max(0, (int) Math.ceil((double) codes.size() / ITEMS_PER_PAGE) - 1);
        page = Math.max(0, Math.min(page, maxPage));

        Inventory inv = Bukkit.createInventory(
                new CodeCodeListHolder(eventName, page),
                54,
                ColorUtil2.parseLegacy("&e&lCodigos de &f" + eventName + " &8| Pagina " + (page + 1))
        );

        int start = page * ITEMS_PER_PAGE;
        int end = Math.min(start + ITEMS_PER_PAGE, codes.size());

        int slot = 0;
        for (int i = start; i < end; i++) {
            inv.setItem(slot++, createCodeItem(event, codes.get(i), manager));
        }

        fillEmpty(inv);

        inv.setItem(46, createEventInfo(event, manager));

        if (page > 0) {
            inv.setItem(45, createButton(Material.ARROW, "&ePagina anterior",
                    List.of("&7Ir a la pagina anterior.")));
        }

        inv.setItem(49, createButton(Material.ARROW, "&7&lVolver",
                List.of("&7Vuelve al editor del evento §f" + eventName + "§7.",
                        "&eClick -> Volver a la edicion")));

        if (page < maxPage) {
            inv.setItem(53, createButton(Material.ARROW, "&aSiguiente pagina",
                    List.of("&7Ir a la pagina siguiente.")));
        }

        player.openInventory(inv);
    }

    private ItemStack createEventInfo(EventCodeData event, EventCodeManager manager) {
        ItemStack item = new ItemStack(Material.BOOK);
        ItemMeta meta = item.getItemMeta();
        meta.displayName(ColorUtil2.parseLegacy("&6&l" + event.getEventName()));

        int uses = 0;
        for (String code : event.getCodes()) {
            uses += manager.getReusableCodeUses(code);
        }

        List<Component> lore = new ArrayList<>();
        lore.add(ColorUtil2.parseLegacy("&7Tipo: " + (event.isReusable() ? "&aReutilizable" : "&cPrivado")));
        if (event.isReusable()) {
            lore.add(ColorUtil2.parseLegacy("&7Usos registrados en total: &f" + uses));
            lore.add(ColorUtil2.parseLegacy("&7Capacidad default por codigo: &f"
                    + (event.getMaxUses() < 0 ? "Ilimitado" : event.getMaxUses())));
        }
        lore.add(ColorUtil2.parseLegacy(" "));
        lore.add(ColorUtil2.parseLegacy("&8· &eClick izquierdo&8 en un codigo reutilizable: cambiar su capacidad"));
        lore.add(ColorUtil2.parseLegacy("&8· &eClick derecho&8: habilitar/deshabilitar el codigo"));
        meta.lore(lore);
        item.setItemMeta(meta);
        return item;
    }

    private ItemStack createCodeItem(EventCodeData event, String code, EventCodeManager manager) {
        ItemStack item;
        ItemMeta meta;

        if (event.isReusable()) {
            int uses = manager.getReusableCodeUses(code);
            int cap = manager.getCodeCapacity(event, code);
            boolean disabled = manager.isCodeDisabled(code);
            int remaining = cap < 0 ? -1 : Math.max(0, cap - uses);
            boolean override = manager.hasCodeLimitOverride(code);

            if (disabled) {
                item = new ItemStack(Material.GRAY_DYE);
            } else if (cap >= 0 && remaining <= 0) {
                item = new ItemStack(Material.RED_WOOL);
            } else {
                item = new ItemStack(Material.BOOK);
            }
            meta = item.getItemMeta();
            meta.displayName(ColorUtil2.parseLegacy("&e&l" + code + (disabled ? " &c[DESHABILITADO]" : "")));

            List<Component> lore = new ArrayList<>();
            if (disabled) {
                lore.add(ColorUtil2.parseLegacy("&7Estado: &cDeshabilitado &8(no se puede canjear)"));
            } else if (cap < 0) {
                lore.add(ColorUtil2.parseLegacy("&7Estado: &aIlimitado &8(los jugadores siempre pueden canjear)"));
            } else if (remaining <= 0) {
                lore.add(ColorUtil2.parseLegacy("&7Estado: &cAgotado &8(ya se canjearon todos los usos)"));
            } else {
                lore.add(ColorUtil2.parseLegacy("&7Estado: &aDisponible &8(" + remaining + " de " + cap + ")"));
            }
            lore.add(ColorUtil2.parseLegacy("&7Jugadores que ya lo canjearon: &f" + uses));
            lore.add(ColorUtil2.parseLegacy("&7Capacidad: &f" + (cap < 0 ? "∞ (ilimitado)" : cap)
                    + (override ? " &8(personalizada)" : " &8(default del evento)")));
            lore.add(ColorUtil2.parseLegacy("&7Disponibles para canjear: &f" + (remaining < 0 ? "∞" : remaining)));

            List<String> users = manager.getReusableCodeUsers(code);
            if (!users.isEmpty()) {
                lore.add(ColorUtil2.parseLegacy(" "));
                if (users.size() > 4) {
                    lore.add(ColorUtil2.parseLegacy("&8Ultimos usuarios: &f" + String.join("&7, &f", users.subList(users.size() - 4, users.size()))));
                } else {
                    lore.add(ColorUtil2.parseLegacy("&8Usuarios: &f" + String.join("&7, &f", users)));
                }
            } else {
                lore.add(ColorUtil2.parseLegacy(" "));
                lore.add(ColorUtil2.parseLegacy("&8Aun no lo ha canjeado nadie."));
            }

            lore.add(ColorUtil2.parseLegacy(" "));
            lore.add(ColorUtil2.parseLegacy("&eClick izquierdo &8-> &eCambiar capacidad"));
            lore.add(ColorUtil2.parseLegacy("&eClick derecho &8-> &eHabilitar/Deshabilitar codigo"));
            meta.lore(lore);
        } else {
            boolean disabled = manager.isCodeDisabled(code);
            item = new ItemStack(disabled ? Material.GRAY_DYE : Material.PAPER);
            meta = item.getItemMeta();
            meta.displayName(ColorUtil2.parseLegacy("&e&l" + code + (disabled ? " &c[DESHABILITADO]" : "")));

            List<Component> lore = new ArrayList<>();
            lore.add(ColorUtil2.parseLegacy("&7Tipo: &cPrivado &8(codigo individual)"));
            lore.add(ColorUtil2.parseLegacy("&7Estado: " + (disabled ? "&cDeshabilitado" : "&aActivo")));
            lore.add(ColorUtil2.parseLegacy("&7Se consume al canjearlo para el jugador que lo tenga."));
            lore.add(ColorUtil2.parseLegacy(" "));
            lore.add(ColorUtil2.parseLegacy("&eClick derecho &8-> &eHabilitar/Deshabilitar codigo"));
            meta.lore(lore);
        }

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