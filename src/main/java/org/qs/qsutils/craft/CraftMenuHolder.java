package org.qs.qsutils.craft;

import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;

public class CraftMenuHolder implements InventoryHolder {

    public enum Type {
        MAIN,
        DETAIL
    }

    private final Type type;
    private final String recipeId;

    public CraftMenuHolder(Type type, String recipeId) {
        this.type = type;
        this.recipeId = recipeId;
    }

    public Type getType() {
        return type;
    }

    public String getRecipeId() {
        return recipeId;
    }

    @Override
    public Inventory getInventory() {
        return null;
    }
}
