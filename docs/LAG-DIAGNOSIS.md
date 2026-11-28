# Finding the Cause of Server Lag

This guide combines ClearLag's current monitoring tools with the diagnostic
principles described by the original creator, bob7l.

## Start with ClearLag's live metrics

Useful commands include:

- `/lagg monitor` — current server metrics.
- `/lagg monitor history 5` — recent metric history (change the window as needed).
- `/lagg monitor entities` — an on-demand entity snapshot.
- `/lagg performance` — performance overview.
- `/lagg diagnostics` — read-only entity, hopper, redstone, and chunk diagnostics.
- `/lagg sampleticks` — sample tick behaviour.
- `/lagg samplememory 30` — sample memory/GC behaviour for 30 seconds.

Use `/lagg help` and tab completion to confirm the exact syntax supported by your
installed release.

## Understand the main measurements

- **TPS** describes how close the server is to its target of 20 ticks per second.
- **MSPT** is the time spent processing a server tick. Sustained values above
  50 ms mean the server cannot consistently complete 20 ticks per second.
- **Heap usage** is Java memory currently used relative to the configured heap.
- **GC activity** reports garbage-collection work. A large GC pause can contribute
  to a long tick.
- **CPU** is an estimate when the JVM and operating system expose the necessary
  process metrics. Treat it as an indicator, not a complete profiler.
- **Entity/chunk snapshots** help identify where entity counts are concentrated.
- **Hopper/redstone diagnostics** are observational counters; they do not throttle
  or change vanilla mechanics.

## A practical investigation workflow

1. Check `/lagg monitor` when players report lag.
2. Compare current MSPT/TPS with `/lagg monitor history 5`.
3. If heap usage or GC time rises sharply, sample memory and inspect server JVM
   settings and GC logs.
4. If entity counts are high, use `/lagg monitor entities` and
   `/lagg diagnostics chunks` to narrow down affected worlds/chunks.
5. If the problem appears near a farm or storage system, inspect hopper and
   redstone diagnostics before changing the build.
6. If the problem is intermittent, collect timestamps and repeat the same
   measurements during a spike.
7. If ClearLag metrics do not identify the cause, use a dedicated profiler and
   inspect plugin timings/spark reports. A stack trace is a clue, not proof.

## Using the legacy lag-spike helper

The configuration contains `lag-spike-helper`, disabled by default. Its purpose is
to watch for unusually long main-thread ticks and log thread/stack information.
The original guide describes a threshold around 500 ms as a way to catch severe
spikes, rather than ordinary small tick fluctuations.

Relevant settings in the current configuration:

```yaml
lag-spike-helper:
  enabled: false
  min-elapsed-time: 500
  check-interval: 100
  follow-stack: true
```

- `min-elapsed-time` is the threshold in milliseconds before a tick is reported.
- `check-interval` controls how often the helper checks.
- `follow-stack` can produce more log output when the stack changes.

Enable this only when investigating a real issue. It can produce substantial log
output, especially with `follow-stack: true`. Disable it again when finished.

## Interpreting stack traces and GC pauses

Look for repeated patterns across multiple reports:

- A large garbage-collection duration alongside a long tick suggests memory/GC
  pressure may be involved.
- Repeated chunk-save or world-save frames can indicate save-related work.
- Repeated plugin frames can point toward a plugin task, event handler, or
  expensive loop.
- A single stack trace may capture incidental work; correlate several samples
  before deciding what caused the issue.

A profiler such as spark or a Java profiling tool can provide deeper evidence when
ClearLag's lightweight metrics are insufficient.

## References

- Original guide by bob7l, “Finding the cause of lag-spikes”:
  https://dev.curseforge.com/projects/clearlagg/pages/finding-the-cause-of-lag-spikes
- Paper documentation for server/plugin APIs:
  https://docs.papermc.io/


## ClearLag server-health report

Run `/lagg monitor health` for a five-minute heuristic summary. It uses rolling MSPT/TPS, heap, GC time and CPU samples when available. `HEALTHY` means none of the implemented warning heuristics crossed its threshold; it does not guarantee that every plugin or subsystem is healthy. `DEGRADED` means one or more pressure signals were observed. `CRITICAL` is reserved for very high p95 MSPT or average TPS below 15.

Use `/lagg monitor history 5` to inspect p95/p99 of sampled average MSPT values (not raw per-tick percentiles) and slow-sample counts. Use Spark or Paper profiling to attribute the load to a specific plugin, task, world or event handler. ClearLag does not claim root cause from aggregate metrics alone.
