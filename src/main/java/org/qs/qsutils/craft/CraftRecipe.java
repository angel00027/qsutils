package org.qs.qsutils.craft;

import org.bukkit.inventory.ItemStack;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public class CraftRecipe {

    private final String id;
    private final String permission;
    private final double price;
    private final long timeSeconds;
    private final Map<Integer, CraftIngredient> ingredientSlots;
    private final List<CraftRequirement> requirements;
    private final ItemStack result;
    private final String resultRaw;
    private final boolean enabled;

    public CraftRecipe(String id, String permission, double price,
                       Map<Integer, CraftIngredient> ingredientSlots, ItemStack result) {
        this(id, permission, price, 0, ingredientSlots, new ArrayList<>(), result, null, true);
    }

    public CraftRecipe(String id, String permission, double price, long timeSeconds,
                       Map<Integer, CraftIngredient> ingredientSlots,
                       List<CraftRequirement> requirements,
                       ItemStack result, String resultRaw, boolean enabled) {
        this.id = id;
        this.permission = permission;
        this.price = price;
        this.timeSeconds = timeSeconds;
        this.ingredientSlots = ingredientSlots == null ? new LinkedHashMap<>() : ingredientSlots;
        this.requirements = requirements == null ? new ArrayList<>() : requirements;
        this.result = result;
        this.resultRaw = resultRaw;
        this.enabled = enabled;
    }

    public String getId() {
        return id;
    }

    public String getPermission() {
        return permission;
    }

    public double getPrice() {
        return price;
    }

    public long getTimeSeconds() {
        return timeSeconds;
    }

    public Map<Integer, CraftIngredient> getIngredientSlots() {
        return ingredientSlots;
    }

    public List<CraftIngredient> getIngredients() {
        return new ArrayList<>(ingredientSlots.values());
    }

    public List<CraftRequirement> getRequirements() {
        return requirements;
    }

    public ItemStack getResult() {
        return result;
    }

    public String getResultRaw() {
        return resultRaw;
    }

    public boolean isEnabled() {
        return enabled;
    }
}
