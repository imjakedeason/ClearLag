package me.minebuilders.clearlag.commands;

import me.minebuilders.clearlag.MonitoringTracker;
import me.minebuilders.clearlag.DiagnosticsTracker;
import me.minebuilders.clearlag.annotations.AutoWire;
import me.minebuilders.clearlag.exceptions.WrongCommandArgumentException;
import me.minebuilders.clearlag.modules.CommandModule;
import org.bukkit.Bukkit;
import org.bukkit.Chunk;
import org.bukkit.World;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Item;
import org.bukkit.entity.LivingEntity;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/** Read-only monitoring command; history is retained in memory for up to one hour. */
public class MonitorCmd extends CommandModule {
    @AutoWire private MonitoringTracker monitor;
    @AutoWire private DiagnosticsTracker diagnostics;

    public MonitorCmd() { name = "monitor"; argLength = 0; }

    @Override
    protected void run(CommandSender sender, String[] args) throws WrongCommandArgumentException {
        String mode = args.length == 0 ? "summary" : args[0].toLowerCase(Locale.ROOT);
        if (args.length > 2 || !List.of("summary", "dashboard", "history", "entities", "alerts", "health").contains(mode)) {
            usage(sender); return;
        }
        switch (mode) {
            case "dashboard" -> showDashboard(sender, args);
            case "history" -> showHistory(sender, args);
            case "entities" -> showEntities(sender, args);
            case "alerts" -> showAlertSettings(sender);
            case "health" -> showHealth(sender);
            default -> showSummary(sender);
        }
    }

    private void showSummary(CommandSender sender) {
        MonitoringTracker.Sample s = monitor.getLatest();
        sender.sendMessage("§5§m-------------- §d§lClearLag Server Monitor §5§m--------------");
        sender.sendMessage("§7Uptime: §f" + duration(monitor.getUptimeMillis()) + " §8| §7Samples retained: §f" + monitor.getHistorySize());
        if (s == null) {
            sender.sendMessage("§eMonitoring is starting; the first sample will be available shortly.");
            return;
        }
        sender.sendMessage("§dTPS: §f" + number(s.tps) + " §8| §dMSPT: §f" + number(s.mspt) + " ms");
        sender.sendMessage("§dJVM heap: §f" + mb(s.usedHeap) + " / " + mb(s.maxHeap) + " MB §8(§f" + number(s.heapPercent) + "%§8)");
        sender.sendMessage("§dGC since previous sample: §f" + s.gcCountDelta + " collections, " + s.gcMillisDelta + " ms");
        sender.sendMessage("§dSystem CPU: §f" + (s.cpuPercent < 0 ? "unavailable" : number(s.cpuPercent) + "%"));
        sender.sendMessage("§dNon-heap memory: §f" + (s.nonHeapUsed < 0 ? "unavailable" : mb(s.nonHeapUsed) + " / " + mb(s.nonHeapCommitted) + " MB"));
        sender.sendMessage("§dThreads / players / worlds: §f" + s.threadCount + " / " + s.onlinePlayers + " / " + s.worldCount);
        sender.sendMessage("§dPersistent history: §f" + (monitor.isPersistenceEnabled() ? "SQLite enabled" : "disabled (in-memory only)"));
        sender.sendMessage("§7Use §f/lagg monitor health§7 for a server-health assessment.");
        sender.sendMessage("§7Use §f/lagg monitor history [minutes]§7 or §f/lagg monitor entities [world]§7.");
        sender.sendMessage("§8MSPT and TPS use Paper's native server metrics; CPU availability depends on the JVM/OS.");
        sender.sendMessage("§5§m--------------");
    }

