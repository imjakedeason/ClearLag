package me.minebuilders.clearlag;

import me.minebuilders.clearlag.modules.EventModule;
import org.bukkit.Location;
import org.bukkit.block.Hopper;
import org.bukkit.event.EventHandler;
import org.bukkit.event.block.BlockRedstoneEvent;
import org.bukkit.event.inventory.InventoryMoveItemEvent;
import org.bukkit.inventory.Inventory;

import java.util.Comparator;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.stream.Stream;
import java.util.concurrent.atomic.AtomicInteger;

/** Lightweight rolling counters. This listener observes activity only; it never changes gameplay. */
public class DiagnosticsTracker extends EventModule {
    public static final long WINDOW_MILLIS = 60_000L;

    private final Map<String, WindowCounter> redstone = new ConcurrentHashMap<>();
    private final Map<String, WindowCounter> hopperTransfers = new ConcurrentHashMap<>();
    private final Map<String, WindowCounter> redstoneBlocks = new ConcurrentHashMap<>();
    private final Map<String, WindowCounter> hopperBlocks = new ConcurrentHashMap<>();
    private final AtomicInteger maintenanceCounter = new AtomicInteger();

    @EventHandler(ignoreCancelled = true)
    public void onRedstoneChange(BlockRedstoneEvent event) {
        if (event.getOldCurrent() == event.getNewCurrent()) return;
        Location location = event.getBlock().getLocation();
        String key = chunkKey(location);
        redstone.computeIfAbsent(key, ignored -> new WindowCounter()).increment();
        redstoneBlocks.computeIfAbsent(blockKey(location), ignored -> new WindowCounter()).increment();
        maintainCountersPeriodically();
    }

    @EventHandler(ignoreCancelled = true)
    public void onInventoryMove(InventoryMoveItemEvent event) {
        // Count only transfers involving hopper inventories; do not cancel or delay transfers.
        String source = hopperChunk(event.getSource());
        String destination = hopperChunk(event.getDestination());
        if (source != null) hopperTransfers.computeIfAbsent(source, ignored -> new WindowCounter()).increment();
        if (destination != null && !destination.equals(source)) {
            hopperTransfers.computeIfAbsent(destination, ignored -> new WindowCounter()).increment();
        }
        recordHopperBlock(event.getSource());
        if (event.getDestination() != event.getSource()) recordHopperBlock(event.getDestination());
    }

    private String hopperChunk(Inventory inventory) {
        Location location = inventory.getLocation();
        if (location == null || location.getWorld() == null) return null;
        if (!(location.getBlock().getState() instanceof Hopper)) return null;
        return chunkKey(location);
    }

    private void recordHopperBlock(Inventory inventory) {
        Location location = inventory.getLocation();
        if (location == null || location.getWorld() == null) return;
        if (location.getBlock().getState() instanceof Hopper) {
            hopperBlocks.computeIfAbsent(blockKey(location), ignored -> new WindowCounter()).increment();
            maintainCountersPeriodically();
        }
    }

    private void maintainCountersPeriodically() {
        if (maintenanceCounter.incrementAndGet() % 256 != 0) return;
        long cutoff = System.currentTimeMillis() - WINDOW_MILLIS;
        redstone.entrySet().removeIf(entry -> entry.getValue().isExpired(cutoff));
        hopperTransfers.entrySet().removeIf(entry -> entry.getValue().isExpired(cutoff));
        redstoneBlocks.entrySet().removeIf(entry -> entry.getValue().isExpired(cutoff));
        hopperBlocks.entrySet().removeIf(entry -> entry.getValue().isExpired(cutoff));
    }

    private String blockKey(Location location) {
        return location.getWorld().getName() + ":" + location.getBlockX() + ":" + location.getBlockY() + ":" + location.getBlockZ();
    }

    private String chunkKey(Location location) {
        return location.getWorld().getName() + ":" + (location.getBlockX() >> 4) + ":" + (location.getBlockZ() >> 4);
    }

    public long getRedstoneChanges(String key) { return getCount(redstone, key); }
    public long getHopperTransfers(String key) { return getCount(hopperTransfers, key); }

    public Stream<Map.Entry<String, Long>> getRedstoneHotspots() { return snapshot(redstone); }
    public Stream<Map.Entry<String, Long>> getHopperHotspots() { return snapshot(hopperTransfers); }
    public Stream<Map.Entry<String, Long>> getRedstoneBlockHotspots() { return snapshot(redstoneBlocks); }
    public Stream<Map.Entry<String, Long>> getHopperBlockHotspots() { return snapshot(hopperBlocks); }

    private long getCount(Map<String, WindowCounter> counters, String key) {
        WindowCounter counter = counters.get(key);
        return counter == null ? 0L : counter.get();
    }

    private Stream<Map.Entry<String, Long>> snapshot(Map<String, WindowCounter> counters) {
        long cutoff = System.currentTimeMillis() - WINDOW_MILLIS;
        counters.entrySet().removeIf(entry -> entry.getValue().isExpired(cutoff));
        return counters.entrySet().stream()
                .map(entry -> Map.entry(entry.getKey(), entry.getValue().get()))
                .filter(entry -> entry.getValue() > 0)
                .sorted(Map.Entry.<String, Long>comparingByValue(Comparator.reverseOrder()));
    }

    @Override
    public void setDisabled() {
        super.setDisabled();
        redstone.clear();
        hopperTransfers.clear();
        redstoneBlocks.clear();
        hopperBlocks.clear();
    }

    private static final class WindowCounter {
        private final Deque<Long> eventTimes = new ArrayDeque<>();
        private volatile long lastEvent = System.currentTimeMillis();

        synchronized void increment() {
            long now = System.currentTimeMillis();
            prune(now - WINDOW_MILLIS);
            eventTimes.addLast(now);
            lastEvent = now;
        }

        synchronized long get() {
            prune(System.currentTimeMillis() - WINDOW_MILLIS);
            return eventTimes.size();
        }

        boolean isExpired(long cutoff) { return lastEvent < cutoff; }

        private void prune(long cutoff) {
            while (!eventTimes.isEmpty() && eventTimes.peekFirst() < cutoff) eventTimes.removeFirst();
        }
    }
}
