# ClearLag 1.0.0

**A modern, independently maintained continuation of the classic ClearLag project.**

ClearLag combines configurable entity cleanup, server diagnostics, performance monitoring and optional integrations for Paper servers. Its defaults are designed to preserve vanilla gameplay: redstone and hopper diagnostics are observational, and mob spawning is not capped by ClearLag.

- **Developer and maintainer:** [imjakedeason](https://github.com/imjakedeason)
- **Original creator:** [bob7l](https://github.com/bob7l) — thank you for creating the original ClearLag project.
- **Project page:** https://modrinth.com/project/clearlag-imjakedeason
- **Source:** https://github.com/imjakedeason/ClearLag

## Features

### Cleanup and entity management

- Configurable dropped-item cleanup with a five-minute default lifetime.
- Player-dropped item protection grace period.
- Manual cleanup by category: items, mobs, villagers, XP, other entities or all supported categories.
- Protection for players, tamed pets and configured protected entities; employed villagers are excluded from eligible villager cleanup.
- Existing automatic-removal and legacy controls remain available in configuration. Review their documented behaviour before enabling potentially disruptive options.

### Diagnostics and performance monitoring

- Live TPS, MSPT, JVM heap, non-heap memory, garbage-collection, CPU (when available), thread, player and world metrics.
- Monitoring history, performance dashboard and five-minute server-health assessment.
- Configurable alerts for sustained performance pressure.
- On-demand entity snapshots and loaded-chunk diagnostics.
- Read-only hopper, redstone and chunk activity diagnostics. These do not throttle or modify vanilla behaviour.
- Optional SQLite persistence for monitoring history.

### Optional integrations

- **PlaceholderAPI:** ClearLag monitoring placeholders.
- **WorldGuard:** configured region protection for cleanup operations.
- **Citizens:** NPC protection.
- **MythicMobs:** custom-mob protection.

All integrations are optional. ClearLag is designed to start and operate without them. Integration APIs are not bundled into the plugin JAR.

### Administration and usability

- `/lagg version` and `/lagg update` with Modrinth release checking.
- Clickable project and download links in supported Minecraft chat clients.
- Context-aware command tab completion.
- Repository-maintained English language file copied to the plugin folder on first startup; local edits are preserved and can be reloaded.
- Editable `config.yml` and dedicated configuration and troubleshooting guides.

## Compatibility

| Requirement | Supported target |
|---|---|
| Server software | Paper |
| Minecraft/Paper API | 26.3 |
| Java | 25 |
| Build tool | Maven 3.9+ |

This release is built against Paper 26.3. Spigot and Folia compatibility are not currently claimed. Do not mark the plugin Folia-compatible unless it has been implemented and tested on Folia.

## Installation

1. Download the latest release from [Modrinth](https://modrinth.com/project/clearlag-imjakedeason).
2. Stop your Paper server.
3. Place `ClearLag-26.3.jar` in the server's `plugins` directory.
4. Start the server. ClearLag creates `plugins/ClearLag/config.yml` and its editable English language file.
5. Review the configuration before enabling legacy limiters or other options that change gameplay.

## Build from source

Requirements: JDK 25, Maven 3.9+ and internet access for dependency resolution.

From the repository root:

```bash
mvn --batch-mode --no-transfer-progress clean package
```

The packaged plugin is written to:

```text
Clearlag Core/target/ClearLag-26.3.jar
```

## Documentation

- [Configuration reference](docs/CONFIGURATION.md)
- [Finding the cause of server lag](docs/LAG-DIAGNOSIS.md)
- [Optional integrations](docs/INTEGRATIONS.md)
- [Legacy configuration systems and safety notes](docs/LEGACY-SYSTEMS-AUDIT.md)
- [Paper Material and EntityType references](docs/MATERIALS.md)
- [Release notes](CHANGELOG.md)

## Vanilla-first behaviour

ClearLag does not impose mob-spawn caps. Hopper and redstone diagnostics are read-only. Optional hopper limiting and distance-based mob despawning are not enabled by default. Scheduled automatic removal remains enabled in the supplied configuration; review its entity filters and cleanup settings to match your server.

## Credits and licensing

ClearLag is currently developed and maintained by **imjakedeason**. The original ClearLag project was created by **bob7l**. This project acknowledges and preserves the original author's contribution and applicable source notices.

See [LICENSE](LICENSE) for the license terms that apply to the upstream material included in this repository. Do not assume that the original license grants redistribution rights beyond its stated terms.
