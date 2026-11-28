package me.minebuilders.clearlag.tasks;

import me.minebuilders.clearlag.Clearlag;
import me.minebuilders.clearlag.annotations.ConfigPath;
import me.minebuilders.clearlag.modules.TaskModule;
import org.bukkit.Bukkit;
import org.bukkit.NamespacedKey;
import org.bukkit.World;
import org.bukkit.entity.Item;
import org.bukkit.persistence.PersistentDataType;

/**
 * Removes only dropped item entities after their configured wall-clock lifetime.
 * Timestamps are stored on the entity so they survive chunk unload/reload.
 */
@ConfigPath(path = "item-cleanup")
public class ItemCleanupTask extends TaskModule {

    private NamespacedKey spawnedAtKey;
    private NamespacedKey protectedUntilKey;
    private long lifetimeMillis;
    private long protectionMillis;

    @Override
    public void setEnabled() {
        super.setEnabled();
        spawnedAtKey = new NamespacedKey(Clearlag.getInstance(), "item_spawned_at");
        protectedUntilKey = new NamespacedKey(Clearlag.getInstance(), "item_protected_until");
        lifetimeMillis = Math.max(1, Clearlag.getInstance().getConfig().getLong("item-cleanup.lifetime-seconds", 300)) * 1000L;
        protectionMillis = Math.max(0, Clearlag.getInstance().getConfig().getLong("item-cleanup.player-drop-protection-seconds", 60)) * 1000L;
    }

    @Override
    public int getInterval() {
        return Math.max(20, Clearlag.getInstance().getConfig().getInt("item-cleanup.scan-interval-ticks", 100));
    }

    @Override
    public void run() {
        if (!isEnabled()) return;
        final long now = System.currentTimeMillis();
        for (World world : Bukkit.getWorlds()) {
            for (Item item : world.getEntitiesByClass(Item.class)) {
                if (!item.isValid() || item.isDead()) continue;
                long spawnedAt = item.getPersistentDataContainer().getOrDefault(spawnedAtKey, PersistentDataType.LONG, now);
                if (!item.getPersistentDataContainer().has(spawnedAtKey, PersistentDataType.LONG)) {
                    item.getPersistentDataContainer().set(spawnedAtKey, PersistentDataType.LONG, now);
                    spawnedAt = now;
                }
                long protectedUntil = item.getPersistentDataContainer().getOrDefault(protectedUntilKey, PersistentDataType.LONG, 0L);
                if (now >= protectedUntil && now - spawnedAt >= lifetimeMillis) {
                    item.remove();
                }
            }
        }
    }

    public NamespacedKey getSpawnedAtKey() { return spawnedAtKey; }
    public NamespacedKey getProtectedUntilKey() { return protectedUntilKey; }
    public long getProtectionMillis() { return protectionMillis; }
}
