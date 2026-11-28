package me.minebuilders.clearlag.integrations;

import me.clip.placeholderapi.expansion.PlaceholderExpansion;
import me.minebuilders.clearlag.Clearlag;
import me.minebuilders.clearlag.MonitoringTracker;
import org.bukkit.Bukkit;
import org.bukkit.OfflinePlayer;

import java.util.List;
import java.util.Locale;

/** PlaceholderAPI expansion: %clearlag_<key>%. */
public final class ClearLagExpansion extends PlaceholderExpansion {
    @Override public String getIdentifier() { return "clearlag"; }
    @Override public String getAuthor() { return "imjakedeason"; }
    @Override public String getVersion() { return Clearlag.getInstance().getDescription().getVersion(); }
    @Override public boolean persist() { return true; }

    @Override
    public String onRequest(OfflinePlayer player, String params) {
        if (params == null) return null;
        String key = params.toLowerCase(Locale.ROOT);
        MonitoringTracker tracker = (MonitoringTracker) Clearlag.getModule("MonitoringTracker");
        MonitoringTracker.Sample sample = tracker == null ? null : tracker.getLatest();
        return switch (key) {
            case "version" -> getVersion();
            case "online" -> Integer.toString(Bukkit.getOnlinePlayers().size());
            case "worlds" -> Integer.toString(Bukkit.getWorlds().size());
            case "uptime_seconds" -> tracker == null ? "0" : Long.toString(tracker.getUptimeMillis() / 1000L);
            case "uptime_minutes" -> tracker == null ? "0" : Long.toString(tracker.getUptimeMillis() / 60_000L);
            case "samples" -> tracker == null ? "0" : Integer.toString(tracker.getHistorySize());
            case "persistence" -> tracker != null && tracker.isPersistenceEnabled() ? "enabled" : "disabled";
            case "tps" -> sample == null ? "unavailable" : format(sample.tps);
            case "mspt" -> sample == null ? "unavailable" : format(sample.mspt);
            case "heap_used_mb" -> sample == null ? "unavailable" : Long.toString(sample.usedHeap / 1048576L);
            case "heap_max_mb" -> sample == null ? "unavailable" : Long.toString(sample.maxHeap / 1048576L);
            case "heap_percent" -> sample == null ? "unavailable" : format(sample.heapPercent);
            case "cpu_percent" -> sample == null || sample.cpuPercent < 0 ? "unavailable" : format(sample.cpuPercent);
            case "gc_count" -> sample == null ? "unavailable" : Long.toString(sample.gcCountDelta);
            case "gc_time_ms" -> sample == null ? "unavailable" : Long.toString(sample.gcMillisDelta);
            case "threads" -> sample == null ? "unavailable" : Integer.toString(sample.threadCount);
            case "health" -> health(tracker);
            default -> null;
        };
    }

    private String health(MonitoringTracker tracker) {
        if (tracker == null) return "unavailable";
        List<MonitoringTracker.Sample> samples = tracker.getHistory(5);
        if (samples.isEmpty()) return "starting";
        double avgMspt = samples.stream().mapToDouble(s -> s.mspt).average().orElse(0.0);
        double p95 = percentile(samples.stream().mapToDouble(s -> s.mspt).toArray(), 95);
        double avgTps = samples.stream().filter(s -> s.tps >= 0).mapToDouble(s -> s.tps).average().orElse(-1.0);
        if (p95 >= 100.0 || (avgTps >= 0 && avgTps < 15.0)) return "critical";
        if (avgMspt >= 50.0 || p95 >= 50.0 || (avgTps >= 0 && avgTps < 18.0)) return "degraded";
        return "healthy";
    }

    private double percentile(double[] values, double percentile) {
        if (values.length == 0) return -1.0;
        java.util.Arrays.sort(values);
        int index = (int) Math.ceil(percentile / 100.0 * values.length) - 1;
        return values[Math.max(0, Math.min(values.length - 1, index))];
    }

    private String format(double value) { return value < 0 ? "unavailable" : MonitoringTracker.format(value); }
}
