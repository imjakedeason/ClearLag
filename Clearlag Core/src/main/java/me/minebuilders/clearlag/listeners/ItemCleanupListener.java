package me.minebuilders.clearlag.listeners;

import me.minebuilders.clearlag.Clearlag;
import me.minebuilders.clearlag.annotations.ConfigPath;
import me.minebuilders.clearlag.modules.EventModule;
import me.minebuilders.clearlag.tasks.ItemCleanupTask;
import org.bukkit.entity.Item;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.entity.ItemSpawnEvent;
import org.bukkit.event.player.PlayerDropItemEvent;
import org.bukkit.persistence.PersistentDataType;

@ConfigPath(path = "item-cleanup")
public class ItemCleanupListener extends EventModule {

    private ItemCleanupTask cleanupTask;

    @Override
    public void setEnabled() {
        super.setEnabled();
        cleanupTask = (ItemCleanupTask) Clearlag.getModule("ItemCleanupTask");
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onItemSpawn(ItemSpawnEvent event) {
        Item item = event.getEntity();
        item.getPersistentDataContainer().set(cleanupTask.getSpawnedAtKey(), PersistentDataType.LONG, System.currentTimeMillis());
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onPlayerDrop(PlayerDropItemEvent event) {
        Item item = event.getItemDrop();
        long now = System.currentTimeMillis();
        item.getPersistentDataContainer().set(cleanupTask.getSpawnedAtKey(), PersistentDataType.LONG, now);
        item.getPersistentDataContainer().set(cleanupTask.getProtectedUntilKey(), PersistentDataType.LONG, now + cleanupTask.getProtectionMillis());
    }
}
