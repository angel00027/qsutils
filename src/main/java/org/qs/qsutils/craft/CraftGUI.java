package org.qs.qsutils.craft;

import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.persistence.PersistentDataType;
import org.qs.qsutils.Qsutils;
import org.qs.qsutils.util.ColorUtil2;
import org.qs.qsutils.util.ItemSerializer;

import java.util.HashMap;

public class CraftGUI implements Listener {

    private final Qsutils plugin;

    public CraftGUI(Qsutils plugin) {
        this.plugin = plugin;
        Bukkit.getScheduler().runTaskTimer(plugin, this::refreshOpeningMenus, 20L, 20L);
    }

    private void refreshOpeningMenus() {
        RecipeManager manager = plugin.getRecipeManager();
        if (manager == null) return;

        for (Player player : Bukkit.getOnlinePlayers()) {
            Inventory top = player.getOpenInventory().getTopInventory();
            if (!(top.getHolder() instanceof CraftMenuHolder holder)) continue;

            if (holder.getType() == CraftMenuHolder.Type.MAIN) {
                manager.renderMain(player, top);
            } else {
                CraftRecipe recipe = holder.getRecipeId() == null
                        ? null : manager.getRecipe(holder.getRecipeId());
                if (recipe == null) {
                    manager.openFor(player);
                } else {
                    manager.renderDetail(player, top, recipe);
                }
            }
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void onClick(InventoryClickEvent event) {
        if (!(event.getWhoClicked() instanceof Player player)) return;

        Inventory top = event.getView().getTopInventory();
        if (!(top.getHolder() instanceof CraftMenuHolder holder)) return;

        event.setCancelled(true);
        if (event.getClickedInventory() != top) return;

        RecipeManager manager = plugin.getRecipeManager();
        if (manager == null) return;

        if (holder.getType() == CraftMenuHolder.Type.MAIN) {
            ItemStack current = event.getCurrentItem();
            if (current == null || !current.hasItemMeta()) return;

            String id = current.getItemMeta()
                    .getPersistentDataContainer()
                    .get(manager.getRecipeKey(), PersistentDataType.STRING);
            if (id == null) return;

            CraftRecipe recipe = manager.getRecipe(id);
            if (recipe == null) return;

            manager.openDetail(player, recipe);
            return;
        }

        int slot = event.getRawSlot();
        if (slot == RecipeManager.SLOT_BACK) {
            manager.openFor(player);
            return;
        }

        if (slot == RecipeManager.SLOT_ACTION) {
            String id = holder.getRecipeId();
            CraftRecipe recipe = id == null ? null : manager.getRecipe(id);
            if (recipe == null) return;
            performCraft(player, recipe);
        }
    }

    private void performCraft(Player player, CraftRecipe recipe) {
        RecipeManager manager = plugin.getRecipeManager();
        CraftQueueManager queue = plugin.getCraftQueueManager();

        // 1) ¿Hay un crafteo en proceso para esta receta?
        if (queue != null) {
            CraftQueueManager.PendingCraft pending = queue.getPending(player.getUniqueId(), recipe.getId());
            if (pending != null) {
                long remaining = pending.getReadyAt() - System.currentTimeMillis();
                if (remaining > 0) {
                    String inProgress = manager.getMessage(
                                    "in-progress", "&eEn proceso: &f{time}")
                            .replace("{time}", CraftQueueManager.formatDuration(remaining));
                    sendMessage(player, inProgress);
                    return;
                }

                ItemStack claimed = ItemSerializer.fromBase64(pending.getResultBase64());
                if (claimed == null) {
                    queue.remove(pending);
                    manager.openDetail(player, recipe);
                    return;
                }

                if (!manager.hasRoom(player, claimed)) {
                    sendMessage(player, manager.getMessage(
                            "inventory-full",
                            "&cTu inventario está lleno. Libera un espacio para reclamar."));
                    manager.openDetail(player, recipe);
                    return;
                }

                queue.remove(pending);
                deliver(player, claimed);
                String claimedMsg = manager.getMessage(
                                "claimed", "&aReclamado: &f{result}")
                        .replace("{result}", manager.resultName(claimed))
                        .replace("{player}", player.getName());
                sendMessage(player, claimedMsg);
                manager.openDetail(player, recipe);
                return;
            }
        }

        ItemStack result = recipe.getResult().clone();

        // 2) Si la entrega es inmediata, comprobar espacio antes de consumir nada
        if (recipe.getTimeSeconds() <= 0 && !manager.hasRoom(player, result)) {
            sendMessage(player, manager.getMessage(
                    "inventory-full",
                    "&cTu inventario está lleno. Libera un espacio para craftear."));
            manager.openDetail(player, recipe);
            return;
        }

        // 3) Comprobar y consumir requisitos
        if (!manager.removeRequirements(player, recipe)) {
            sendMessage(player, manager.getMessage(
                    "no-requirements", "&cNo cumples los requisitos."));
            manager.openDetail(player, recipe);
            return;
        }

        // 4) Con tiempo: guardar en cola y reclamar despues
        if (recipe.getTimeSeconds() > 0 && queue != null) {
            long readyAt = System.currentTimeMillis() + recipe.getTimeSeconds() * 1000L;
            queue.start(player.getUniqueId(), recipe.getId(), readyAt, result);

            String started = manager.getMessage(
                            "started", "&aCrafteo iniciado. Estará listo en &f{time}&a.")
                    .replace("{result}", manager.resultName(result))
                    .replace("{time}", CraftQueueManager.formatDuration(recipe.getTimeSeconds() * 1000L))
                    .replace("{player}", player.getName());
            sendMessage(player, started);
            manager.openDetail(player, recipe);
            return;
        }

        // 5) Sin tiempo: entrega inmediata
        deliver(player, result);
        String msg = manager.getMessage(
                "crafted", "&aCrafteado: &f{result}");
        msg = msg.replace("{result}", manager.resultName(result))
                .replace("{player}", player.getName());
        sendMessage(player, msg);
        manager.openDetail(player, recipe);
    }

    private void deliver(Player player, ItemStack result) {
        HashMap<Integer, ItemStack> leftover = player.getInventory().addItem(result);
        if (!leftover.isEmpty()) {
            player.getWorld().dropItemNaturally(
                    player.getLocation().add(0.5, 0.5, 0.5),
                    leftover.get(0)
            );
        }
    }

    private void sendMessage(Player player, String raw) {
        if (raw == null || raw.isEmpty()) return;
        player.sendMessage(ColorUtil2.parseLegacy(raw));
    }
}
