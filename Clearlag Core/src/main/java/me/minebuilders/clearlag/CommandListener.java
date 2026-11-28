package me.minebuilders.clearlag;

import me.minebuilders.clearlag.exceptions.WrongCommandArgumentException;
import me.minebuilders.clearlag.language.LanguageValue;
import me.minebuilders.clearlag.language.messages.Message;
import me.minebuilders.clearlag.language.messages.MessageTree;
import me.minebuilders.clearlag.modules.CommandModule;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.Bukkit;
import me.minebuilders.clearlag.modules.Module;

import java.util.Arrays;
import java.util.Collections;
import java.util.Locale;
import java.util.stream.Collectors;

import java.util.ArrayList;
import java.util.List;

public class CommandListener implements CommandExecutor, TabCompleter {

    @LanguageValue(key = "command.lagg.")
    private MessageTree lang;

    private final List<CommandModule> cmds = new ArrayList<CommandModule>();

    public CommandListener() {
        Clearlag.getInstance().getCommand("lagg").setExecutor(this);
        Clearlag.getInstance().getCommand("lagg").setTabCompleter(this);
    }


    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {

        final CommandModule enteredSubCommand = (args.length > 0 ? getCmd(args[0]) : null);

        if (enteredSubCommand == null) {

            final List<CommandModule> cmds = getUserCmds(sender);

            if (cmds.size() == 0) {

                lang.sendMessage("nopermission", sender);

                return false;
            }

            final Message helpLineMessage = lang.getMessage("helpline");

            lang.sendMessage("header", sender);

            for (CommandModule cmd : cmds) {
                helpLineMessage.sendMessage(sender, cmd.getDisplayName());
                if (cmd.getUsage() != null && !cmd.getUsage().trim().isEmpty()) {
                    // Keep the overview compact: optional arguments in [square brackets] are
                    // intentionally omitted here. Detailed syntax remains in the README.
                    String compactUsage = cmd.getUsage().replaceAll("\\[[^\\]]*\\]", "").trim();
                    sender.sendMessage("§8  Usage: §7/lagg " + cmd.getDisplayName()
                            + (compactUsage.isEmpty() ? "" : " " + compactUsage));
                }
            }

            lang.sendMessage("footer", sender);

        } else {

            try {
                enteredSubCommand.processCmd(sender, args);
            } catch (IllegalArgumentException e) {
                sender.sendMessage(e.getMessage());
            } catch (WrongCommandArgumentException e) {
                e.getError().sendMessage(sender, e.getReplacables());
            }
        }

        return true;
    }


    /**
     * Provides context-aware command suggestions for /lagg.
     * Suggestions are permission-filtered and only shown for valid argument positions.
     */
    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
        if (args.length == 1) {
            return filter(getUserCmds(sender).stream()
                    .map(CommandModule::getDisplayName)
                    .collect(java.util.stream.Collectors.toList()), args[0]);
        }

        if (args.length < 2) return Collections.emptyList();
        String sub = args[0].toLowerCase(Locale.ROOT);
        CommandModule selectedCommand = getCmd(sub);
        if (selectedCommand == null || !sender.hasPermission("lagg." + selectedCommand.getName())) {
            return Collections.emptyList();
        }
        String current = args[args.length - 1];
        List<String> suggestions = new ArrayList<>();

        switch (sub) {
            case "clear":
                if (args.length == 2) suggestions.addAll(Arrays.asList("items", "mobs", "villagers", "xp", "other", "all"));
                break;
            case "sampleticks":
                if (args.length == 3) suggestions.addAll(Arrays.asList("stats", "raw"));
                break;
            case "halt":
                if (args.length == 2) suggestions.addAll(Arrays.asList("on", "off"));
                break;
            case "check":
                if (sender.hasPermission("lagg.check")) {
                    for (org.bukkit.World world : Bukkit.getWorlds()) suggestions.add(world.getName());
                }
                break;
            case "tpchunk":
                if (args.length == 4 && sender.hasPermission("lagg.tpchunk")) {
                    for (org.bukkit.World world : Bukkit.getWorlds()) suggestions.add(world.getName());
                }
                break;
            case "profile":
                if (args.length == 3) suggestions.addAll(Arrays.asList("Redstone", "FlowingLiquid", "BlockUpdate", "EntitySpawn"));
                break;
            case "diagnostics":
                if (args.length == 2) suggestions.addAll(Arrays.asList("summary", "hoppers", "redstone", "chunks"));
                else if (args.length == 3 && Arrays.asList("summary", "hoppers", "redstone", "chunks").contains(args[1].toLowerCase(Locale.ROOT))) {
                    for (org.bukkit.World world : Bukkit.getWorlds()) suggestions.add(world.getName());
                }
                break;
            case "monitor":
                if (args.length == 2) suggestions.addAll(Arrays.asList("summary", "health", "dashboard", "history", "entities", "alerts"));
                else if (args.length == 3 && ("entities".equalsIgnoreCase(args[1]) || "dashboard".equalsIgnoreCase(args[1]))) {
                    for (org.bukkit.World world : Bukkit.getWorlds()) suggestions.add(world.getName());
                } else if (args.length == 3 && "history".equalsIgnoreCase(args[1])) {
                    suggestions.addAll(Arrays.asList("1", "5", "10", "15", "30", "60"));
                }
                break;
            case "admin":
                if (!sender.hasPermission("lagg.admin")) break;
                if (args.length == 2) suggestions.addAll(Arrays.asList("reload", "stop", "start", "list"));
                else if (args.length == 3 && Arrays.asList("reload", "stop", "start").contains(args[1].toLowerCase(Locale.ROOT))) {
                    for (Module module : Clearlag.getModules()) suggestions.add(module.getClass().getSimpleName());
                }
                break;
            default:
                // Numeric arguments (duration, tick count, radius, chunk coordinates) are entered by the user.
                break;
        }
        return filter(suggestions, current);
    }

    private List<String> filter(List<String> options, String input) {
        String prefix = input == null ? "" : input.toLowerCase(Locale.ROOT);
        return options.stream()
                .filter(option -> option != null && option.toLowerCase(Locale.ROOT).startsWith(prefix))
                .distinct()
                .sorted(String.CASE_INSENSITIVE_ORDER)
                .collect(Collectors.toList());
    }

    public void addCmd(CommandModule cmd) {
        cmds.add(cmd);
    }

    private CommandModule getCmd(String s) {
        s = s.toLowerCase();

        for (CommandModule cmd : cmds) {

            if (cmd != null && cmd.getDisplayName().equals(s)) {
                return cmd;
            }
        }

        return null;
    }

    private List<CommandModule> getUserCmds(CommandSender p) {

        List<CommandModule> mod = new ArrayList<CommandModule>();

        for (CommandModule cmd : cmds) {

            if (p.hasPermission("lagg." + cmd.getName())) {
                mod.add(cmd);
            }
        }

        return mod;
    }

}