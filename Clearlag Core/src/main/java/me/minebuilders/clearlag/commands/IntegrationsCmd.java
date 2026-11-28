package me.minebuilders.clearlag.commands;

import me.minebuilders.clearlag.annotations.AutoWire;
import me.minebuilders.clearlag.integrations.IntegrationManager;
import me.minebuilders.clearlag.modules.CommandModule;
import org.bukkit.command.CommandSender;

public final class IntegrationsCmd extends CommandModule {
    @AutoWire private IntegrationManager integrations;
    public IntegrationsCmd() { name = "integrations"; argLength = -1; }
    @Override protected void run(CommandSender sender, String[] args) {
        sender.sendMessage("§5--- §d§lClearLag Integrations §5---");
        if (integrations == null) {
            sender.sendMessage("§cIntegration manager is unavailable.");
            return;
        }
        for (String line : integrations.getStatusLines()) sender.sendMessage("§d" + line);
        sender.sendMessage("§7Configure optional hooks under integrations in config.yml.");
        sender.sendMessage("§5------------------------------");
    }
}
