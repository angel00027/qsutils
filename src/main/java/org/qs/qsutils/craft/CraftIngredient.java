package org.qs.qsutils.craft;

import org.bukkit.inventory.ItemStack;

public class CraftIngredient {

    private final ItemStack required;
    private final boolean exact;
    private final int count;
    private final String raw;

    public CraftIngredient(ItemStack required, boolean exact, int count) {
        this(required, exact, count, null);
    }

    public CraftIngredient(ItemStack required, boolean exact, int count, String raw) {
        this.required = required;
        this.exact = exact;
        this.count = count;
        this.raw = raw;
    }

    public ItemStack getRequired() {
        return required;
    }

    public boolean isExact() {
        return exact;
    }

    public int getCount() {
        return count;
    }

    public String getRaw() {
        return raw;
    }
}