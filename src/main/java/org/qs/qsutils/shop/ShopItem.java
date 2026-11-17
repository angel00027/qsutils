package org.qs.qsutils.shop;

import org.bukkit.Material;

import java.util.List;

public class ShopItem {

    private final String id;
    private final int slot;
    private final int price;
    private final Material material;
    private final String name;
    private final List<String> lore;
    private final List<String> actions;

    public ShopItem(String id, int slot, int price, Material material,
                    String name, List<String> lore, List<String> actions) {
        this.id = id;
        this.slot = slot;
        this.price = price;
        this.material = material;
        this.name = name;
        this.lore = lore;
        this.actions = actions;
    }

    public String getId() { return id; }
    public int getSlot() { return slot; }
    public int getPrice() { return price; }
    public Material getMaterial() { return material; }
    public String getName() { return name; }
    public List<String> getLore() { return lore; }
    public List<String> getActions() { return actions; }
}
