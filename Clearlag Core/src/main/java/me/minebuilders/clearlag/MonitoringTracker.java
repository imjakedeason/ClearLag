package me.minebuilders.clearlag;

import com.sun.management.OperatingSystemMXBean;
import me.minebuilders.clearlag.annotations.AutoWire;
import me.minebuilders.clearlag.annotations.ConfigPath;
import me.minebuilders.clearlag.config.ConfigHandler;
import me.minebuilders.clearlag.modules.TaskModule;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;

import java.lang.management.GarbageCollectorMXBean;
import java.lang.management.ManagementFactory;
import java.lang.management.MemoryMXBean;
import java.lang.management.MemoryUsage;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import java.util.Locale;

/** Lightweight rolling server monitor. Samples metrics only; it never changes gameplay. */
@ConfigPath(path = "monitoring")
public class MonitoringTracker extends TaskModule {
    private final Deque<Sample> history = new ArrayDeque<>();
    private long previousGcCount;
    private long previousGcMillis;
    private int highMsptSamples;
    private int lowTpsSamples;
    private int highHeapSamples;
    private long lastMsptAlert;
    private long lastTpsAlert;
    private long lastHeapAlert;
    private volatile Sample latest;
    private MonitoringStorage storage;
    private volatile boolean persistenceEnabled;

    @AutoWire private ConfigHandler configHandler;

    @Override
    protected int startTask() {
        configurePersistentHistory();
        long[] gc = readGcTotals();
        previousGcCount = gc[0];
        previousGcMillis = gc[1];
        return Bukkit.getScheduler().scheduleSyncRepeatingTask(Clearlag.getInstance(), this, getInterval(), getInterval());
    }

    @Override
    public int getInterval() {
        int configured = configHandler.getConfig().getInt("monitoring.sample-interval-ticks", 20);
        return Math.max(20, configured);
    }

    @Override
    public void run() {
        // Use Paper's native tick-time and TPS measurements instead of inferring MSPT
        // from a repeating task interval (which would report ~50 ms at a healthy 20 TPS).
        double mspt = Bukkit.getAverageTickTime();
        double[] paperTps = Bukkit.getTPS();
        double tps = paperTps.length == 0 ? -1.0 : paperTps[0];

        Runtime runtime = Runtime.getRuntime();
        long usedHeap = runtime.totalMemory() - runtime.freeMemory();
        long maxHeap = runtime.maxMemory();
        double heapPercent = maxHeap > 0 ? usedHeap * 100.0 / maxHeap : -1.0;
        long[] gc = readGcTotals();
        long gcCountDelta = Math.max(0L, gc[0] - previousGcCount);
        long gcMillisDelta = Math.max(0L, gc[1] - previousGcMillis);
        previousGcCount = gc[0];
        previousGcMillis = gc[1];

        double cpu = readCpuLoad();
        MemoryUsage nonHeap = ManagementFactory.getMemoryMXBean().getNonHeapMemoryUsage();
        long nonHeapUsed = nonHeap == null ? -1L : nonHeap.getUsed();
        long nonHeapCommitted = nonHeap == null ? -1L : nonHeap.getCommitted();
        int threadCount = ManagementFactory.getThreadMXBean().getThreadCount();
        int onlinePlayers = Bukkit.getOnlinePlayers().size();
        int worldCount = Bukkit.getWorlds().size();
        Sample sample = new Sample(System.currentTimeMillis(), mspt, tps, usedHeap, maxHeap,
                heapPercent, gcCountDelta, gcMillisDelta, cpu, nonHeapUsed, nonHeapCommitted,
                threadCount, onlinePlayers, worldCount, getInterval() * 50L);
        synchronized (history) {
            history.addLast(sample);
            int maxSamples = Math.max(60, Math.min(3600, configHandler.getConfig().getInt("monitoring.history-minutes", 60) * 60 * 20 / getInterval()));
            while (history.size() > maxSamples) history.removeFirst();
        }
        latest = sample;
        if (persistenceEnabled && storage != null) {
            MonitoringStorage activeStorage = storage;
            Bukkit.getScheduler().runTaskAsynchronously(Clearlag.getInstance(), () -> {
                try { activeStorage.save(sample); }
                catch (Exception ex) {
                    persistenceEnabled = false;
                    Clearlag.getInstance().getLogger().warning("Persistent monitor history disabled after a database write error: " + ex.getMessage());
                }
            });
        }
        evaluateAlerts(sample);
    }


