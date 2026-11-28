# ClearLag — Optional Integrations

ClearLag remains fully functional without any third-party plugin. Integrations are soft dependencies, are detected at startup, and can be independently disabled in `plugins/ClearLag/config.yml`.

## Supported integrations

### PlaceholderAPI

When PlaceholderAPI is installed, ClearLag registers the `clearlag` expansion. No expansion download is required. Available placeholders:

| Placeholder | Description |
|---|---|
| `%clearlag_version%` | Installed ClearLag version |
| `%clearlag_tps%` | Latest sampled TPS |
| `%clearlag_mspt%` | Latest sampled MSPT |
| `%clearlag_heap_used_mb%` | Used JVM heap in MB |
| `%clearlag_heap_max_mb%` | Maximum JVM heap in MB |
| `%clearlag_heap_percent%` | Used heap percentage |
| `%clearlag_cpu_percent%` | System CPU percentage, or `unavailable` |
| `%clearlag_online%` | Online player count |
| `%clearlag_worlds%` | Loaded world count |
| `%clearlag_uptime_seconds%` | Plugin uptime in seconds |
| `%clearlag_uptime_minutes%` | Plugin uptime in minutes |
| `%clearlag_samples%` | Retained monitoring sample count |
| `%clearlag_persistence%` | `enabled` or `disabled` for SQLite history |
| `%clearlag_gc_count%` | GC collections during the latest sample |
| `%clearlag_gc_time_ms%` | GC time during the latest sample |
| `%clearlag_threads%` | JVM thread count |
| `%clearlag_health%` | `healthy`, `degraded`, `critical`, `starting`, or `unavailable` |

The health placeholder uses the same five-minute heuristic thresholds as `/lagg monitor health`; it is not a profiler or root-cause detector. Metric placeholders return `unavailable` until a sample exists or when a metric is not exposed by the JVM.

### WorldGuard

When enabled, entities inside configured non-global WorldGuard regions are protected from ClearLag removal through the central EntityManager cleanup path. By default, every named region is protected and the global region is ignored. `region-ids` can restrict protection to specific region IDs. This integration does not alter WorldGuard flags or region settings.

### Citizens

When enabled, Citizens NPC entities are protected from EntityManager cleanup. Detection uses Citizens' NPC metadata/API reflectively, so ClearLag does not bundle Citizens classes.

### MythicMobs

When enabled, MythicMobs custom entities are protected from EntityManager cleanup. Detection uses the MythicMobs API reflectively; MythicMobs is not bundled.

## Configuration

```yaml
integrations:
  placeholderapi:
    enabled: true
  worldguard:
    enabled: true
    protect-non-global-regions: true
    region-ids: []
  citizens:
    enabled: true
    protect-npcs: true
  mythicmobs:
    enabled: true
    protect-custom-mobs: true
```

Set an integration's `enabled` value to `false` to disable it. Restart the server after changing integration settings. `/lagg integrations` reports which integrations were detected at startup.

## Compatibility notes

- All four integrations are optional; none is bundled into the ClearLag JAR.
- WorldGuard protection applies only to cleanup routes that pass through ClearLag's EntityManager. Direct entity removal performed by another plugin is outside ClearLag's control.
- Entity-stacking plugins are not yet API-integrated in this release. Do not interpret plugin detection alone as confirmed stack compatibility.
- Vault is not integrated: ClearLag currently has no economy feature that requires it.
- No integration throttles hoppers/redstone, changes mob spawning, or changes vanilla gameplay.


## Optional integration loading

PlaceholderAPI and WorldGuard API classes are isolated and loaded only when the corresponding plugin is installed, enabled, and enabled in ClearLag's configuration. ClearLag remains usable without either plugin. If an optional integration fails, the failure is logged and ClearLag continues; WorldGuard lookup errors fail open rather than blocking normal server operation.
