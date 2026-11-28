package me.minebuilders.clearlag.listeners;

import me.minebuilders.clearlag.annotations.ConfigPath;
import me.minebuilders.clearlag.annotations.ConfigValue;
import me.minebuilders.clearlag.modules.EventModule;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Item;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.entity.ItemSpawnEvent;
import org.bukkit.inventory.ItemStack;

@ConfigPath(path = "item-merger")
public class ItemMergeListener extends EventModule {

    @ConfigValue
    private int radius;

    /**
     * Merge newly spawned item stacks using ItemStack#isSimilar, which compares
     * item metadata correctly (including components/data on modern versions).
     */
    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onItemDrop(ItemSpawnEvent event) {
        Item incoming = event.getEntity();
        ItemStack incomingStack = incoming.getItemStack();
        if (incomingStack.getAmount() <= 0 || radius <= 0) {
            return;
        }

        int remaining = incomingStack.getAmount();
        int maxStackSize = incomingStack.getMaxStackSize();

        for (Entity nearby : incoming.getNearbyEntities(radius, radius, radius)) {
            if (!(nearby instanceof Item existing) || existing.isDead()) {
                continue;
            }

            ItemStack existingStack = existing.getItemStack();
            if (!incomingStack.isSimilar(existingStack)) {
                continue;
            }

            int capacity = Math.max(0, maxStackSize - existingStack.getAmount());
            if (capacity == 0) {
                continue;
            }

            int moved = Math.min(capacity, remaining);
            existingStack.setAmount(existingStack.getAmount() + moved);
            existing.setItemStack(existingStack);
            remaining -= moved;

            if (remaining == 0) {
                event.setCancelled(true);
                return;
            }
        }

        incomingStack.setAmount(remaining);
        incoming.setItemStack(incomingStack);
    }
}
