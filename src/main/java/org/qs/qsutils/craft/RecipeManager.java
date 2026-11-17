package org.qs.qsutils.craft;

import me.clip.placeholderapi.PlaceholderAPI;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;
import org.qs.qsutils.Qsutils;
import org.qs.qsutils.util.ColorUtil2;
import org.qs.qsutils.util.ItemSerializer;

import java.io.File;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public class RecipeManager {

    private final Qsutils plugin;
    private final NamespacedKey recipeKey;
    private final Map<String, CraftRecipe> recipes = new LinkedHashMap<>();
    private final File craftsFile;
    private YamlConfiguration data = new YamlConfiguration();
    private String title;

    public static final int[] GRID_SLOTS = {
            10, 11, 12,
            19, 20, 21,
            28, 29, 30
    };
    public static final int SLOT_ARROW = 23;
    public static final int SLOT_RESULT = 24;
    public static final int SLOT_BACK = 45;
    public static final int SLOT_ACTION = 49;

    public RecipeManager(Qsutils plugin) {
        this.plugin = plugin;
        this.recipeKey = new NamespacedKey(plugin, "craft_recipe");
        this.craftsFile = new File(plugin.getDataFolder(), "crafts.yml");

        if (!craftsFile.exists()) {
            plugin.saveResource("crafts.yml", false);
        }

        reload();
    }

    public void reload() {
        data = YamlConfiguration.loadConfiguration(craftsFile);
        title = data.getString("title", "&8Crafteos");
        recipes.clear();

        ConfigurationSection cs = data.getConfigurationSection("recipes");
        if (cs == null) return;

        for (String key : cs.getKeys(false)) {
            String base = "recipes." + key;

            if (!data.contains(base + ".result")) continue;

            String permission = data.getString(base + ".permission", "");
            double price = data.getDouble(base + ".price", 0);
            long time = parseTime(data.get(base + ".time"));

            ItemStack result = buildItem(data.getString(base + ".result"));
            if (result == null) {
                plugin.getLogger().warning("[Craft] Resultado invalido en receta '" + key + "'.");
                continue;
            }

            Map<Integer, CraftIngredient> ingredients = loadIngredients(base, key);
            List<CraftRequirement> requirements = loadRequirements(base, key);

            recipes.put(key.toLowerCase(),
                    new CraftRecipe(key, permission, price, time, ingredients, requirements, result,
                            data.getString(base + ".result"), data.getBoolean(base + ".enabled", true)));
        }
    }

    public long parseTime(Object raw) {
        if (raw instanceof Number number) {
            return number.longValue();
        }
        if (raw instanceof String text) {
            long millis = CraftQueueManager.parseDurationToMillis(text);
            return millis < 0 ? 0 : millis / 1000L;
        }
        return 0;
    }

    private List<CraftRequirement> loadRequirements(String base, String recipeId) {
        List<CraftRequirement> list = new ArrayList<>();
        for (String raw : data.getStringList(base + ".requirements")) {
            CraftRequirement req = CraftRequirement.parse(raw);
            if (req == null) {
                plugin.getLogger().warning("[Craft] Requisito invalido en '" + recipeId + "': " + raw);
                continue;
            }
            list.add(req);
        }
        return list;
    }

    private Map<Integer, CraftIngredient> loadIngredients(String base, String recipeId) {
        Map<Integer, CraftIngredient> map = new LinkedHashMap<>();

        ConfigurationSection section = data.getConfigurationSection(base + ".ingredients");
        if (section != null) {
            List<String> keys = new ArrayList<>(section.getKeys(false));
            keys.sort(Comparator.comparingInt(RecipeManager::safeIndex));
            for (String k : keys) {
                int index = safeIndex(k);
                String raw = section.getString(k);
                CraftIngredient ing = parseIngredient(raw);
                if (ing == null) {
                    plugin.getLogger().warning("[Craft] Ingrediente invalido en '" + recipeId + "': " + raw);
                    continue;
                }
                map.put(index, ing);
            }
            return map;
        }

        int index = 0;
        for (String raw : data.getStringList(base + ".ingredients")) {
            CraftIngredient ing = parseIngredient(raw);
            if (ing == null) {
                plugin.getLogger().warning("[Craft] Ingrediente invalido en '" + recipeId + "': " + raw);
                continue;
            }
            map.put(index++, ing);
        }
        return map;
    }

    private static int safeIndex(String key) {
        try {
            return Integer.parseInt(key);
        } catch (NumberFormatException e) {
            return Integer.MAX_VALUE;
        }
    }

    public void saveAndReload() {
        try {
            data.save(craftsFile);
        } catch (Exception e) {
            e.printStackTrace();
        }
        reload();
    }

    // =========================================================
    // CONSTRUCCION DE ITEMS (resultados / ingredientes)
    // =========================================================
    public ItemStack buildItem(String raw) {
        if (raw == null) return null;
        String r = raw.trim();

        if (r.startsWith("base64:")) {
            return ItemSerializer.fromBase64(r.substring("base64:".length()));
        }
        if (r.startsWith("elevator:")) {
            return plugin.getElevatorManager().buildItem(r.substring("elevator:".length()));
        }
        if (r.startsWith("saved:")) {
            return plugin.getItemStorageManager().getItem(r.substring("saved:".length()));
        }
        try {
            return new ItemStack(Material.valueOf(r.toUpperCase().replace(" ", "_")));
        } catch (Exception e) {
            return null;
        }
    }

    public CraftIngredient parseIngredient(String raw) {
        if (raw == null) return null;
        String trimmed = raw.trim();
        String[] parts = trimmed.split(":");
        if (parts.length == 0) return null;

        String kind = parts[0].toLowerCase();
        int count = 1;

        try {
            count = Integer.parseInt(parts[parts.length - 1]);
        } catch (NumberFormatException ignored) {}
        if (count < 1) count = 1;

        if (kind.equals("saved") || kind.equals("elevator") || kind.equals("base64")) {
            if (parts.length < 2) return null;
            String payload = String.join(":", java.util.Arrays.copyOfRange(parts, 1, parts.length - 1));

            ItemStack item;
            switch (kind) {
                case "saved":
                    item = plugin.getItemStorageManager().getItem(payload);
                    break;
                case "elevator":
                    item = plugin.getElevatorManager().buildItem(payload);
                    break;
                default:
                    item = ItemSerializer.fromBase64(payload);
                    break;
            }

            if (item == null) return null;
            return new CraftIngredient(item, true, count, trimmed);
        }

        try {
            Material material = Material.valueOf(parts[0].toUpperCase().replace(" ", "_"));
            return new CraftIngredient(new ItemStack(material, 1), false, count, trimmed);
        } catch (Exception e) {
            return null;
        }
    }

    // =========================================================
    // GETTERS
    // =========================================================
    public CraftRecipe getRecipe(String id) {
        return recipes.get(id.toLowerCase());
    }

    public Map<String, CraftRecipe> getRecipes() {
        return recipes;
    }

    public String getTitle() {
        return title;
    }

    public NamespacedKey getRecipeKey() {
        return recipeKey;
    }

    public YamlConfiguration getData() {
        return data;
    }

    public String getMessage(String key, String def) {
        return data.getString("messages." + key, def);
    }

    // =========================================================
    // MENU (jugadores)
    // =========================================================
    public void openFor(Player player) {
        Inventory inv = Bukkit.createInventory(
                new CraftMenuHolder(CraftMenuHolder.Type.MAIN, null),
                54, ColorUtil2.parseLegacy(title));
        renderMain(player, inv);
        player.openInventory(inv);
    }

    public void renderMain(Player player, Inventory inv) {
        for (int i = 0; i < inv.getSize(); i++) {
            inv.setItem(i, null);
        }
        fill(inv, Material.BLACK_STAINED_GLASS_PANE, " ");

        int slot = 0;
        for (CraftRecipe recipe : recipes.values()) {
            boolean hasPending = plugin.getCraftQueueManager() != null
                    && plugin.getCraftQueueManager().getPending(player.getUniqueId(), recipe.getId()) != null;
            if (!recipe.isEnabled() && !hasPending) continue;
            if (slot >= 45) break;
            inv.setItem(slot, buildButton(recipe, player));
            slot++;
        }
    }

    // =========================================================
    // DETALLE DE RECETA (jugador)
    // =========================================================
    public void openDetail(Player player, CraftRecipe recipe) {
        Inventory inv = Bukkit.createInventory(
                new CraftMenuHolder(CraftMenuHolder.Type.DETAIL, recipe.getId()),
                54, ColorUtil2.parseLegacy("&8" + resultName(recipe.getResult())));
        renderDetail(player, inv, recipe);
        player.openInventory(inv);
    }

    public void renderDetail(Player player, Inventory inv, CraftRecipe recipe) {
        for (int i = 0; i < inv.getSize(); i++) {
            inv.setItem(i, null);
        }
        fill(inv, Material.BLACK_STAINED_GLASS_PANE, " ");

        for (Map.Entry<Integer, CraftIngredient> entry : recipe.getIngredientSlots().entrySet()) {
            int slot = gridSlot(entry.getKey());
            if (slot < 0) continue;
            inv.setItem(slot, ingredientIcon(player, entry.getValue()));
        }

        inv.setItem(SLOT_ARROW, item(Material.ARROW, "&eResultado",
                "&7Coloca los materiales en la cuadrícula."));

        inv.setItem(SLOT_RESULT, resultIcon(player, recipe));

        inv.setItem(SLOT_BACK, item(Material.ARROW, "&eVolver",
                "&7Vuelve al menú de crafteos"));

        CraftQueueManager queue = plugin.getCraftQueueManager();
        CraftQueueManager.PendingCraft pending = queue == null ? null
                : queue.getPending(player.getUniqueId(), recipe.getId());
        inv.setItem(SLOT_ACTION, actionIcon(player, recipe, pending));
    }

    private int gridSlot(int index) {
        if (index < 0 || index >= GRID_SLOTS.length) return -1;
        return GRID_SLOTS[index];
    }

    private ItemStack ingredientIcon(Player player, CraftIngredient ing) {
        ItemStack icon = ing.getRequired().clone();
        int need = Math.max(1, ing.getCount());
        icon.setAmount(Math.min(64, need));

        ItemMeta meta = icon.getItemMeta();
        if (meta == null) meta = Bukkit.getItemFactory().getItemMeta(icon.getType());
        if (meta == null) return icon;

        int owned = countAvailable(player, ing);
        boolean has = owned >= need;

        String name = itemName(icon);
        meta.displayName(ColorUtil2.parseLegacy(colorAndPlaceholders(player,
                (has ? "&a&m" : "&c") + name)));

        List<Component> lore = new ArrayList<>();
        lore.add(ColorUtil2.parseLegacy(has ? "&a✔ Lo tienes" : "&c✘ Te falta"));
        lore.add(ColorUtil2.parseLegacy(colorAndPlaceholders(player,
                "&7Tienes: &f" + owned + "&7/&f" + need)));
        meta.lore(lore);

        icon.setItemMeta(meta);
        return icon;
    }

    private ItemStack resultIcon(Player player, CraftRecipe recipe) {
        ItemStack icon = recipe.getResult().clone();
        ItemMeta meta = icon.getItemMeta();
        if (meta == null) return icon;

        List<Component> lore = new ArrayList<>();
        lore.add(ColorUtil2.parseLegacy("&7Resultado del crafteo"));
        meta.lore(lore);
        icon.setItemMeta(meta);
        return icon;
    }

    private ItemStack actionIcon(Player player, CraftRecipe recipe,
                                 CraftQueueManager.PendingCraft pending) {
        if (pending != null) {
            long remaining = pending.getReadyAt() - System.currentTimeMillis();
            if (remaining <= 0) {
                if (!hasRoom(player, recipe.getResult())) {
                    return item(Material.RED_STAINED_GLASS_PANE, "&c&lInventario lleno",
                            "&7Libera un espacio para reclamar tu",
                            "&f" + resultName(recipe.getResult()));
                }
                return item(Material.LIME_DYE, "&a&l¡Listo! Clic para reclamar",
                        "&7Reclama tu &f" + resultName(recipe.getResult()));
            }
            return item(Material.CLOCK, "&eEn proceso...",
                    "&7Listo en: &f" + CraftQueueManager.formatDuration(remaining));
        }

        if (!recipe.isEnabled()) {
            return item(Material.BARRIER, "&cReceta desactivada");
        }

        List<String> lore = new ArrayList<>();
        lore.add("&7Resultado:");

        if (recipe.getPrice() > 0) {
            lore.add("&6Precio: &f" + formatPrice(recipe.getPrice()));
        }

        if (recipe.getTimeSeconds() > 0) {
            lore.add("&7Tiempo: &f"
                    + CraftQueueManager.formatDuration(recipe.getTimeSeconds() * 1000L));
        }

        appendRequirementLore(lore, player, recipe);

        lore.add("");

        if (!hasRequirements(player, recipe)) {
            lore.add("&cNo cumples los requisitos");
            return item(Material.RED_STAINED_GLASS_PANE, "&c&lNo puedes craftear", lore.toArray(new String[0]));
        }

        lore.add("&eClic para craftear");
        return item(Material.CRAFTING_TABLE, "&a&lCraftear", lore.toArray(new String[0]));
    }

    private void appendRequirementLore(List<String> lore, Player player, CraftRecipe recipe) {
        List<CraftRequirement> requirements = recipe.getRequirements();
        if (requirements.isEmpty()) return;

        lore.add("");
        lore.add("&eRequisitos:");

        for (CraftRequirement req : requirements) {
            boolean ok = meetsRequirement(player, req);

            String label = req.getDescription() != null ? req.getDescription() : req.getPlaceholder();
            String resolvedLabel = resolvePlaceholder(player, label);
            if (resolvedLabel != null) label = resolvedLabel;

            String actual = resolvePlaceholder(player, req.getPlaceholder());
            if (actual == null || actual.trim().isEmpty()) actual = "?";

            String progress = req.getValue().isEmpty()
                    ? "&8(" + actual.trim() + ")"
                    : "&8(" + actual.trim() + "/" + req.getValue() + ")";

            lore.add((ok ? "&a✔ " : "&c✘ ") + "&7" + label + " " + progress);
        }
    }

    private void fill(Inventory inv, Material material, String name) {
        ItemStack filler = item(material, name);
        for (int i = 0; i < inv.getSize(); i++) {
            if (inv.getItem(i) == null || inv.getItem(i).getType().isAir()) {
                inv.setItem(i, filler.clone());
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
            List<Component> lines = new ArrayList<>();
            for (String line : lore) {
                lines.add(ColorUtil2.parseLegacy(line));
            }
            meta.lore(lines);
        }
        it.setItemMeta(meta);
        return it;
    }

    private ItemStack buildButton(CraftRecipe recipe, Player player) {
        ItemStack button = recipe.getResult().clone();
        button.setAmount(1);

        ItemMeta meta = button.getItemMeta();
        if (meta == null) return button;

        List<String> lore = new ArrayList<>();

        lore.add("");
        lore.add("&eMateriales:");
        for (CraftIngredient ing : recipe.getIngredients()) {
            boolean ok = countAvailable(player, ing) >= ing.getCount();
            lore.add((ok ? "&a✔ " : "&c✘ ") + "&7" + ing.getCount() + "x " + itemName(ing.getRequired()));
        }

        if (recipe.getPrice() > 0) {
            lore.add("");
            lore.add("&6Precio: &f" + formatPrice(recipe.getPrice()));
        }

        appendRequirementLore(lore, player, recipe);

        lore.add("");

        CraftQueueManager queue = plugin.getCraftQueueManager();
        CraftQueueManager.PendingCraft pending = queue == null ? null
                : queue.getPending(player.getUniqueId(), recipe.getId());

        if (pending != null) {
            long remaining = pending.getReadyAt() - System.currentTimeMillis();
            if (remaining <= 0) {
                lore.add(hasRoom(player, recipe.getResult())
                        ? "&a¡Listo! Clic para reclamar"
                        : "&cInventario lleno");
            } else {
                lore.add("&eEn proceso: &f" + CraftQueueManager.formatDuration(remaining));
            }
        } else {
            if (recipe.getTimeSeconds() > 0) {
                lore.add("&7Tiempo de espera: &f"
                        + CraftQueueManager.formatDuration(recipe.getTimeSeconds() * 1000L));
            }
            lore.add("&eClic para ver el crafteo");
        }

        meta.displayName(ColorUtil2.parseLegacy(colorAndPlaceholders(player, resultName(recipe.getResult()))));

        List<Component> processedLore = new ArrayList<>();
        for (String line : lore) {
            processedLore.add(ColorUtil2.parseLegacy(colorAndPlaceholders(player, line)));
        }
        meta.lore(processedLore);

        meta.getPersistentDataContainer().set(recipeKey, PersistentDataType.STRING, recipe.getId());
        button.setItemMeta(meta);

        return button;
    }

    public boolean hasRequirements(Player player, CraftRecipe recipe) {
        if (!recipe.isEnabled()) return false;

        if (recipe.getPermission() != null
                && !recipe.getPermission().isEmpty()
                && !player.hasPermission(recipe.getPermission())) {
            return false;
        }

        if (recipe.getPrice() > 0) {
            net.milkbowl.vault.economy.Economy econ = plugin.getEconomy();
            if (econ == null || !econ.has(player, recipe.getPrice())) return false;
        }

        for (CraftIngredient ing : recipe.getIngredients()) {
            if (countAvailable(player, ing) < ing.getCount()) return false;
        }

        for (CraftRequirement req : recipe.getRequirements()) {
            if (!meetsRequirement(player, req)) return false;
        }

        return true;
    }

    // =========================================================
    // REQUISITOS CON PLACEHOLDERAPI
    // =========================================================
    public boolean meetsRequirement(Player player, CraftRequirement req) {
        if (req == null) return true;

        String actualRaw = resolvePlaceholder(player, req.getPlaceholder());
        if (actualRaw == null) return false;
        actualRaw = actualRaw.trim();

        Double actual = parseNumber(actualRaw);
        Double target = parseNumber(req.getValue());
        String operator = req.getOperator();

        switch (operator) {
            case ">=":
                return actual != null && target != null && actual >= target;
            case "<=":
                return actual != null && target != null && actual <= target;
            case ">":
                return actual != null && target != null && actual > target;
            case "<":
                return actual != null && target != null && actual < target;
            case "==":
            case "=":
                if (actual != null && target != null) {
                    return actual.doubleValue() == target.doubleValue();
                }
                return actualRaw.equalsIgnoreCase(req.getValue());
            case "!=":
                if (actual != null && target != null) {
                    return actual.doubleValue() != target.doubleValue();
                }
                return !actualRaw.equalsIgnoreCase(req.getValue());
            case "truthy":
                return isTruthy(actualRaw);
            default:
                return false;
        }
    }

    private boolean isTruthy(String value) {
        if (value == null) return false;
        String v = value.trim().toLowerCase();
        if (v.isEmpty()) return false;

        if (v.equals("true") || v.equals("yes") || v.equals("si")
                || v.equals("on") || v.equals("1") || v.equals("allowed")
                || v.equals("enabled") || v.equals("permitido")) {
            return true;
        }
        if (v.equals("false") || v.equals("no") || v.equals("off")
                || v.equals("0") || v.equals("denied") || v.equals("disabled")) {
            return false;
        }
        return true;
    }

    public String resolvePlaceholder(Player player, String placeholder) {
        if (placeholder == null || placeholder.isEmpty()) return null;
        try {
            if (Bukkit.getPluginManager().isPluginEnabled("PlaceholderAPI")) {
                return PlaceholderAPI.setPlaceholders(player, placeholder);
            }
        } catch (Throwable ignored) {}
        return null;
    }

    private Double parseNumber(String value) {
        if (value == null) return null;
        String s = value.replace(",", "").replace(" ", "").trim();
        if (s.isEmpty()) return null;
        try {
            return Double.parseDouble(s);
        } catch (NumberFormatException e) {
            return null;
        }
    }

    public boolean removeRequirements(Player player, CraftRecipe recipe) {
        if (!hasRequirements(player, recipe)) return false;

        for (CraftIngredient ing : recipe.getIngredients()) {
            removeItems(player, ing);
        }

        if (recipe.getPrice() > 0) {
            net.milkbowl.vault.economy.Economy econ = plugin.getEconomy();
            if (econ != null) {
                econ.withdrawPlayer(player, recipe.getPrice());
            }
        }

        return true;
    }

    public boolean hasRoom(Player player, ItemStack item) {
        if (item == null || item.getType().isAir()) return true;

        int remaining = item.getAmount();
        int maxStack = Math.max(1, item.getMaxStackSize());

        for (ItemStack slot : player.getInventory().getStorageContents()) {
            if (slot == null || slot.getType().isAir()) {
                remaining -= maxStack;
            } else if (slot.isSimilar(item)) {
                remaining -= Math.max(0, maxStack - slot.getAmount());
            }
            if (remaining <= 0) return true;
        }

        return remaining <= 0;
    }

    public int countAvailable(Player player, CraftIngredient ing) {
        int total = 0;
        for (ItemStack it : player.getInventory().getStorageContents()) {
            if (it == null || it.getType().isAir()) continue;
            if (matches(it, ing)) total += it.getAmount();
        }
        return total;
    }

    private void removeItems(Player player, CraftIngredient ing) {
        int need = ing.getCount();
        ItemStack[] contents = player.getInventory().getStorageContents();

        for (int i = 0; i < contents.length && need > 0; i++) {
            ItemStack it = contents[i];
            if (it == null || !matches(it, ing)) continue;

            int remove = Math.min(it.getAmount(), need);
            if (it.getAmount() == remove) {
                player.getInventory().setItem(i, null);
            } else {
                it.setAmount(it.getAmount() - remove);
            }
            need -= remove;
        }
    }

    private boolean matches(ItemStack it, CraftIngredient ing) {
        return ing.isExact()
                ? it.isSimilar(ing.getRequired())
                : it.getType() == ing.getRequired().getType();
    }

    private String itemName(ItemStack item) {
        String custom = customName(item);
        return custom != null ? custom : vanillaName(item);
    }

    public String resultName(ItemStack item) {
        String custom = customName(item);
        return custom != null ? custom : vanillaName(item);
    }

    private String customName(ItemStack item) {
        if (item == null || item.getType().isAir() || !item.hasItemMeta()) return null;
        ItemMeta meta = item.getItemMeta();
        if (meta == null) return null;

        try {
            if (meta.hasDisplayName()) {
                return legacy().serialize(meta.displayName());
            }
        } catch (Throwable ignored) {}

        try {
            if (meta.hasItemName()) {
                return legacy().serialize(meta.itemName());
            }
        } catch (Throwable ignored) {}

        return null;
    }

    private String vanillaName(ItemStack item) {
        String name = item.getType().name().toLowerCase().replace('_', ' ');
        return Character.toUpperCase(name.charAt(0)) + name.substring(1);
    }

    private String formatPrice(double price) {
        net.milkbowl.vault.economy.Economy econ = plugin.getEconomy();
        if (econ != null) {
            try {
                return econ.format(price);
            } catch (Exception ignored) {}
        }
        return "$" + price;
    }

    private String colorAndPlaceholders(Player player, String text) {
        if (text == null) return "";
        try {
            if (Bukkit.getPluginManager().isPluginEnabled("PlaceholderAPI")) {
                return PlaceholderAPI.setPlaceholders(player, text);
            }
        } catch (Throwable ignored) {}
        return text;
    }

    private static LegacyComponentSerializer legacy() {
        return LegacyComponentSerializer.legacySection();
    }
}