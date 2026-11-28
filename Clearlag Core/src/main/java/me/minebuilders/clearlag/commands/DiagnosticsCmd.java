package me.minebuilders.clearlag.commands;

import me.minebuilders.clearlag.DiagnosticsTracker;
import me.minebuilders.clearlag.annotations.AutoWire;
import me.minebuilders.clearlag.exceptions.WrongCommandArgumentException;
import me.minebuilders.clearlag.modules.CommandModule;
import org.bukkit.Bukkit;
import org.bukkit.ChatColor;
import org.bukkit.Chunk;
import org.bukkit.World;
import org.bukkit.block.BlockState;
import org.bukkit.block.Hopper;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Entity;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;

import java.util.*;
import java.util.stream.Collectors;

/** Read-only, on-demand diagnostics over already-loaded chunks. */
public class DiagnosticsCmd extends CommandModule {
    @AutoWire private DiagnosticsTracker tracker;

    public DiagnosticsCmd() {
        name = "diagnostics";
        argLength = 0;
    }

    @Override
    protected void run(CommandSender sender, String[] args) throws WrongCommandArgumentException {
        String mode = args.length == 0 ? "summary" : args[0].toLowerCase(Locale.ROOT);
        if (args.length > 2 || !Arrays.asList("summary", "hoppers", "redstone", "chunks").contains(mode)) {
            sender.sendMessage("§cUsage: /lagg diagnostics [summary|hoppers|redstone|chunks] [world]");
            return;
        }
        World world = null;
        if (args.length > 1) {
            world = Bukkit.getWorld(args[1]);
            if (world == null) {
                sender.sendMessage("§cUnknown world: §f" + args[1]);
                return;
            }
        }

        List<Chunk> chunks = collectLoadedChunks(world);
        sender.sendMessage("§5§m-------------- §d§lClearLag Diagnostics §5§m--------------");
        sender.sendMessage("§7Scope: §f" + (world == null ? "all worlds" : world.getName()) +
                " §8| §7Loaded chunks scanned: §f" + chunks.size());

        switch (mode) {
            case "hoppers" -> reportHoppers(sender, chunks);
            case "redstone" -> reportRedstone(sender, chunks);
            case "chunks" -> reportChunks(sender, chunks);
            default -> reportSummary(sender, chunks);
        }
        sender.sendMessage("§5§m--------------");
    }

    private List<Chunk> collectLoadedChunks(World selectedWorld) {
        List<Chunk> chunks = new ArrayList<>();
        if (selectedWorld != null) chunks.addAll(Arrays.asList(selectedWorld.getLoadedChunks()));
        else for (World world : Bukkit.getWorlds()) chunks.addAll(Arrays.asList(world.getLoadedChunks()));
        return chunks;
    }

    private void reportSummary(CommandSender sender, List<Chunk> chunks) {
        int entities = 0, items = 0, hoppers = 0, occupied = 0, spawners = 0;
        for (Chunk chunk : chunks) {
            entities += chunk.getEntities().length;
            for (Entity entity : chunk.getEntities()) if (entity instanceof org.bukkit.entity.Item) items++;
            for (BlockState state : chunk.getTileEntities()) {
                if (state instanceof Hopper hopper) {
                    hoppers++;
                    if (!hopper.getInventory().isEmpty()) occupied++;
                } else if (state instanceof org.bukkit.block.CreatureSpawner) spawners++;
            }
        }
        sender.sendMessage("§dEntities: §f" + entities + " §8| §dDropped item entities: §f" + items);
        sender.sendMessage("§dHoppers: §f" + hoppers + " §8(§aoccupied " + occupied + "§7 / §7empty " + (hoppers - occupied) + "§f)");
        sender.sendMessage("§dSpawner blocks: §f" + spawners);
        sender.sendMessage("§7Use §f/lagg diagnostics hoppers§7, §fredstone§7 or §fchunks §7for details.");
        sender.sendMessage("§8Activity counters cover the most recent 60 seconds since plugin startup.");
    }

