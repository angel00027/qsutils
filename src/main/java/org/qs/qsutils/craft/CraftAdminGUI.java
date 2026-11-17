package org.qs.qsutils.craft;

import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryCloseEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.event.player.AsyncPlayerChatEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;
import org.qs.qsutils.Qsutils;
import org.qs.qsutils.util.ColorUtil2;
import org.qs.qsutils.util.ItemSerializer;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;

public class CraftAdminGUI implements Listener {

    private static final String TITLE_MAIN = "&8&lAdmin de Crafteos";
    private static final String TITLE_EDIT = "&8&lEditar Receta";

    private static final int[] GRID = {
            10, 11, 12,
            19, 20, 21,
            28, 29, 30
    };

    private static final int SLOT_ARROW = 23;
    private static final int SLOT_RESULT = 24;
    private static final int SLOT_BACK = 45;
    private static final int SLOT_ID = 46;
    private static final int SLOT_PRICE = 47;
    private static final int SLOT_PERM = 48;
    private static final int SLOT_SAVE = 49;
    private static final int SLOT_TOGGLE = 50;
    private static final int SLOT_TIME = 51;
    private static final int SLOT_DELETE = 52;
    private static final int SLOT_REQ = 53;
    private static final int MAIN_SLOT_NEW = 49;
    private static final int MAIN_SLOT_RELOAD = 51;
    private static final int MAIN_SLOT_CLOSE = 53;

    private final Qsutils plugin;
    private final NamespacedKey recipeKey;
    private final NamespacedKey previewKey;
    private final Map<UUID, String> sessionRecipe = new HashMap<>();
    private final Map<UUID, Inventory> sessionInv = new HashMap<>();
    private final Map<UUID, String> pendingPrompt = new HashMap<>();

    public CraftAdminGUI(Qsutils plugin) {
        this.plugin = plugin;
        this.recipeKey = new NamespacedKey(plugin, "craft_admin_recipe");
        this.previewKey = new NamespacedKey(plugin, "craft_editor_preview");
    }

    // =========================================================
    // APERTURA
    // =========================================================
    public void openMain(Player player) {
        pendingPrompt.remove(player.getUniqueId());
        sessionRecipe.remove(player.getUniqueId());
        sessionInv.remove(player.getUniqueId());

        Inventory inv = Bukkit.createInventory(null, 54, ColorUtil2.parseLegacy(TITLE_MAIN));
        fill(inv, Material.BLACK_STAINED_GLASS_PANE, " ", false);

        RecipeManager manager = plugin.getRecipeManager();
        if (manager != null && manager.getRecipes() != null) {
            int slot = 0;
            for (CraftRecipe recipe : manager.getRecipes().values()) {
                if (slot >= 45) break;
                inv.setItem(slot, recipeButton(recipe));
                slot++;
            }
        }

        inv.setItem(MAIN_SLOT_NEW, item(Material.EMERALD, "&a&lCrear Receta",
                "&7Sostén el ITEM RESULTADO (en la mano o",
                "&7en el cursor) y haz clic para crear.",
                "",
                "&8El id se genera automáticamente."));

        inv.setItem(MAIN_SLOT_RELOAD, item(Material.CHEST, "&eGuardar y Recargar",
                "&7Recarga las recetas desde &8crafts.yml"));

        inv.setItem(MAIN_SLOT_CLOSE, item(Material.BARRIER, "&cCerrar"));

        player.openInventory(inv);
    }

    public void openEditor(Player player, String recipeId) {
        pendingPrompt.remove(player.getUniqueId());
        sessionRecipe.put(player.getUniqueId(), recipeId);

        Inventory inv = Bukkit.createInventory(null, 54, ColorUtil2.parseLegacy(TITLE_EDIT));
        populateEditor(inv, player, recipeId);
        sessionInv.put(player.getUniqueId(), inv);
        player.openInventory(inv);
    }

