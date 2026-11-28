# Legacy Configuration Systems — Safety and Test Reference

This document tracks the original ClearLag configuration systems retained for compatibility.
They are retained for compatibility. Do not enable them on a production world until the
corresponding test has passed on a disposable Paper 26.3 test server.

## Testing rules

1. Back up the test server and world before each test group.
2. Use a disposable world, not the live `BigBrother` world.
3. Change one setting at a time and record the exact configuration.
4. Verify both the expected effect and the absence of unintended side effects.
5. Check console logs for exceptions and repeated warnings.
6. Record Paper build, Java version, ClearLag version, enabled plugins and test result.
7. Never interpret a successful plugin startup as proof that a legacy feature works.

## Important current behaviour

- `item-cleanup` is the modern dropped-item lifetime system (300 seconds by default).
- The legacy `auto-removal` system remains **enabled by default** in the current configuration.
  It skips dropped `Item` entities, which are handled by `item-cleanup`, but can remove
  other entity types according to its filters and interval. Review it carefully.
- The following legacy limiters/reducers are disabled by default. They can change vanilla
  behaviour or remove entities when enabled.
- Do not add mob spawn caps, automatic redstone throttling, or automatic hopper throttling
  as defaults. Diagnostics should remain observational.

## Legacy test matrix

| Configuration section | Implementation | What to test | Risk |
|---|---|---|---|
| `hopper-limiter` | `HopperLimitListener` | Per-chunk transfer counting, interval reset, source/destination hopper cases, disabled state and interaction with hopper minecarts | Changes vanilla transfer timing |
| `mob-breeding-limiter` | `EntityBreedListener` | Breeding and spawn-egg reasons, radius boundary, count threshold, babies/adults and unrelated spawn reasons | Blocks breeding/spawn eggs |
| `mobegg-limiter` | Find listener wired to this path | Spawn-egg/spawner interaction, radius boundary, exact threshold and cancellation feedback | Restricts spawning |
| `spawn-limiter` | Find listener wired to this path | Natural spawn categories, interval, world scope, threshold and recovery | Changes vanilla spawning |
| `mobspawner` | Find listener wired to this path | Natural vs player-placed spawners, chunk scope, max spawn and chunk unload handling | Restricts/removes spawner mobs |
| `chunk-limiter` | `ChunkLimiterListener` | New chunk generation, global loaded-chunk count, unload safety, player movement and world transitions | Can unload chunks; highest caution |
| `chunk-entity-limiter` | `ChunkEntityLimiterListener` | Chunk-load cleanup, spawn cancellation, configured entity matching and exact limit | Removes entities |
| `per-entity-chunk-entity-limiter` | `ChunkPerEntityLimiterListener` | Per-type counts, attributes/name filters, chunk-load cleanup and passive-purger batch traversal | Removes entities |
| `mob-range` | Find listener wired to this path | Entity tracking range changes and restoration when disabled/reloaded | Changes visibility/tracking |
| `live-time` | Find listener/task wired to this path | Item, arrow and mob timers; units; interaction with modern item cleanup | Removes entities |
| `tnt-minecart` | `TNTMinecartListener` | Placement limits, radius, permissions and edge cases | Restricts placement |
| `dispenser-reducer` | Find listener wired to this path | Rate interval, multiple dispensers, cancellation and reset behaviour | Changes dispenser timing |
| `tnt-reducer` | `TntReduceListener` | TNT count, radius, which TNT entity is removed, explosion timing and chain reactions | Removes TNT |
| `firespread-reducer` | `FireSpreadListener` | Spread interval, ignition causes, time source and interaction with other plugins | Changes fire spread |
| `player-speed-limiter` | Find listener wired to this path | Ground/flying speed boundaries, effects, vehicles and permissions | Changes movement |
| `ram-meter` | `RAMCheckTask` | Threshold units, check interval, command dispatch and repeated execution | Commands may alter world |
| `tps-meter` | Find task wired to this path | Trigger/recovery thresholds, interval, repeated commands and broadcasts | Commands may alter world |
| `lag-spike-helper` | Find task wired to this path | Detection threshold, stack sampling, log volume and shutdown cleanup | Can produce log volume |
| `log-purger` | Find startup task wired to this path | Age calculation, file selection, path safety and dry-run behaviour | Deletes log files |
| `item-merger` | Find listener wired to this path | Merge radius, item metadata, pickup delay and compatibility with other plugins | Changes item entity behaviour |
| `limit` | `LimitClear` / `LimitTrigger` | Global entity threshold, interval, world filters, exclusions and reported removal count | Removes entities |
| `custom-trigger-removal` | `TriggerManager` and trigger/job classes | Trigger conditions, run intervals, recovery, command jobs, entity jobs and warning timings | Can run commands/remove entities |
| `auto-removal` | `AutoClear` / removal manager | Interval, world filters, per-type toggles, `remove-entities`, warnings and item-cleanup separation | Removes configured entities |

Some configuration paths are wired through annotations or module registration rather than a class
whose filename exactly matches the setting. The implementation must be traced before marking a
row as passed.

## Results tracker

Use this table during live testing. Keep results as `Not tested` until the behaviour has been
verified in-game on Paper 26.3.

| Feature | Status | Paper build / test notes |
|---|---|---|
| Hopper limiter | Not tested | |
| Mob breeding limiter | Not tested | |
| Mob egg limiter | Not tested | |
| Spawn limiter | Not tested | |
| Mob spawner limiter | Not tested | |
| Chunk limiter | Not tested | |
| Chunk entity limiter | Not tested | |
| Per-entity chunk limiter | Not tested | |
| Mob range | Not tested | |
| Legacy live-time | Not tested | |
| TNT minecart limiter | Not tested | |
| Dispenser reducer | Not tested | |
| TNT reducer | Not tested | |
| Fire spread reducer | Not tested | |
| Player speed limiter | Not tested | |
| RAM meter | Not tested | |
| TPS meter | Not tested | |
| Lag spike helper | Not tested | |
| Log purger | Not tested | |
| Item merger | Not tested | |
| Global entity limit | Not tested | |
| Custom trigger removal | Not tested | |
| Scheduled auto-removal | Not tested | |

## Findings from the source review

- `ChunkLimiterListener` unloads the triggering chunk and then attempts to unload every loaded
  chunk in that world when its condition is met. This is a potentially disruptive implementation
  and must not be enabled on a live world before it is redesigned and tested.
- `ChunkPerEntityLimiterListener` contained a possible null dereference when comparing configured
  entity-limit values. The comparison is null-safe; this does not establish that the
  entire limiter is correct.
- `HopperLimitListener` counts transfers where the source inventory holder is a `Hopper`.
  Destination-hopper transfers and hopper-minecart cases need explicit testing.
- `EntityBreedListener` handles both `BREEDING` and `EGG` spawn reasons. Confirm whether the
  configuration's name and intended semantics match that behaviour.
- The legacy `auto-removal` section is enabled in the current default configuration. Its dropped
  item entities are skipped by `AutoClear` and remain managed by `item-cleanup`. Other configured
  entity types can still be removed on the scheduled interval.

## Release policy

A feature is not considered tested merely because it compiles or the plugin starts. For each
legacy system, record a reproducible test, expected result, actual result, logs and whether the
feature is safe to retain. Fixes should be isolated and regression-tested. Preserve existing
configuration keys unless a documented migration is supplied.
