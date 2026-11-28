package me.minebuilders.clearlag.integrations;

import me.minebuilders.clearlag.Clearlag;
import me.minebuilders.clearlag.modules.ClearlagModule;
import org.bukkit.Bukkit;
import org.bukkit.entity.Entity;
import org.bukkit.metadata.MetadataValue;

import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.List;

/** Optional plugin integrations. External APIs are isolated so absent plugins cannot prevent startup. */
public final class IntegrationManager extends ClearlagModule {
    private boolean placeholderApi;
    private boolean worldGuard;
    private boolean citizens;
    private boolean mythicMobs;
    // Deliberately Object: AutoWirer reflects over fields and must not resolve optional API classes.
    private Object expansion;

    @Override
    public void setEnabled() {
        super.setEnabled();
        var plugin = Clearlag.getInstance();
        var config = plugin.getConfig();
        placeholderApi = config.getBoolean("integrations.placeholderapi.enabled", true)
                && Bukkit.getPluginManager().isPluginEnabled("PlaceholderAPI");
        worldGuard = config.getBoolean("integrations.worldguard.enabled", true)
                && Bukkit.getPluginManager().isPluginEnabled("WorldGuard");
        citizens = config.getBoolean("integrations.citizens.enabled", true)
                && Bukkit.getPluginManager().isPluginEnabled("Citizens");
        mythicMobs = config.getBoolean("integrations.mythicmobs.enabled", true)
                && Bukkit.getPluginManager().isPluginEnabled("MythicMobs");

        if (placeholderApi) registerPlaceholderExpansion();
        logStatus("PlaceholderAPI", placeholderApi);
        logStatus("WorldGuard", worldGuard);
        logStatus("Citizens", citizens);
        logStatus("MythicMobs", mythicMobs);
    }

    private void registerPlaceholderExpansion() {
        try {
            Class<?> hook = Class.forName("me.minebuilders.clearlag.integrations.PlaceholderApiHook");
            expansion = hook.getMethod("register").invoke(null);
            Clearlag.getInstance().getLogger().info("PlaceholderAPI integration enabled (clearlag placeholders registered).");
        } catch (Throwable error) {
            placeholderApi = false;
            Clearlag.getInstance().getLogger().warning("Could not register PlaceholderAPI integration: " + rootMessage(error));
        }
    }

    private String rootMessage(Throwable error) {
        Throwable current = error;
        while (current.getCause() != null) current = current.getCause();
        return String.valueOf(current.getMessage());
    }

    private void logStatus(String name, boolean active) {
        Clearlag.getInstance().getLogger().info(name + " integration: " + (active ? "detected" : "not active"));
    }

    /** Returns true when an optional integration says this entity must be preserved. */
    public boolean isProtected(Entity entity) {
        if (entity == null || !isEnabled()) return false;
        var config = Clearlag.getInstance().getConfig();
        if (worldGuard && config.getBoolean("integrations.worldguard.protect-non-global-regions", true)
                && isInProtectedWorldGuardRegion(entity)) return true;
        if (citizens && config.getBoolean("integrations.citizens.protect-npcs", true) && isCitizensNpc(entity)) return true;
        return mythicMobs && config.getBoolean("integrations.mythicmobs.protect-custom-mobs", true) && isMythicMob(entity);
    }

    private boolean isInProtectedWorldGuardRegion(Entity entity) {
        try {
            Class<?> hook = Class.forName("me.minebuilders.clearlag.integrations.WorldGuardHook");
            Method method = hook.getMethod("isProtected", Entity.class, List.class);
            List<String> configured = Clearlag.getInstance().getConfig().getStringList("integrations.worldguard.region-ids");
            return Boolean.TRUE.equals(method.invoke(null, entity, configured));
        } catch (Throwable error) {
            Clearlag.getInstance().getLogger().fine("WorldGuard region lookup failed: " + rootMessage(error));
            return false;
        }
    }

    private boolean isCitizensNpc(Entity entity) {
        try {
            if (entity.hasMetadata("NPC")) {
                for (MetadataValue value : entity.getMetadata("NPC")) if (value.asBoolean()) return true;
            }
            Class<?> api = Class.forName("net.citizensnpcs.api.CitizensAPI");
            Object registry = api.getMethod("getNPCRegistry").invoke(null);
            for (Method method : registry.getClass().getMethods()) {
                if (method.getName().equals("isNPC") && method.getParameterCount() == 1
                        && method.getParameterTypes()[0].isAssignableFrom(entity.getClass())) {
                    return Boolean.TRUE.equals(method.invoke(registry, entity));
                }
            }
        } catch (Throwable error) {
            Clearlag.getInstance().getLogger().fine("Citizens NPC lookup failed: " + rootMessage(error));
        }
        return false;
    }

    private boolean isMythicMob(Entity entity) {
        try {
            Class<?> mythicBukkit = Class.forName("io.lumine.mythic.bukkit.MythicBukkit");
            Object instance = mythicBukkit.getMethod("inst").invoke(null);
            Object helper = mythicBukkit.getMethod("getAPIHelper").invoke(instance);
            for (Method method : helper.getClass().getMethods()) {
                if (method.getName().equals("isMythicMob") && method.getParameterCount() == 1
                        && method.getParameterTypes()[0].isAssignableFrom(entity.getClass())) {
                    return Boolean.TRUE.equals(method.invoke(helper, entity));
                }
            }
        } catch (Throwable error) {
            Clearlag.getInstance().getLogger().fine("MythicMobs lookup failed: " + rootMessage(error));
        }
        return false;
    }

    public List<String> getStatusLines() {
        List<String> lines = new ArrayList<>();
        lines.add("PlaceholderAPI: " + (placeholderApi ? "enabled" : "not active"));
        lines.add("WorldGuard: " + (worldGuard ? "enabled" : "not active"));
        lines.add("Citizens: " + (citizens ? "enabled" : "not active"));
        lines.add("MythicMobs: " + (mythicMobs ? "enabled" : "not active"));
        lines.add("Entity protection: WorldGuard regions, Citizens NPCs and MythicMobs entities when their integrations are active.");
        return lines;
    }

    @Override
    public void setDisabled() {
        if (expansion != null) {
            try {
                Class<?> hook = Class.forName("me.minebuilders.clearlag.integrations.PlaceholderApiHook");
                hook.getMethod("unregister", Object.class).invoke(null, expansion);
            } catch (Throwable ignored) { }
            expansion = null;
        }
        super.setDisabled();
    }
}
