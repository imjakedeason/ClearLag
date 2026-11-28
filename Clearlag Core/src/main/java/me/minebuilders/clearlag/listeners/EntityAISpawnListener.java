package me.minebuilders.clearlag.listeners;

import me.minebuilders.clearlag.Util;
import me.minebuilders.clearlag.annotations.AutoWire;
import me.minebuilders.clearlag.annotations.ConfigPath;
import me.minebuilders.clearlag.config.ConfigHandler;
import me.minebuilders.clearlag.modules.EventModule;
import org.bukkit.Bukkit;
import org.bukkit.attribute.Attribute;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.entity.EntityType;
import org.bukkit.entity.LivingEntity;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.entity.CreatureSpawnEvent;

import java.util.EnumMap;
import java.util.Map;

/**
 * Applies configured follow-range values through the supported Bukkit API.
 * This replaces the old CraftBukkit/NMS reflection implementation, which
 * depended on versioned server packages and stopped working on modern Paper.
 */
@ConfigPath(path = "mob-range")
public class EntityAISpawnListener extends EventModule {

    private final Map<EntityType, Double> mobRanges = new EnumMap<>(EntityType.class);

    @AutoWire
    private ConfigHandler configHandler;

    @Override
    public void setEnabled() {
        ConfigurationSection section = configHandler.getConfig().getConfigurationSection("mob-range");
        if (section == null) {
            Util.warning("The mob-range configuration section is missing; the mob-range module will remain disabled.");
            return;
        }

        mobRanges.clear();
        for (String key : section.getKeys(false)) {
            if ("enabled".equalsIgnoreCase(key)) {
                continue;
            }
            EntityType type = Util.getEntityTypeFromString(key);
            if (type == null) {
                Util.warning("Ignoring unknown entity type in mob-range: " + key);
                continue;
            }

            double range = section.getDouble(key);
            if (!Double.isFinite(range) || range <= 0.0D) {
                Util.warning("Ignoring invalid mob-range value for " + key + ": " + range);
                continue;
            }

            mobRanges.put(type, range);
        }

        super.setEnabled();

        // Apply the configured values to entities which already exist.
        Bukkit.getWorlds().forEach(world ->
                world.getLivingEntities().forEach(this::applyFollowRange));
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onCreatureSpawn(CreatureSpawnEvent event) {
        applyFollowRange(event.getEntity());
    }

    private void applyFollowRange(LivingEntity entity) {
        Double range = mobRanges.get(entity.getType());
        if (range == null) {
            return;
        }

        try {
            var attribute = entity.getAttribute(Attribute.FOLLOW_RANGE);
            if (attribute != null) {
                attribute.setBaseValue(range);
            }
        } catch (RuntimeException exception) {
            Util.warning("Could not set follow range for " + entity.getType() + ": " + exception.getMessage());
        }
    }
}
