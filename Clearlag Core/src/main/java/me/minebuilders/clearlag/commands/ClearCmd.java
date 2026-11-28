package me.minebuilders.clearlag.commands;

import me.minebuilders.clearlag.Clearlag;
import me.minebuilders.clearlag.annotations.AutoWire;
import me.minebuilders.clearlag.language.LanguageValue;
import me.minebuilders.clearlag.language.messages.Message;
import me.minebuilders.clearlag.managers.EntityManager;
import me.minebuilders.clearlag.modules.CommandModule;
import org.bukkit.Bukkit;
import org.bukkit.World;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.*;
import org.bukkit.entity.Villager.Profession;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public class ClearCmd extends CommandModule {

    @AutoWire
    private EntityManager entityManager;

    @LanguageValue(key = "command.clear.message")
    private Message clearMessage;

    public ClearCmd() {
        argLength = -1;
        usage = "[items|mobs|villagers|xp|other|all]";
    }

    @Override
    protected void run(CommandSender sender, String[] args) {
        String category = args.length == 0 ? "items" : args[0].toLowerCase(Locale.ROOT);
        if (args.length > 1 || !List.of("items", "mobs", "villagers", "xp", "other", "all").contains(category)) {
            sender.sendMessage("§cUsage: /lagg clear [items|mobs|villagers|xp|other|all]");
            return;
        }

        int removed = 0;
        for (World world : Bukkit.getWorlds()) {
            List<Entity> selected = new ArrayList<>();
            for (Entity entity : world.getEntities()) {
                if (shouldRemove(entity, category)) selected.add(entity);
            }
            if (!selected.isEmpty()) removed += entityManager.removeEntities(selected, world);
        }
        clearMessage.sendMessage(sender, removed);
    }

    private boolean shouldRemove(Entity entity, String category) {
        if (entity instanceof Player) return false;
        for (String protectedType : Clearlag.getInstance().getConfig().getStringList("manual-cleanup.protected-entity-types")) {
            if (entity.getType().name().equalsIgnoreCase(protectedType)) return false;
        }
        if (entity instanceof Tameable tameable && tameable.isTamed()) return false;
        if (entity instanceof ArmorStand) return false;
        if (entity instanceof Villager villager) {
            Profession profession = villager.getProfession();
            boolean protectedVillager = profession != Profession.NONE && profession != Profession.NITWIT;
            return !protectedVillager && (category.equals("villagers") || category.equals("all"));
        }

        boolean item = entity instanceof Item;
        boolean xp = entity instanceof ExperienceOrb;
        boolean mob = entity instanceof LivingEntity && !(entity instanceof ArmorStand) && !(entity instanceof Villager);
        boolean other = isOther(entity);

        switch (category) {
            case "items": return item;
            case "mobs": return mob;
            case "xp": return xp;
            case "other": return other;
            case "all": return item || xp || mob || other;
            default: return false;
        }
    }

    private boolean isOther(Entity entity) {
        return entity instanceof Projectile
                || entity instanceof FallingBlock
                || entity instanceof TNTPrimed
                || entity instanceof AreaEffectCloud
                || entity instanceof Firework;
    }
}
