package me.minebuilders.clearlag;

import java.io.File;
import java.sql.*;
import java.util.ArrayList;
import java.util.List;

/** Small SQLite store for optional persistent monitor history. All access is synchronized. */
public final class MonitoringStorage {
    private Connection connection;

    public synchronized void open(File file, int retentionDays) throws SQLException {
        if (connection != null && !connection.isClosed()) return;
        File parent = file.getParentFile();
        if (parent != null && !parent.exists() && !parent.mkdirs()) {
            throw new SQLException("Could not create monitoring data directory: " + parent);
        }
        connection = DriverManager.getConnection("jdbc:sqlite:" + file.getAbsolutePath());
        try (Statement statement = connection.createStatement()) {
            statement.execute("PRAGMA journal_mode=WAL");
            statement.execute("PRAGMA busy_timeout=3000");
            statement.execute("CREATE TABLE IF NOT EXISTS monitor_samples (" +
                    "timestamp INTEGER PRIMARY KEY, mspt REAL NOT NULL, tps REAL NOT NULL, " +
                    "used_heap INTEGER NOT NULL, max_heap INTEGER NOT NULL, heap_percent REAL NOT NULL, " +
                    "gc_count INTEGER NOT NULL, gc_millis INTEGER NOT NULL, cpu_percent REAL NOT NULL)");
            statement.execute("CREATE INDEX IF NOT EXISTS idx_monitor_samples_timestamp ON monitor_samples(timestamp)");
        }
        long cutoff = System.currentTimeMillis() - Math.max(1, retentionDays) * 86_400_000L;
        try (PreparedStatement delete = connection.prepareStatement("DELETE FROM monitor_samples WHERE timestamp < ?")) {
            delete.setLong(1, cutoff);
            delete.executeUpdate();
        }
    }

    public synchronized void save(MonitoringTracker.Sample sample) throws SQLException {
        if (connection == null || connection.isClosed()) return;
        try (PreparedStatement statement = connection.prepareStatement(
                "INSERT OR REPLACE INTO monitor_samples VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?)")) {
            statement.setLong(1, sample.timestamp);
            statement.setDouble(2, sample.mspt);
            statement.setDouble(3, sample.tps);
            statement.setLong(4, sample.usedHeap);
            statement.setLong(5, sample.maxHeap);
            statement.setDouble(6, sample.heapPercent);
            statement.setLong(7, sample.gcCountDelta);
            statement.setLong(8, sample.gcMillisDelta);
            statement.setDouble(9, sample.cpuPercent);
            statement.executeUpdate();
        }
    }

    public synchronized List<MonitoringTracker.Sample> loadSince(long cutoff) throws SQLException {
        List<MonitoringTracker.Sample> result = new ArrayList<>();
        if (connection == null || connection.isClosed()) return result;
        try (PreparedStatement statement = connection.prepareStatement(
                "SELECT timestamp, mspt, tps, used_heap, max_heap, heap_percent, gc_count, gc_millis, cpu_percent " +
                        "FROM monitor_samples WHERE timestamp >= ? ORDER BY timestamp ASC")) {
            statement.setLong(1, cutoff);
            try (ResultSet rows = statement.executeQuery()) {
                while (rows.next()) result.add(new MonitoringTracker.Sample(rows.getLong(1), rows.getDouble(2),
                        rows.getDouble(3), rows.getLong(4), rows.getLong(5), rows.getDouble(6),
                        rows.getLong(7), rows.getLong(8), rows.getDouble(9)));
            }
        }
        return result;
    }

    public synchronized void close() {
        if (connection == null) return;
        try { connection.close(); } catch (SQLException ignored) { }
        connection = null;
    }
}