    private void populateEditor(Inventory inv, Player player, String recipeId) {
        for (int i = 0; i < inv.getSize(); i++) {
            inv.setItem(i, null);
        }
        fill(inv, Material.BLACK_STAINED_GLASS_PANE, " ", true);

        RecipeManager manager = plugin.getRecipeManager();
        String base = "recipes." + recipeId;

        // RESULTADO
        String rawResult = manager.getData().getString(base + ".result");
        ItemStack result = rawResult == null ? null : manager.buildItem(rawResult);
        if (result != null) {
            inv.setItem(SLOT_RESULT, preview(result));
        }

        inv.setItem(SLOT_ARROW, item(Material.ARROW, "&eResultado",
                "&7Arrastra los ingredientes a la cuadrícula",
                "&7y el resultado a la ranura de la derecha."));

        // INGREDIENTES (por posicion exacta en la cuadricula)
        CraftRecipe recipe = manager.getRecipe(recipeId);
        if (recipe != null) {
            for (Map.Entry<Integer, CraftIngredient> entry : recipe.getIngredientSlots().entrySet()) {
                int index = entry.getKey() == null ? -1 : entry.getKey();
                if (index < 0 || index >= GRID.length) continue;
                CraftIngredient ing = entry.getValue();
                if (ing == null || ing.getRequired() == null) continue;

                int remaining = Math.max(1, ing.getCount());
                int slot = index;
                while (remaining > 0 && slot < GRID.length) {
                    if (slot != index && inv.getItem(GRID[slot]) != null) break;
                    ItemStack icon = ing.getRequired().clone();
                    int amount = Math.min(64, remaining);
                    icon.setAmount(amount);
                    inv.setItem(GRID[slot], preview(icon));
                    remaining -= amount;
                    slot++;
                }
            }
        }

        // BOTONES
        inv.setItem(SLOT_BACK, item(Material.ARROW, "&eVolver",
                "&7Vuelve al menú principal"));

        inv.setItem(SLOT_ID, item(Material.PAPER, "&fID: &b" + recipeId,
                "&7Clic para cambiar el id (se escribe en el chat)"));

        double price = manager.getData().getDouble(base + ".price", 0);
        inv.setItem(SLOT_PRICE, item(Material.GOLD_INGOT, "&6Precio: &f" + price,
                "&7Clic para cambiar el precio (en el chat)",
                "&80 = gratis"));

        String perm = manager.getData().getString(base + ".permission", "");
        inv.setItem(SLOT_PERM, item(Material.NAME_TAG, "&7Permiso: &f"
                        + (perm.isEmpty() ? "&7Ninguno" : perm),
                "&7Clic para cambiar el permiso (en el chat)",
                "&8Escribe 'ninguno' para quitarlo"));

        inv.setItem(SLOT_SAVE, item(Material.CHEST, "&eGuardar y Recargar",
                "&7Guarda los cambios en &8crafts.yml"));

        boolean enabled = manager.getData().getBoolean(base + ".enabled", true);
        inv.setItem(SLOT_TOGGLE, item(enabled ? Material.LEVER : Material.REDSTONE_TORCH,
                enabled ? "&aActivada" : "&cDesactivada",
                "&7Clic para " + (enabled ? "desactivar" : "activar") + " la receta"));

        long time = manager.parseTime(manager.getData().get(base + ".time"));
        inv.setItem(SLOT_TIME, item(Material.CLOCK, "&eTiempo: &f"
                        + (time <= 0 ? "Inmediato" : CraftQueueManager.formatDuration(time * 1000L)),
                "&7Espera antes de poder reclamar.",
                "&7Clic para cambiarlo.",
                "&8Ej: 30, 5m, 1h 30m, 3d, 1mes, 1año"));

        inv.setItem(SLOT_DELETE, item(Material.BARRIER, "&cEliminar Receta",
                "&7Borra esta receta y la guarda"));

        // REQUISITOS (PlaceholderAPI)
        List<String> requirementLore = new ArrayList<>();
        if (recipe != null) {
            for (CraftRequirement req : recipe.getRequirements()) {
                requirementLore.add("&7- &f" + req.getRaw());
            }
        }
        requirementLore.add("");
        requirementLore.add("&7Formato: &f%placeholder% >= 10");
        requirementLore.add("&7Con texto: &fDescripción | %placeholder% >= 10");
        requirementLore.add("&8Ej: %statistic_mine_block:stone% >= 100");
        requirementLore.add("");
        requirementLore.add("&eClic izq: agregar (chat)");
        requirementLore.add("&cClic der: borrar todos");
        inv.setItem(SLOT_REQ, item(Material.WRITABLE_BOOK,
                "&dRequerimientos: &f" + (recipe == null ? 0 : recipe.getRequirements().size()),
                requirementLore.toArray(new String[0])));
    }

