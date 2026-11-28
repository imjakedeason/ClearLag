# ClearLag 1.0.0 — Initial public release

This release brings together the current ClearLag feature set for Paper 26.3.

## Cleanup and entity management

- Configurable dropped-item lifetime cleanup, with a five-minute default.
- Configurable grace period for player-dropped items.
- Category-based manual cleanup for items, mobs, villagers, XP, other supported entities and all supported categories.
- Protection rules for players, tamed pets, configured protected entity types and employed villagers.
- Retained configurable legacy cleanup and limiter systems, with safety notes for options that can alter gameplay.
- Scheduled automatic removal remains enabled in the default configuration.

## Diagnostics and monitoring

- Live TPS, MSPT, JVM heap and non-heap memory, garbage-collection activity, CPU where available, JVM threads, player count and world count.
- Rolling monitoring history, a consolidated performance dashboard and a five-minute heuristic server-health report.
- Configurable sustained-performance alerts.
- On-demand entity snapshots and loaded-chunk entity diagnostics.
- Read-only hopper transfer/inventory, redstone activity and chunk diagnostics. No automatic redstone or hopper throttling is applied.
- Optional SQLite-backed persistent monitoring history.

## Integrations

- Optional PlaceholderAPI expansion for ClearLag metrics.
- Optional WorldGuard region protection.
- Optional Citizens NPC protection.
- Optional MythicMobs custom-entity protection.
- Optional APIs are isolated so absent integrations do not prevent ClearLag from starting.

## Administration and documentation

- `/lagg version`, `/lagg update` and `/lagg integrations`.
- Modrinth-based release checking and clickable chat links where supported.
- Context-aware tab completion and concise command help.
- Independently maintained English language file with editable server copy and fallback defaults.
- Editable configuration and guides for configuration, lag investigation, integrations, legacy systems and Paper API material names.

## Platform

- Paper 26.3
- Java 25
- Maven build

## Credits

Developed and maintained by **imjakedeason**. The original ClearLag project was created by **bob7l**. We gratefully acknowledge the original project and its contribution.
