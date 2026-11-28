package me.minebuilders.clearlag.commands;

import me.minebuilders.clearlag.UpdateChecker;
import me.minebuilders.clearlag.annotations.AutoWire;
import me.minebuilders.clearlag.modules.CommandModule;
import org.bukkit.command.CommandSender;

public final class UpdateCmd extends CommandModule {
    @AutoWire private UpdateChecker updates;
    public UpdateCmd() { name = "update"; argLength = 0; }
    @Override protected void run(CommandSender sender, String[] args) { updates.sendUpdate(sender); }
}
