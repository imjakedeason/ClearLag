# ClearLag Configuration Guide

This guide explains the configuration patterns used by ClearLag. It is an updated,
project-maintained guide inspired by the original ClearLagg configuration guide by
bob7l. It is not a copy of the old guide: always check the option names in the
`config.yml` shipped with your installed ClearLag version.

- Main configuration: `plugins/ClearLag/config.yml`
- Language messages: `plugins/ClearLag/languages/English.lang`
- After changing settings, use `/lagg reload` where supported; restart if a setting
  or server API requires it.

## YAML basics

- Indentation matters. Use spaces, not tabs.
- Keep child values indented consistently under their parent key.
- Quote strings containing special YAML characters, colour codes, or `:`.
- A list is written with `-` entries under its key.
- `true` and `false` are booleans; numbers should normally remain unquoted.
- Make a backup before editing. A YAML syntax error can prevent a section or the
  entire configuration from loading.

Example:

```yaml
item-cleanup:
  enabled: true
  lifetime-seconds: 300
  player-drop-protection-seconds: 60
  scan-interval-ticks: 100
```

## Entity filter syntax

Some legacy-compatible ClearLag entity lists accept an entity type followed by
filter expressions. These filters let an administrator select entities by
properties instead of selecting every entity of that type.

Common filter expressions documented by the original project include:

| Expression | Meaning |
|---|---|
| `hasName` | Entity has a custom name |
| `!hasName` | Entity does not have a custom name |
| `name="Bob"` | Entity name matches `Bob` |
| `isMounted` | Entity is currently mounted |
| `!isMounted` | Entity is not mounted |
| `onGround` | Entity is on the ground |
| `liveTime=100` | Entity has lived for the specified tick count |
| `id=1` | Legacy item-entity numeric ID filter; prefer modern material names where supported |
| `hasMeta="key"` | Entity has the specified metadata key/value filter |

The exact filters available depend on the configuration section and the implementation
in the installed build. Do not assume every filter is supported by every newer
ClearLag feature.

Example list:

```yaml
area-filter:
  - Minecart isMounted
  - Wolf hasName
```

A leading `!` reverses the corresponding boolean filter. For example, `!isMounted`
matches an entity that is not mounted.

## World filters

In the legacy removal sections, `world-filter` means worlds to skip, not worlds to
target. For example:

```yaml
auto-removal:
  world-filter:
    - resource_world
```

This tells that removal section to ignore `resource_world`. Confirm the meaning of
the particular section before copying this pattern elsewhere.

## Custom trigger removal

`custom-trigger-removal` is an advanced, legacy-compatible automation section.
It can define uniquely named triggers and jobs. It is disabled by default in the
provided configuration; leave it disabled until you understand the consequences.

### Trigger concepts

- Each trigger needs a unique YAML key, such as `trigger1` or `entity_watch`.
- `run-interval` is measured in seconds.
- `trigger-type` selects the condition:
  - `tps-trigger`: activate below `tps-trigger` and recover at `tps-recover`.
  - `entity-limit-trigger`: activate when the configured entity count reaches
    `limit`, using `entity-limits`.
- `world-filter` lists worlds excluded from that trigger or job.

### Job concepts

- `command-executor` runs the commands in `commands`; optional
  `recover-commands` run when the trigger recovers.
- `entity-clearer` removes the configured `remove-entities`.
- `execute-job-time` delays execution in seconds.
- `warnings` is an optional list of countdown messages.

Example structure (review every command before enabling):

```yaml
custom-trigger-removal:
  enabled: false
  triggers:
    entity_watch:
      trigger-type: entity-limit-trigger
      run-interval: 10
      limit: 100
      world-filter: []
      entity-limits:
        - zombie
        - skeleton
      jobs:
        command-executor:
          commands:
            - 'lagg diagnostics'
          recover-commands: []
```

This example is intentionally conservative: it runs a diagnostic command rather than
clearing entities. Check command permissions and supported job types in your current
build before adapting it.

## Legacy settings and vanilla behaviour

The shipped `config.yml` retains several original ClearLag settings for compatibility. They are labelled `LEGACY` in the file; they have not been removed. Most are disabled by default, but administrators should review each setting before enabling it.

Examples of retained legacy features include mob breeding/spawn limits, mob-egg and spawner restrictions, chunk/entity caps, mob tracking-range changes, TNT/dispenser/fire reducers, old entity lifetime controls, hopper throttling, RAM/TPS command runners, and custom trigger removal. These may alter vanilla gameplay or automatically remove entities.

**Scheduled auto-removal remains enabled by default** in this release, as requested. Review its entity filters, world filters, and warning messages carefully. The dedicated `item-cleanup` policy remains a separate dropped-item lifetime feature.

A legacy-feature validation pass is still outstanding: test each retained option individually on a disposable Paper 26.3 server, document observed behaviour, and only then decide whether any option needs a compatibility fix. Do not assume a legacy option is safe merely because it is retained.

## Important safety notes

- Do not enable global spawn limits, mob limits, or spawner restrictions unless you
  deliberately want to change vanilla gameplay.
- ClearLag's monitoring and diagnostics are observational; they do not automatically
  make redstone or hopper systems behave differently.
- Keep the hopper limiter disabled unless you explicitly want to limit transfers.
- Test cleanup rules on a staging world or with a backup before using them on a live
  survival server.
- `item-cleanup` is the dedicated dropped-item lifetime policy. Avoid configuring
  older cleanup systems in a way that unexpectedly bypasses that policy.

## References

- [Paper 26.3 Material API](https://jd.papermc.io/paper/26.3/org/bukkit/Material.html)
- [Paper 26.3 EntityType API](https://jd.papermc.io/paper/26.3/org/bukkit/entity/EntityType.html)

- Original ClearLagg configuration guide by bob7l:
  https://dev.bukkit.org/projects/clearlagg/pages/config-setup
- ClearLag repository:
  https://github.com/imjakedeason/ClearLag