    private void configurePersistentHistory() {
        if (!configHandler.getConfig().getBoolean("monitoring.persistence.enabled", false)) return;
        try {
            storage = new MonitoringStorage();
            int retentionDays = Math.max(1, Math.min(90, configHandler.getConfig().getInt("monitoring.persistence.retention-days", 7)));
            storage.open(new java.io.File(Clearlag.getInstance().getDataFolder(),
                    configHandler.getConfig().getString("monitoring.persistence.database-file", "monitoring.db")), retentionDays);
            long cutoff = System.currentTimeMillis() - Math.max(1, Math.min(60, configHandler.getConfig().getInt("monitoring.history-minutes", 60))) * 60_000L;
            synchronized (history) {
                history.addAll(storage.loadSince(cutoff));
                int maxSamples = Math.max(60, Math.min(3600, configHandler.getConfig().getInt("monitoring.history-minutes", 60) * 60 * 20 / getInterval()));
                while (history.size() > maxSamples) history.removeFirst();
            }
            persistenceEnabled = true;
            Clearlag.getInstance().getLogger().info("Persistent monitoring history enabled (SQLite, " + retentionDays + " day retention).");
        } catch (Exception ex) {
            persistenceEnabled = false;
            if (storage != null) storage.close();
            storage = null;
            Clearlag.getInstance().getLogger().warning("Could not enable persistent monitor history; continuing with in-memory history: " + ex.getMessage());
        }
    }

    public boolean isPersistenceEnabled() { return persistenceEnabled; }

    private long[] readGcTotals() {
        long count = 0L, millis = 0L;
        for (GarbageCollectorMXBean bean : ManagementFactory.getGarbageCollectorMXBeans()) {
            if (bean.getCollectionCount() >= 0) count += bean.getCollectionCount();
            if (bean.getCollectionTime() >= 0) millis += bean.getCollectionTime();
        }
        return new long[]{count, millis};
    }

    private double readCpuLoad() {
        try {
            java.lang.management.OperatingSystemMXBean bean = ManagementFactory.getOperatingSystemMXBean();
            if (bean instanceof OperatingSystemMXBean extended) {
                double value = extended.getCpuLoad();
                return value >= 0.0 ? value * 100.0 : -1.0;
            }
        } catch (Throwable ignored) { }
        return -1.0;
    }

    private void evaluateAlerts(Sample sample) {
        if (!configHandler.getConfig().getBoolean("monitoring.alerts.enabled", true)) return;
        double msptLimit = configHandler.getConfig().getDouble("monitoring.alerts.mspt-threshold", 50.0);
        double tpsLimit = configHandler.getConfig().getDouble("monitoring.alerts.tps-threshold", 18.0);
        double heapLimit = configHandler.getConfig().getDouble("monitoring.alerts.heap-percent-threshold", 85.0);
        long now = sample.timestamp;
        highMsptSamples = sample.mspt >= msptLimit ? highMsptSamples + 1 : 0;
        lowTpsSamples = sample.tps >= 0 && sample.tps <= tpsLimit ? lowTpsSamples + 1 : 0;
        highHeapSamples = sample.heapPercent >= heapLimit ? highHeapSamples + 1 : 0;
        if (highMsptSamples >= 3 && now - lastMsptAlert >= 60_000L) {
            alert("High server tick time: " + format(sample.mspt) + " ms MSPT (threshold " + format(msptLimit) + " ms).");
            lastMsptAlert = now;
        }
        if (lowTpsSamples >= 3 && now - lastTpsAlert >= 60_000L) {
            alert("Low server TPS: " + format(sample.tps) + " (threshold " + format(tpsLimit) + ").");
            lastTpsAlert = now;
        }
        if (highHeapSamples >= 3 && now - lastHeapAlert >= 60_000L) {
            alert("High JVM heap usage: " + format(sample.heapPercent) + "% (threshold " + format(heapLimit) + "%).");
            lastHeapAlert = now;
        }
    }

