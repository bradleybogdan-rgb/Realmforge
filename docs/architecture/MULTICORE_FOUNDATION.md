# Realmforge: multicore and asynchronous simulation foundation

**Status:** Provisional design baseline — discussion only; NOT implemented.  
**Recorded:** 2026-11-06  
**Target:** Minecraft 1.21.1 / NeoForge / Java 21  
**Source of truth:** This repository, subject to confirming its source revision against the latest working Realmforge build and matching simulation.

## Purpose

Scale kingdom, regiment, economy, diplomacy, and warfare simulations while preserving real-time Minecraft server responsiveness, simulation consistency, and multiplayer server authority. This is a separate performance-architecture development track, not authorization to rewrite working strategic systems.

## Current evidence / limits

- The repository was previously confirmed to contain an older November 3 territory-and-fortifications source baseline plus analysis of a November 4 1,000-cycle simulation. It **has not yet been confirmed to match the latest working Realmforge build** from the separate "Realmforge — Current" chat.
- Earlier BannerPath code includes worker-based route computation and main-thread result handling. Audit this against the confirmed latest source before reuse.
- Prior simulator profiling suggests virtual movement, economic-cycle processing and simulation/debug snapshot generation deserve measurement. Cumulative measurements may overlap and are not directly equivalent to live TPS or CPU utilization.
- No benchmark, compatibility claim, or implemented speed-up is being made by this design note.

## Non-negotiable invariants

1. **Server authority:** The Minecraft server thread controls all world/entity/chunk access, gameplay mutations, permission checks, ownership updates, diplomacy settlements, and persistence. Parallel workers must not mutate or traverse mutable server world state.
2. **Immutable inputs:** Capture bounded, versioned snapshots of only the state workers need; worker jobs operate on detached immutable data.
3. **Proposals, not writes:** Workers produce structured decisions, routes or battle calculations. A central coordinator validates and commits them on the correct server thread.
4. **Deterministic reconciliation:** Use stable ordering and defined random seeds. Resolve cross-kingdom resource and ownership conflicts consistently; preserve dependencies across strategic cycles.
5. **Bounded workloads:** Limit worker count, queue size, work per tick, snapshot costs, and commit budget. Provide cancellation, stale-result discard, coalescing and safe fallback.
6. **Gameplay parity:** Single-thread and multicore modes should agree on game rules, economy conservation, diplomacy, troop/roster ownership, and battle outcomes under controlled seeds. Any intentional difference must be documented.
7. **Multiplayer safety:** Client packets are requests only; calculations and commits stay authoritative on the server. Integrated and dedicated servers use the same correctness model.
8. **Easy rollback:** Multicore mode must be optional initially, default safely, and not require save-data migration or irreversible changes.

## Proposed calculation pipeline

1. **Capture:** At a strategic cycle boundary, read consistent state on the server thread and create a snapshot with cycle ID and relevant version counters.
2. **Evaluate:** Dispatch independent read-only tasks to a bounded worker pool. Candidate jobs include kingdom objective scoring, economic projections, campaign feasibility, and route finding from prepared terrain data.
3. **Collect:** Aggregate results into a bounded completed-results queue. Do not block the tick waiting for slow jobs.
4. **Validate:** Reject stale or conflicting proposals against authoritative current state; apply explicit deadlines and defined fallback choices.
5. **Commit:** Apply accepted effects centrally in a deterministic order. Record trace data for reproduction; advance dependent simulation phases only after their prerequisites are settled.

**Important:** Do not naively simulate dependent strategic cycles concurrently. Any parallelism across cycles must explicitly preserve temporal causality.

## Candidate systems, ordered for investigation

| Candidate | Early priority | Important restriction |
| --- | --- | --- |
| Profiling and debugger snapshot generation | Highest | Reduce unnecessary logging, copying, or serialization before adding threads; background file formatting only with detached data |
| Kingdom strategic option scoring | High | Parallel evaluations on a common snapshot; centrally commit choices |
| Military campaign target and logistics evaluation | High | No live entity/world reads on workers |
| Existing virtual route calculation | High | Reuse/coordinate existing route executor if appropriate, not duplicative unbounded pools |
| Economic forecasts and infrastructure planning | Medium-high | Centralize treasury spending and ownership changes |
| Independent virtual battle arithmetic | Medium | Centralize conflict resolution, casualties and sieges |
| Diplomacy option scoring | Medium | Treat multi-party treaties, budgets and relationships as shared mutable outcomes |
| Physical formation computations | Later | Server thread still owns actual entity movement, physics and chunk interaction |
| Client rendering and shader LOD | Separate track | Do not blend client rendering optimization into strategic simulation threading |

## Implementation sequence (after latest source is verified)

**Phase 0 — Audit and baseline:** Identify actual latest Git commit/ZIP, matching JAR and simulation. Record file hashes, build outcome, version ID, full-cycle result metrics, and server tick timings. Compare profiling with logging on/off.

**Phase 1 — Performance improvements without concurrency:** Remove avoidable scanning and redundant work; instrument expensive stages, allocations, queue wait and p50/p95/p99 tick time.

**Phase 2 — Threaded calculation prototype:** Add a small, bounded worker service and one isolated read-only strategic calculation. Support `single_thread` and `multicore_experimental` modes. Do not modify existing simulation semantics.

**Phase 3 — Deterministic commit pipeline:** Add immutable snapshots, version-aware rejection, stable resolution ordering, workload limits, and traceable decision result records.

**Phase 4 — Expand selectively:** Only move additional systems after comparing measured speed-ups and correctness under representative CPU/core configurations.

## Verification / acceptance criteria

- Re-run identical seeded 100-, 300- and 1,000-cycle scenarios and compare complete state: treasuries, holdings, field regiments, garrisons, diplomatic relationships, orders, wars, conquests, and deadlock indicators.
- Test loaded/unloaded physical–virtual transitions, concurrent war declarations, same-target conquests, funds contention, peace resolutions, server stop/restart, world unloads, timeout/cancellation, and queue saturation.
- Benchmark on a dedicated server and integrated client, and with multiple nearby players; separate average TPS/tick latency from accelerated simulation throughput.
- Compare 1, 2, 4 and (where available) more worker configurations; account for snapshot overhead and contention with Minecraft, JVM GC and other mods.
- **Pass gate:** No gameplay corruption, no significant regression in tick tail latency, bounded memory/worker growth, and measurable net benefit before enabling broadly.

## Open items for later

- Confirm latest exact source/build/simulation pairing and whether GitHub currently has it.
- Examine actual thread ownership and existing pathfinding executor lifecycle in that source.
- Decide the strategic-cycle phase barrier and acceptable delayed-work/fallback policy.
- Decide worker budget based on server hardware and profiling; do not hard-code one-size-fits-all core assignments.

No source code, build output, GitHub releases, tags or save data are modified by this document.
