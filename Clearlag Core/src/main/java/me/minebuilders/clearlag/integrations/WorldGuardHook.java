package me.minebuilders.clearlag.integrations;

import org.bukkit.entity.Entity;
import java.util.List;

/** Loaded reflectively only when WorldGuard is installed and enabled. */
public final class WorldGuardHook {
    private WorldGuardHook() { }
    public static boolean isProtected(Entity entity, List<String> configured) {
        try {
            com.sk89q.worldguard.protection.ApplicableRegionSet regions =
                    com.sk89q.worldguard.WorldGuard.getInstance().getPlatform().getRegionContainer()
                            .createQuery().getApplicableRegions(com.sk89q.worldedit.bukkit.BukkitAdapter.adapt(entity.getLocation()));
            for (com.sk89q.worldguard.protection.regions.ProtectedRegion region : regions) {
                String id = region.getId();
                if (id.equalsIgnoreCase("__global__")) continue;
                if (configured.isEmpty() || configured.stream().anyMatch(value -> value.equalsIgnoreCase(id))) return true;
            }
        } catch (Throwable ignored) {
            // Fail open: an optional integration must never block normal server operation.
        }
        return false;
    }
}