    private void alert(String message) {
        Clearlag.getInstance().getLogger().warning(message);
        for (Player player : Bukkit.getOnlinePlayers()) {
            if (player.hasPermission("lagg.monitor.alerts") || player.hasPermission("lagg.monitor")) {
                player.sendMessage("§c§l[ClearLag Alert] §e" + message);
            }
        }
    }

    public Sample getLatest() { return latest; }

    public List<Sample> getHistory(int minutes) {
        int maxMinutes = Math.max(1, Math.min(60, configHandler.getConfig().getInt("monitoring.history-minutes", 60)));
        long cutoff = System.currentTimeMillis() - Math.max(1, Math.min(maxMinutes, minutes)) * 60_000L;
        List<Sample> result = new ArrayList<>();
        synchronized (history) {
            for (Sample sample : history) if (sample.timestamp >= cutoff) result.add(sample);
        }
        return result;
    }

    public int getHistorySize() { synchronized (history) { return history.size(); } }

    public long getUptimeMillis() {
        return Math.max(0L, System.currentTimeMillis() - Clearlag.getInstance().getInitialBootTimestamp());
    }

    public static String format(double value) { return String.format(Locale.US, "%.1f", value); }

    @Override
    public void setDisabled() {
        super.setDisabled();
        synchronized (history) { history.clear(); }
        latest = null;
        if (storage != null) { storage.close(); storage = null; }
        persistenceEnabled = false;
    }

    public static final class Sample {
        public final long timestamp;
        public final double mspt, tps, heapPercent, cpuPercent;
        public final long usedHeap, maxHeap, gcCountDelta, gcMillisDelta;
        public final long nonHeapUsed, nonHeapCommitted, sampleIntervalMillis;
        public final int threadCount, onlinePlayers, worldCount;

        // Compatibility constructor for samples restored from the pre-4.0 SQLite schema.
        public Sample(long timestamp, double mspt, double tps, long usedHeap, long maxHeap,
                      double heapPercent, long gcCountDelta, long gcMillisDelta, double cpuPercent) {
            this(timestamp, mspt, tps, usedHeap, maxHeap, heapPercent, gcCountDelta,
                    gcMillisDelta, cpuPercent, -1L, -1L, -1, -1, -1, 1000L);
        }

        Sample(long timestamp, double mspt, double tps, long usedHeap, long maxHeap,
               double heapPercent, long gcCountDelta, long gcMillisDelta, double cpuPercent,
               long nonHeapUsed, long nonHeapCommitted, int threadCount, int onlinePlayers,
               int worldCount, long sampleIntervalMillis) {
            this.timestamp = timestamp; this.mspt = mspt; this.tps = tps;
            this.usedHeap = usedHeap; this.maxHeap = maxHeap; this.heapPercent = heapPercent;
            this.gcCountDelta = gcCountDelta; this.gcMillisDelta = gcMillisDelta; this.cpuPercent = cpuPercent;
            this.nonHeapUsed = nonHeapUsed; this.nonHeapCommitted = nonHeapCommitted;
            this.threadCount = threadCount; this.onlinePlayers = onlinePlayers; this.worldCount = worldCount;
            this.sampleIntervalMillis = Math.max(1L, sampleIntervalMillis);
        }
    }
}
