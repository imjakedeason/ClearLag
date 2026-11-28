package me.minebuilders.clearlag.commands;

import me.minebuilders.clearlag.UpdateChecker;
import me.minebuilders.clearlag.annotations.AutoWire;
import me.minebuilders.clearlag.modules.CommandModule;
import org.bukkit.command.CommandSender;

public final class VersionCmd extends CommandModule {
    @AutoWire private UpdateChecker updates;
    public VersionCmd() { name = "version"; argLength = 0; }
    @Override protected void run(CommandSender sender, String[] args) { updates.sendVersion(sender); }
}