    // =========================================================
    // CLICKS
    // =========================================================
    @EventHandler(ignoreCancelled = true)
    public void onClick(InventoryClickEvent event) {
        if (!(event.getWhoClicked() instanceof Player player)) return;

        String viewTitle = event.getView().getTitle();
        boolean isEditor = viewTitle.equalsIgnoreCase(serialize(TITLE_EDIT));
        boolean isMain = viewTitle.equalsIgnoreCase(serialize(TITLE_MAIN));
        if (!isEditor && !isMain) return;

        int raw = event.getRawSlot();
        boolean topClick = event.getClickedInventory() == event.getView().getTopInventory();

        if (isMain) {
            event.setCancelled(true);
            if (topClick) handleMain(event, player);
            return;
        }

        // EDITOR: las ranuras de la cuadricula y el resultado son libres (drag & drop)
        if (topClick) {
            if (isEditable(raw)) return;
            event.setCancelled(true);
            handleEditorButton(raw, player, event);
            return;
        }

        if (event.getClick().isShiftClick() || event.getClick().isKeyboardClick()) {
            event.setCancelled(true);
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void onDrag(InventoryDragEvent event) {
        if (!(event.getWhoClicked() instanceof Player)) return;
        if (!event.getView().getTitle().equalsIgnoreCase(serialize(TITLE_EDIT))) return;
        for (int raw : event.getRawSlots()) {
            if (raw < 54 && !isEditable(raw)) {
                event.setCancelled(true);
                return;
            }
        }
    }

    private void handleMain(InventoryClickEvent event, Player player) {
        int slot = event.getRawSlot();
        RecipeManager manager = plugin.getRecipeManager();

        if (slot == MAIN_SLOT_NEW) {
            ItemStack held = heldItem(player, event);
            if (held == null) {
                player.sendMessage(ColorUtil2.parseLegacy("&cSostén el item resultado en la mano o el cursor."));
                return;
            }
            String id = nextId();
            String raw = "base64:" + ItemSerializer.toBase64(held.clone());

            manager.getData().set("recipes." + id + ".enabled", true);
            manager.getData().set("recipes." + id + ".permission", "");
            manager.getData().set("recipes." + id + ".price", 0.0);
            manager.getData().set("recipes." + id + ".time", 0);
            manager.getData().set("recipes." + id + ".result", raw);
            manager.getData().set("recipes." + id + ".ingredients", List.of());
            manager.saveAndReload();

            player.sendMessage(ColorUtil2.parseLegacy("&aReceta '&f" + id + "&a' creada."));
            openEditor(player, id);
            return;
        }

        if (slot == MAIN_SLOT_RELOAD) {
            manager.saveAndReload();
            player.sendMessage(ColorUtil2.parseLegacy("&aRecetas recargadas desde &8crafts.yml&a."));
            openMain(player);
            return;
        }

        if (slot == MAIN_SLOT_CLOSE) {
            player.closeInventory();
            return;
        }

        ItemStack clicked = event.getCurrentItem();
        if (clicked == null || !clicked.hasItemMeta()) return;

        String id = clicked.getItemMeta()
                .getPersistentDataContainer()
                .get(recipeKey, PersistentDataType.STRING);
        if (id == null) return;

        if (event.getClick().isRightClick()) {
            manager.getData().set("recipes." + id, null);
            manager.saveAndReload();
            player.sendMessage(ColorUtil2.parseLegacy("&cReceta '&f" + id + "&c' eliminada."));
            openMain(player);
        } else {
            openEditor(player, id);
        }
    }

    private void handleEditorButton(int slot, Player player, InventoryClickEvent event) {
        RecipeManager manager = plugin.getRecipeManager();
        String id = sessionRecipe.get(player.getUniqueId());
        if (id == null) {
            openMain(player);
            return;
        }
        String base = "recipes." + id;
        Inventory top = event.getView().getTopInventory();

        if (slot == SLOT_BACK) {
            flushEditor(player, top, id);
            openMain(player);
            return;
        }

        if (slot == SLOT_SAVE) {
            flushEditor(player, top, id);
            player.sendMessage(ColorUtil2.parseLegacy("&aRecetas guardadas en &8crafts.yml&a."));
            openEditor(player, id);
            return;
        }

        if (slot == SLOT_DELETE) {
            manager.getData().set(base, null);
            manager.saveAndReload();
            player.sendMessage(ColorUtil2.parseLegacy("&cReceta '&f" + id + "&c' eliminada."));
            openMain(player);
            return;
        }

        if (slot == SLOT_TOGGLE) {
            flushEditor(player, top, id);
            boolean was = manager.getData().getBoolean(base + ".enabled", true);
            manager.getData().set(base + ".enabled", !was);
            manager.saveAndReload();
            player.sendMessage(ColorUtil2.parseLegacy(!was ? "&aReceta activada." : "&cReceta desactivada."));
            openEditor(player, id);
            return;
        }

        if (slot == SLOT_ID) {
            flushEditor(player, top, id);
            askPrompt(player, id, "ID");
            return;
        }
        if (slot == SLOT_PRICE) {
            flushEditor(player, top, id);
            askPrompt(player, id, "PRICE");
            return;
        }
        if (slot == SLOT_PERM) {
            flushEditor(player, top, id);
            askPrompt(player, id, "PERM");
            return;
        }
        if (slot == SLOT_TIME) {
            flushEditor(player, top, id);
            askPrompt(player, id, "TIME");
            return;
        }

        if (slot == SLOT_REQ) {
            if (event.getClick().isRightClick()) {
                manager.getData().set(base + ".requirements", null);
                manager.saveAndReload();
                player.sendMessage(ColorUtil2.parseLegacy("&cRequerimientos borrados."));
                openEditor(player, id);
                return;
            }
            flushEditor(player, top, id);
            askPrompt(player, id, "REQ");
            return;
        }
    }

    // =========================================================
    // PROMPTS VIA CHAT
    // =========================================================
    private void askPrompt(Player player, String recipeId, String field) {
        pendingPrompt.put(player.getUniqueId(), field);
        sessionRecipe.put(player.getUniqueId(), recipeId);
        player.closeInventory();

        switch (field) {
            case "ID" -> player.sendMessage(ColorUtil2.parseLegacy("&eEscribe el nuevo id (o 'cancelar'):"));
            case "PRICE" -> player.sendMessage(ColorUtil2.parseLegacy("&eEscribe el precio (número) (o 'cancelar'):"));
            case "PERM" -> player.sendMessage(ColorUtil2.parseLegacy("&eEscribe el permiso (o 'ninguno', o 'cancelar'):"));
            case "TIME" -> player.sendMessage(ColorUtil2.parseLegacy(
                    "&eEscribe el tiempo, ej: &f30&e, &f5m&e, &f1h 30m&e, &f3d&e, &f1mes&e, &f1año&e" +
                            " &7(0 = inmediato)" + " &e(o 'cancelar'):"));
            case "REQ" -> player.sendMessage(ColorUtil2.parseLegacy(
                    "&eEscribe el requisito &7(placeholder/descripción)" +
                            " &econ operador y valor" +
                            " &8(ej: %statistic_mine_block:stone% >= 100" +
                            " o &fPica 100 piedra | %statistic_mine_block:stone% >= 100&8)" +
                            " (o 'cancelar'):"));
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void onChat(AsyncPlayerChatEvent event) {
        Player player = event.getPlayer();
        if (!pendingPrompt.containsKey(player.getUniqueId())) return;

        event.setCancelled(true);
        String message = event.getMessage().trim();
        UUID uuid = player.getUniqueId();

        Bukkit.getScheduler().runTask(plugin, () -> {
            String field = pendingPrompt.get(uuid);
            String id = sessionRecipe.get(uuid);
            if (field == null || id == null) return;

            if (message.equalsIgnoreCase("cancelar") || message.equalsIgnoreCase("cancel")) {
                pendingPrompt.remove(uuid);
                player.sendMessage(ColorUtil2.parseLegacy("&7Edición cancelada."));
                openEditor(player, id);
                return;
            }

            RecipeManager manager = plugin.getRecipeManager();
            switch (field) {
                case "ID" -> {
                    String newId = message.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9_]", "_");
                    if (newId.equals(id)) {
                        player.sendMessage(ColorUtil2.parseLegacy("&cEl id es el mismo."));
                    } else if (manager.getData().isSet("recipes." + newId)) {
                        player.sendMessage(ColorUtil2.parseLegacy("&cYa existe una receta con ese id."));
                    } else {
                        Object section = manager.getData().get("recipes." + id);
                        manager.getData().set("recipes." + newId, section);
                        manager.getData().set("recipes." + id, null);
                        manager.saveAndReload();
                        player.sendMessage(ColorUtil2.parseLegacy("&aId cambiado a '&f" + newId + "&a'."));
                        id = newId;
                    }
                    openEditor(player, id);
                }
                case "PRICE" -> {
                    try {
                        double price = Double.parseDouble(message.replace(',', '.'));
                        if (price < 0) throw new NumberFormatException();
                        manager.getData().set("recipes." + id + ".price", price);
                        manager.saveAndReload();
                        player.sendMessage(ColorUtil2.parseLegacy("&aPrecio fijado en &f" + price + "&a."));
                    } catch (NumberFormatException ex) {
                        player.sendMessage(ColorUtil2.parseLegacy("&cPrecio inválido, escribe un número."));
                    }
                    openEditor(player, id);
                }
                case "PERM" -> {
                    String perm = message.equalsIgnoreCase("ninguno")
                            || message.equalsIgnoreCase("none") ? "" : message;
                    manager.getData().set("recipes." + id + ".permission", perm);
                    manager.saveAndReload();
                    player.sendMessage(ColorUtil2.parseLegacy("&aPermiso fijado: &f"
                            + (perm.isEmpty() ? "ninguno" : perm) + "&a."));
                    openEditor(player, id);
                }
                case "TIME" -> {
                    long millis = CraftQueueManager.parseDurationToMillis(message);
                    if (millis < 0) {
                        player.sendMessage(ColorUtil2.parseLegacy(
                                "&cTiempo inválido. Ej: &f30&c, &f5m&c, &f1h 30m&c, &f3d&c, &f1mes&c, &f1año"));
                    } else {
                        long seconds = millis / 1000L;
                        manager.getData().set("recipes." + id + ".time", seconds);
                        manager.saveAndReload();
                        player.sendMessage(ColorUtil2.parseLegacy("&aTiempo fijado en &f"
                                + (seconds <= 0 ? "inmediato"
                                : CraftQueueManager.formatDuration(millis)) + "&a."));
                    }
                    openEditor(player, id);
                }
                case "REQ" -> {
                    CraftRequirement req = CraftRequirement.parse(message);
                    if (req == null) {
                        player.sendMessage(ColorUtil2.parseLegacy(
                                "&cRequisito inválido. Formato: &f%placeholder% >= 10"));
                    } else {
                        List<String> current = new ArrayList<>(
                                manager.getData().getStringList("recipes." + id + ".requirements"));
                        current.add(req.getRaw());
                        manager.getData().set("recipes." + id + ".requirements", current);
                        manager.saveAndReload();
                        player.sendMessage(ColorUtil2.parseLegacy("&aRequisito agregado."));
                    }
                    openEditor(player, id);
                }
            }

            pendingPrompt.remove(uuid);
        });
    }

    @EventHandler
    public void onClose(InventoryCloseEvent event) {
        if (!(event.getPlayer() instanceof Player player)) return;
        UUID uuid = player.getUniqueId();
        if (pendingPrompt.containsKey(uuid)) return;
        if (sessionInv.get(uuid) != event.getInventory()) return;
        String id = sessionRecipe.get(uuid);
        if (id == null) return;
        flushEditor(player, event.getInventory(), id);
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        UUID uuid = event.getPlayer().getUniqueId();
        sessionRecipe.remove(uuid);
        sessionInv.remove(uuid);
        pendingPrompt.remove(uuid);
    }

    // =========================================================
    // HELPERS
    // =========================================================
    private ItemStack heldItem(Player player, InventoryClickEvent event) {
        ItemStack cursor = event.getCursor();
        if (cursor != null && !cursor.getType().isAir()) {
            return cursor;
        }
        ItemStack hand = player.getInventory().getItemInMainHand();
        if (hand != null && !hand.getType().isAir()) {
            return hand;
        }
        return null;
    }

    private ItemStack recipeButton(CraftRecipe recipe) {
        ItemStack icon = recipe.getResult().clone();
        icon.setAmount(1);

        ItemMeta meta = icon.getItemMeta();
        if (meta == null) return icon;

        List<net.kyori.adventure.text.Component> lore = new ArrayList<>();
        lore.add(ColorUtil2.parseLegacy("&7Permiso: &f"
                + (recipe.getPermission().isEmpty() ? "Ninguno" : recipe.getPermission())));
        lore.add(ColorUtil2.parseLegacy("&6Precio: &f" + recipe.getPrice()));
        lore.add(ColorUtil2.parseLegacy("&7Ingredientes: &f" + recipe.getIngredients().size()));
        lore.add(ColorUtil2.parseLegacy("&7Tiempo: &f" + (recipe.getTimeSeconds() <= 0
                ? "Inmediato" : CraftQueueManager.formatDuration(recipe.getTimeSeconds() * 1000L))));
        lore.add(ColorUtil2.parseLegacy("&7Estado: " + (recipe.isEnabled() ? "&aActiva" : "&cDesactivada")));
        lore.add(ColorUtil2.parseLegacy(""));
        lore.add(ColorUtil2.parseLegacy("&eClic izq: editar"));
        lore.add(ColorUtil2.parseLegacy("&cClic der: eliminar"));

        meta.displayName(ColorUtil2.parseLegacy("&f" + recipe.getId()));
        meta.lore(lore);
        meta.getPersistentDataContainer().set(recipeKey, PersistentDataType.STRING, recipe.getId());
        icon.setItemMeta(meta);
        return icon;
    }

    private String nextId() {
        RecipeManager manager = plugin.getRecipeManager();
        int n = manager.getRecipes().size() + 1;
        String id = "receta_" + n;
        while (manager.getData().isSet("recipes." + id)) {
            n++;
            id = "receta_" + n;
        }
        return id;
    }

    private String serialize(String raw) {
        return LegacyComponentSerializer.legacySection().serialize(ColorUtil2.parseLegacy(raw));
    }

    private void fill(Inventory inv, Material material, String name, boolean skipEditableSlots) {
        ItemStack filler = item(material, name);
        for (int i = 0; i < inv.getSize(); i++) {
            if (skipEditableSlots && isEditable(i)) continue;
            if (inv.getItem(i) == null || inv.getItem(i).getType().isAir()) {
                inv.setItem(i, filler.clone());
            }
        }
    }

    private boolean isEditable(int slot) {
        if (slot == SLOT_RESULT) return true;
        for (int g : GRID) {
            if (g == slot) return true;
        }
        return false;
    }

    private ItemStack preview(ItemStack original) {
        ItemStack icon = original.clone();
        ItemMeta meta = icon.getItemMeta();
        if (meta != null) {
            meta.getPersistentDataContainer().set(previewKey, PersistentDataType.STRING, "1");
            icon.setItemMeta(meta);
        }
        return icon;
    }

    private boolean isPreview(ItemStack item) {
        if (item == null || !item.hasItemMeta()) return false;
        return item.getItemMeta().getPersistentDataContainer().has(previewKey, PersistentDataType.STRING);
    }

    private String toRaw(ItemStack item) {
        return "base64:" + ItemSerializer.toBase64(item.clone()) + ":" + item.getAmount();
    }

    private void flushEditor(Player player, Inventory inv, String id) {
        if (id == null || !sessionRecipe.containsKey(player.getUniqueId())) return;
        sessionRecipe.remove(player.getUniqueId());
        sessionInv.remove(player.getUniqueId());

        RecipeManager manager = plugin.getRecipeManager();
        String base = "recipes." + id;

        ItemStack result = inv.getItem(SLOT_RESULT);
        if (result == null || result.getType().isAir()) {
            manager.getData().set(base + ".result", null);
        } else {
            ItemStack clean = result.clone();
            ItemMeta meta = clean.getItemMeta();
            if (meta != null && meta.getPersistentDataContainer().has(previewKey, PersistentDataType.STRING)) {
                meta.getPersistentDataContainer().remove(previewKey);
                clean.setItemMeta(meta);
            }
            manager.getData().set(base + ".result", "base64:" + ItemSerializer.toBase64(clean));
        }

        manager.getData().set(base + ".ingredients", null);
        List<ItemStack> toReturn = new ArrayList<>();
        for (int i = 0; i < GRID.length; i++) {
            ItemStack it = inv.getItem(GRID[i]);
            if (it == null || it.getType().isAir()) continue;
            if (isPreview(it)) {
                ItemStack clean = it.clone();
                ItemMeta meta = clean.getItemMeta();
                if (meta != null) {
                    meta.getPersistentDataContainer().remove(previewKey);
                    clean.setItemMeta(meta);
                }
                manager.getData().set(base + ".ingredients." + i, toRaw(clean));
            } else {
                manager.getData().set(base + ".ingredients." + i, toRaw(it));
                toReturn.add(it.clone());
            }
        }

        for (int gridSlot : GRID) {
            inv.setItem(gridSlot, null);
        }
        inv.setItem(SLOT_RESULT, null);

        removePreviewFromInventory(player);
        for (ItemStack it : toReturn) {
            Map<Integer, ItemStack> left = player.getInventory().addItem(it);
            for (ItemStack drop : left.values()) {
                player.getWorld().dropItemNaturally(player.getLocation(), drop);
            }
        }

        manager.saveAndReload();
    }

    private void removePreviewFromInventory(Player player) {
        ItemStack[] contents = player.getInventory().getContents();
        for (int i = 0; i < contents.length; i++) {
            if (isPreview(contents[i])) {
                player.getInventory().setItem(i, null);
            }
        }
    }

    private ItemStack item(Material material, String name, String... lore) {
        ItemStack it = new ItemStack(material, 1);
        ItemMeta meta = it.getItemMeta();
        if (meta == null) return it;

        if (name != null) {
            meta.displayName(ColorUtil2.parseLegacy(name));
        }
        if (lore != null && lore.length > 0) {
            List<net.kyori.adventure.text.Component> lines = new ArrayList<>();
            for (String line : lore) {
                lines.add(ColorUtil2.parseLegacy(line));
            }
            meta.lore(lines);
        }
        it.setItemMeta(meta);
        return it;
    }
}