    private void showHistory(CommandSender sender, String[] args) {
        int minutes = 5;
        if (args.length == 2) {
            try { minutes = Integer.parseInt(args[1]); }
            catch (NumberFormatException ex) { sender.sendMessage("§cMinutes must be a number between 1 and 60."); return; }
            int maxMinutes = Math.max(1, Math.min(60, me.minebuilders.clearlag.Clearlag.getInstance().getConfig().getInt("monitoring.history-minutes", 60)));
            if (minutes < 1 || minutes > maxMinutes) { sender.sendMessage("§cMinutes must be between 1 and " + maxMinutes + "."); return; }
        }
        List<MonitoringTracker.Sample> samples = monitor.getHistory(minutes);
        sender.sendMessage("§5§m-------------- §d§lClearLag Monitor History §5§m--------------");
        sender.sendMessage("§7Window: §f" + minutes + " minutes §8| §7Samples: §f" + samples.size());
        if (samples.isEmpty()) { sender.sendMessage("§eNo samples are available for this window yet."); return; }
        double avgMspt = samples.stream().mapToDouble(s -> s.mspt).average().orElse(0);
        double minMspt = samples.stream().mapToDouble(s -> s.mspt).min().orElse(0);
        double maxMspt = samples.stream().mapToDouble(s -> s.mspt).max().orElse(0);
        double p95Mspt = percentile(samples.stream().mapToDouble(s -> s.mspt).toArray(), 95);
        double p99Mspt = percentile(samples.stream().mapToDouble(s -> s.mspt).toArray(), 99);
        long slowSamples = samples.stream().filter(s -> s.mspt >= 50.0).count();
        double avgTps = samples.stream().filter(s -> s.tps >= 0).mapToDouble(s -> s.tps).average().orElse(-1);
        double avgHeap = samples.stream().mapToDouble(s -> s.heapPercent).average().orElse(-1);
        double maxHeap = samples.stream().mapToDouble(s -> s.heapPercent).max().orElse(-1);
        double avgCpu = samples.stream().filter(s -> s.cpuPercent >= 0).mapToDouble(s -> s.cpuPercent).average().orElse(-1);
        long gcCount = samples.stream().mapToLong(s -> s.gcCountDelta).sum();
        long gcMillis = samples.stream().mapToLong(s -> s.gcMillisDelta).sum();
        sender.sendMessage("§dSampled MSPT avg/min/max: §f" + number(avgMspt) + " / " + number(minMspt) + " / " + number(maxMspt));
        sender.sendMessage("§dSampled MSPT p95/p99: §f" + number(p95Mspt) + " / " + number(p99Mspt) + " ms §8| §dSamples ≥50 ms: §f" + slowSamples);
        sender.sendMessage("§dTPS average: §f" + number(avgTps));
        sender.sendMessage("§dHeap average/peak: §f" + number(avgHeap) + "% / " + number(maxHeap) + "%");
        sender.sendMessage("§dSystem CPU average: §f" + (avgCpu < 0 ? "unavailable" : number(avgCpu) + "%"));
        sender.sendMessage("§dGC during window: §f" + gcCount + " collections, " + gcMillis + " ms");
        sender.sendMessage("§8Persistent history: " + (monitor.isPersistenceEnabled() ? "SQLite enabled" : "disabled (in-memory only)"));
        sender.sendMessage("§5§m--------------");
    }


    private void showDashboard(CommandSender sender, String[] args) {
        World selected = null;
        if (args.length == 2) {
            selected = Bukkit.getWorld(args[1]);
            if (selected == null) { sender.sendMessage("§cUnknown world: §f" + args[1]); return; }
        }
        final World scopeWorld = selected;
        MonitoringTracker.Sample sample = monitor.getLatest();
        sender.sendMessage("§5§m-------------- §d§lClearLag Performance Dashboard §5§m--------------");
        sender.sendMessage("§7Scope: §f" + (selected == null ? "all worlds" : selected.getName()));
        if (sample == null) sender.sendMessage("§ePerformance sample is not available yet.");
        else {
            sender.sendMessage("§dTPS: §f" + number(sample.tps) + " §8| §dMSPT: §f" + number(sample.mspt) + " ms");
            sender.sendMessage("§dHeap: §f" + mb(sample.usedHeap) + " / " + mb(sample.maxHeap) + " MB §8(§f" + number(sample.heapPercent) + "%§8) §dCPU: §f" + (sample.cpuPercent < 0 ? "unavailable" : number(sample.cpuPercent) + "%"));
        }
        long entities = 0, chunks = 0;
        List<Chunk> loaded = new ArrayList<>();
        List<Map.Entry<Chunk, Integer>> chunkEntityCounts = new ArrayList<>();
        if (selected != null) loaded.addAll(Arrays.asList(selected.getLoadedChunks()));
        else for (World world : Bukkit.getWorlds()) loaded.addAll(Arrays.asList(world.getLoadedChunks()));
        for (Chunk chunk : loaded) {
            chunks++;
            int count = chunk.getEntities().length;
            entities += count;
            chunkEntityCounts.add(Map.entry(chunk, count));
        }
        sender.sendMessage("§dLoaded chunks: §f" + chunks + " §8| §dEntities: §f" + entities);
        sender.sendMessage("§dTop entity-heavy chunks:");
        chunkEntityCounts.stream().sorted(Map.Entry.<Chunk, Integer>comparingByValue().reversed()).limit(3)
                .forEach(entry -> sender.sendMessage("§8- §f" + entry.getKey().getWorld().getName() + " §7chunk §f" +
                        entry.getKey().getX() + ", " + entry.getKey().getZ() + " §7entities: §d" + entry.getValue()));
        sender.sendMessage("§dTop observed hopper blocks (last 60s):");
        diagnostics.getHopperBlockHotspots().filter(e -> scopeWorld == null || e.getKey().startsWith(scopeWorld.getName() + ":")).limit(3)
                .forEach(e -> sender.sendMessage("§8- §f" + e.getKey() + " §7transfers: §e" + e.getValue()));
        sender.sendMessage("§dTop observed redstone blocks (last 60s):");
        diagnostics.getRedstoneBlockHotspots().filter(e -> scopeWorld == null || e.getKey().startsWith(scopeWorld.getName() + ":")).limit(3)
                .forEach(e -> sender.sendMessage("§8- §f" + e.getKey() + " §7changes: §e" + e.getValue()));
        sender.sendMessage("§8Activity is observational only; no redstone or hopper behaviour is changed.");
        sender.sendMessage("§5§m--------------");
    }