    private void reportHoppers(CommandSender sender, List<Chunk> chunks) {
        Map<String, HopperStats> stats = new HashMap<>();
        int total = 0, occupied = 0;
        for (Chunk chunk : chunks) {
            int count = 0, filled = 0;
            for (BlockState state : chunk.getTileEntities()) if (state instanceof Hopper hopper) {
                count++;
                if (!hopper.getInventory().isEmpty()) filled++;
            }
            if (count > 0) {
                String key = key(chunk);
                stats.put(key, new HopperStats(count, filled, tracker.getHopperTransfers(key)));
                total += count;
                occupied += filled;
            }
        }
        sender.sendMessage("§dHopper blocks: §f" + total + " §8| §aoccupied: " + occupied + " §8| §7empty: " + (total - occupied));
        sender.sendMessage("§7Top hopper chunks (transfers counted in last 60 seconds):");
        stats.entrySet().stream().sorted(Comparator.<Map.Entry<String, HopperStats>>comparingLong(e -> e.getValue().transfers).reversed()
                        .thenComparing(Comparator.comparingInt((Map.Entry<String, HopperStats> e) -> e.getValue().count).reversed()))
                .limit(10).forEach(entry -> sender.sendMessage("§8- §f" + entry.getKey() + " §7hoppers: §d" + entry.getValue().count +
                        " §7occupied: §a" + entry.getValue().occupied + " §7transfers: §e" + entry.getValue().transfers));
        if (stats.isEmpty()) sender.sendMessage("§7No hoppers found in currently loaded chunks.");
        sender.sendMessage("§7Top individual hopper blocks by observed transfers (last 60s):");
        tracker.getHopperBlockHotspots().filter(e -> matchesLoadedChunk(e.getKey(), chunks))
                .limit(10).forEach(e -> sender.sendMessage("§8- §f" + e.getKey() + " §7transfers: §e" + e.getValue()));
        sender.sendMessage("§8Occupied/empty describes inventory contents, not whether a hopper is powered or currently transferring.");
    }

    private void reportRedstone(CommandSender sender, List<Chunk> chunks) {
        Map<String, Long> activity = new HashMap<>();
        for (Chunk chunk : chunks) {
            String key = key(chunk);
            long changes = tracker.getRedstoneChanges(key);
            if (changes > 0) activity.put(key, changes);
        }
        sender.sendMessage("§dRedstone signal changes observed in the last 60 seconds: §f" + activity.values().stream().mapToLong(Long::longValue).sum());
        sender.sendMessage("§7Top chunks by observed redstone signal changes:");
        activity.entrySet().stream().sorted(Map.Entry.<String, Long>comparingByValue().reversed()).limit(10)
                .forEach(entry -> sender.sendMessage("§8- §f" + entry.getKey() + " §7changes: §e" + entry.getValue()));
        sender.sendMessage("§7Top individual redstone blocks by observed changes:");
        tracker.getRedstoneBlockHotspots().filter(e -> worldMatchesChunkScope(e.getKey(), chunks)).limit(10)
                .forEach(e -> sender.sendMessage("§8- §f" + e.getKey() + " §7changes: §e" + e.getValue()));
        if (activity.isEmpty()) sender.sendMessage("§7No redstone changes observed in currently loaded chunks during this window.");
        sender.sendMessage("§8Diagnostics only: ClearLag does not throttle or modify redstone behaviour.");
    }

    private void reportChunks(CommandSender sender, List<Chunk> chunks) {
        sender.sendMessage("§7Top 10 loaded chunks by entity count:");
        chunks.stream().map(chunk -> Map.entry(chunk, chunk.getEntities().length))
                .sorted(Map.Entry.<Chunk, Integer>comparingByValue().reversed()).limit(10)
                .forEach(entry -> sender.sendMessage("§8- §f" + entry.getKey().getWorld().getName() + " §7chunk §f" +
                        entry.getKey().getX() + ", " + entry.getKey().getZ() + " §7entities: §d" + entry.getValue()));
        if (chunks.isEmpty()) sender.sendMessage("§7No loaded chunks found.");
    }

    private boolean worldMatchesChunkScope(String blockKey, List<Chunk> chunks) {
        return matchesLoadedChunk(blockKey, chunks);
    }
    private boolean matchesLoadedChunk(String blockKey, List<Chunk> chunks) {
        String[] parts = blockKey.split(":");
        if (parts.length < 4) return false;
        try {
            String worldName = String.join(":", Arrays.copyOf(parts, parts.length - 3));
            int blockX = Integer.parseInt(parts[parts.length - 3]);
            int blockZ = Integer.parseInt(parts[parts.length - 1]);
            return chunks.stream().anyMatch(chunk -> chunk.getWorld().getName().equals(worldName) &&
                    chunk.getX() == (blockX >> 4) && chunk.getZ() == (blockZ >> 4));
        } catch (NumberFormatException ignored) { return false; }
    }
    private String key(Chunk chunk) { return chunk.getWorld().getName() + ":" + chunk.getX() + ":" + chunk.getZ(); }
    private static final class HopperStats {
        final int count, occupied; final long transfers;
        HopperStats(int count, int occupied, long transfers) { this.count = count; this.occupied = occupied; this.transfers = transfers; }
    }
}
