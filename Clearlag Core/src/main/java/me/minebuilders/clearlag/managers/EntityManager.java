package me.minebuilders.clearlag.managers;

import me.minebuilders.clearlag.annotations.ConfigValue;
import me.minebuilders.clearlag.events.EntityRemoveEvent;
import me.minebuilders.clearlag.modules.ClearModule;
import me.minebuilders.clearlag.modules.ClearlagModule;
import me.minebuilders.clearlag.annotations.AutoWire;
import me.minebuilders.clearlag.integrations.IntegrationManager;
import java.util.ArrayList;
import org.bukkit.Bukkit;
import org.bukkit.World;
import org.bukkit.entity.Entity;

import java.util.List;

public class EntityManager extends ClearlagModule {

    @AutoWire private IntegrationManager integrations;

    @ConfigValue(path = "settings.enable-api")
	private final boolean enabled = true;

	public int removeEntities(ClearModule mod) {
		int removed = 0;

		for (World w : Bukkit.getWorlds()) {
			removed += removeEntities(mod.getRemovables(w.getEntities(), w), w);
		}

		return removed;
	}

	public int removeEntities(List<Entity> removables, World w) {

        List<Entity> eligible = new ArrayList<>();
        for (Entity entity : removables) {
            if (integrations == null || !integrations.isProtected(entity)) eligible.add(entity);
        }

		EntityRemoveEvent et = new EntityRemoveEvent(eligible, w);

		if (enabled)
			Bukkit.getPluginManager().callEvent(et);

		for (Entity en : et.getEntityList())
			en.remove();

		return et.getEntityList().size();
	}
}