    private void showEntities(CommandSender sender, String[] args) {
        World selected = null;
        if (args.length == 2) {
            selected = Bukkit.getWorld(args[1]);
            if (selected == null) { sender.sendMessage("§cUnknown world: §f" + args[1]); return; }
        }
        long chunks = 0, entities = 0, living = 0, items = 0;
        List<Chunk> loaded = new ArrayList<>();
        if (selected != null) loaded.addAll(Arrays.asList(selected.getLoadedChunks()));
        else for (World world : Bukkit.getWorlds()) loaded.addAll(Arrays.asList(world.getLoadedChunks()));
        for (Chunk chunk : loaded) {
            Entity[] inChunk = chunk.getEntities();
            chunks++;
            entities += inChunk.length;
            for (Entity entity : inChunk) {
                if (entity instanceof LivingEntity) living++;
                if (entity instanceof Item) items++;
            }
        }
        sender.sendMessage("§5§m-------------- §d§lClearLag Entity Snapshot §5§m--------------");
        sender.sendMessage("§7Scope: §f" + (selected == null ? "all worlds" : selected.getName()));
        sender.sendMessage("§dLoaded chunks: §f" + chunks + " §8| §dEntities: §f" + entities);
        sender.sendMessage("§dLiving entities: §f" + living + " §8| §dDropped item entities: §f" + items);
        sender.sendMessage("§8On-demand snapshot of loaded chunks only; no chunks are force-loaded.");
        sender.sendMessage("§5§m--------------");
    }

