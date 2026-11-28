package me.minebuilders.clearlag.removetype;

import me.minebuilders.clearlag.annotations.ConfigPath;
import me.minebuilders.clearlag.annotations.ConfigValue;
import me.minebuilders.clearlag.config.ConfigValueType;
import me.minebuilders.clearlag.entities.EntityTable;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Item;

@ConfigPath(path = "auto-removal")
public class AutoClear extends LimitClear {

    @ConfigValue(valueType = ConfigValueType.ENTITY_TYPE_TABLE)
    private EntityTable removeEntities;

    @Override
    public boolean isRemovable(Entity e) {

        // Dropped items use the dedicated lifetime manager, never the legacy interval cleaner.
        if (e instanceof Item)
            return false;

        if (removeEntities.containsEntity(e))
            return true;

        return super.isRemovable(e);
    }

}