    private void showHealth(CommandSender sender) {
        List<MonitoringTracker.Sample> samples = monitor.getHistory(5);
        MonitoringTracker.Sample latest = monitor.getLatest();
        sender.sendMessage("§5§m-------------- §d§lClearLag Server Health §5§m--------------");
        if (latest == null || samples.isEmpty()) {
            sender.sendMessage("§eNot enough monitoring samples yet. Try again after a few seconds.");
            sender.sendMessage("§5§m--------------");
            return;
        }
        double avgMspt = samples.stream().mapToDouble(s -> s.mspt).average().orElse(0.0);
        double p95Mspt = percentile(samples.stream().mapToDouble(s -> s.mspt).toArray(), 95);
        double avgTps = samples.stream().filter(s -> s.tps >= 0).mapToDouble(s -> s.tps).average().orElse(-1.0);
        double peakHeap = samples.stream().mapToDouble(s -> s.heapPercent).max().orElse(-1.0);
        long gcMillis = samples.stream().mapToLong(s -> s.gcMillisDelta).sum();
        long observedMillis = samples.stream().mapToLong(s -> s.sampleIntervalMillis).sum();
        double gcShare = observedMillis <= 0 ? 0.0 : gcMillis * 100.0 / observedMillis;
        double avgCpu = samples.stream().filter(s -> s.cpuPercent >= 0).mapToDouble(s -> s.cpuPercent).average().orElse(-1.0);

        List<String> signals = new ArrayList<>();
        boolean critical = false;
        if (p95Mspt >= 100.0 || (avgTps >= 0 && avgTps < 15.0)) critical = true;
        if (avgMspt >= 50.0) signals.add("Sustained tick-time pressure: average MSPT is " + number(avgMspt) + ".");
        if (p95Mspt >= 50.0) signals.add("Frequent slow ticks: p95 MSPT is " + number(p95Mspt) + " ms.");
        if (avgTps >= 0 && avgTps < 18.0) signals.add("Average TPS is below 18.0.");
        if (peakHeap >= 85.0) signals.add("JVM heap reached " + number(peakHeap) + "%; check allocation patterns and GC behaviour.");
        if (gcShare >= 10.0) signals.add("GC time was approximately " + number(gcShare) + "% of the observation window.");
        if (avgCpu >= 90.0) signals.add("Average system CPU load is high (" + number(avgCpu) + "%).");

        String status = critical ? "§cCRITICAL" : signals.isEmpty() ? "§aHEALTHY" : "§eDEGRADED";
        sender.sendMessage("§7Status: " + status + " §8| §7Window: §f5 minutes §8| §7Samples: §f" + samples.size());
        sender.sendMessage("§dTick performance: §fTPS " + number(avgTps) + " §8| §fMSPT avg " + number(avgMspt) + " §8| §fp95 " + number(p95Mspt));
        sender.sendMessage("§dMemory: §fheap peak " + number(peakHeap) + "% §8| §fGC time share " + number(gcShare) + "%");
        sender.sendMessage("§dCurrent load: §f" + latest.onlinePlayers + " players §8| §f" + latest.threadCount + " JVM threads §8| §f" + latest.worldCount + " worlds");
        if (signals.isEmpty()) sender.sendMessage("§aNo configured health warning signals detected in this window.");
        else {
            sender.sendMessage("§dObserved pressure signals:");
            for (String signal : signals) sender.sendMessage("§8- §f" + signal);
        }
        sender.sendMessage("§8Percentiles describe monitor samples, not individual ticks. This is not a profiler or proof of root cause; use Spark/Paper profiling for attribution.");
        sender.sendMessage("§5§m--------------");
    }

    private double percentile(double[] values, double percentile) {
        if (values.length == 0) return -1.0;
        java.util.Arrays.sort(values);
        int index = (int) Math.ceil((percentile / 100.0) * values.length) - 1;
        return values[Math.max(0, Math.min(values.length - 1, index))];
    }

    private void showAlertSettings(CommandSender sender) {
        var config = org.bukkit.plugin.java.JavaPlugin.getPlugin(me.minebuilders.clearlag.Clearlag.class).getConfig();
        sender.sendMessage("§5§m-------------- §d§lClearLag Monitor Alerts §5§m--------------");
        sender.sendMessage("§7Enabled: §f" + config.getBoolean("monitoring.alerts.enabled", true));
        sender.sendMessage("§7MSPT threshold: §f" + config.getDouble("monitoring.alerts.mspt-threshold", 50.0) + " ms");
        sender.sendMessage("§7TPS threshold: §f" + config.getDouble("monitoring.alerts.tps-threshold", 18.0));
        sender.sendMessage("§7Heap threshold: §f" + config.getDouble("monitoring.alerts.heap-percent-threshold", 85.0) + "%");
        sender.sendMessage("§8Alerts require three consecutive samples and are rate-limited to once per minute per condition.");
        sender.sendMessage("§5§m--------------");
    }

    private void usage(CommandSender sender) {
        int maxMinutes = Math.max(1, Math.min(60, me.minebuilders.clearlag.Clearlag.getInstance().getConfig().getInt("monitoring.history-minutes", 60)));
        sender.sendMessage("§cUsage: /lagg monitor [summary|health|dashboard [world]|history [1-" + maxMinutes + "]|entities [world]|alerts]");
    }
    private String number(double value) { return value < 0 ? "unavailable" : MonitoringTracker.format(value); }
    private String mb(long bytes) { return Long.toString(bytes / 1024L / 1024L); }
    private String duration(long millis) {
        long seconds = millis / 1000L;
        long hours = seconds / 3600L; long minutes = (seconds % 3600L) / 60L; long remainder = seconds % 60L;
        return String.format(Locale.US, "%dh %dm %ds", hours, minutes, remainder);
    }
}
