# Async Snapshot v1 — same-saved-world 100-cycle Minecraft benchmark

**Run:** [GitHub Actions 42424914447](https://github.com/bradleybogdan-rgb/Realmforge/actions/runs/42424914447) — **PASS**  
**Tested source revision:** `b8257bf64323e0b1c0969a6607dd51cc0f37cc88`, feature branch `performance/async-snapshot-v1-20261107` based on `main` commit `f08393f179ec9dcc000b4a9ea20a36088226b16b`.  
**Environment:** Actual Minecraft 1.21.1 NeoForge dedicated server on GitHub-hosted Linux; Java 21, 2 logical CPUs; 100 real strategic cycles per mode.  
**Evidence:** [Download original run artifact](https://github.com/bradleybogdan-rgb/Realmforge/actions/runs/42424914447/artifacts/13594799308).  
**Saved fixture hash SHA-256:** `07eab60101ca4edb1030caec2ee05c5fb0c6f54eae68df890a649be230611e85`.

## Control

The test created eight NPC kingdoms and their holdings **once** on a saved flat Minecraft world. After clean shutdown, it cloned **identical world bytes** into the sync and async runs, restarted the same NeoForge mod, and fast-forwarded the actual `NpcKingdomManager` code.

Both modes produced **identical initial full kingdom-state hashes** (not merely identical seed); both completed with 8 kingdoms, 100/100 cycles, 18,000 virtual movement steps, **103 full snapshots**, valid treasury reconciliation (no unexplained deltas), complete event timelines, and clean server shutdown. The async worker processed **102 snapshots on a separate CPU thread**, with zero pending tasks and no IO errors.

## Measurements

| Metric | Synchronous recorder | Async recorder | Interpretation |
| --- | ---: | ---: | --- |
| Strategic fast-forward duration | 99.964 s | 99.679 s | Deliberate ~1-cycle/s pacing; not a speedup measure |
| Server-thread CPU | **11,728.11 ms** | **11,735.11 ms** | Essentially unchanged for this one sample |
| Snapshot JSON/IO submission on main thread | **163.57 ms** | **26.39 ms** | **137.17 ms (~84%) less** on main thread |
| Main-thread state capture | 418.99 ms | 439.35 ms | Slightly higher; still required on server thread |
| Total `ECONOMIC_DEBUGGER_SNAPSHOT` | 656.12 ms | 576.53 ms | 79.59 ms lower (~12%); may vary across runs |
| Recorded `FAST_FORWARD_TICK` aggregate | 6,069.24 ms | 5,914.19 ms | 155.05 ms lower, but other simulation paths varied |
| Background worker CPU | 0 | **92.996 ms** | Verified work was truly offloaded |
| Worker backpressure | n/a | **0.489 ms** | Bounded queue not substantially saturated |

All subsystem measurements refer to instrumentation aggregates; some phases are nested/overlapping. Avoid summing them. One A/B is insufficient for a stable performance claim.

## Important gameplay-parity observation

**Initial kingdom state was identical; final full kingdom-state hashes were not.** The synchronization mechanism touches only detached snapshot JSON and output files; no game-world reads or NPC mutations occur off-thread. However, simulation code can also be nondeterministic for independent reasons (e.g. random UUIDs and server RNG). Do **not** assume that either explanation has been proven. A third control run with **two single-threaded repetitions of the same stored fixture**, in addition to async, was triggered to establish baseline nondeterminism independently of the new worker.

Thus this run establishes **correct completion and output integrity**, not strict deterministic gameplay parity. No new feature should be enabled by default or merged into the main development branch on the basis of this result.

## Engineering conclusion

This iteration successfully proves a safe bounded background-worker infrastructure and materially cuts one small main-thread logging stage. **It does not yet demonstrate a meaningful improvement to overall Realmforge server performance**; simulation execution remains server-thread bound, and normal gameplay with logging disabled sees no benefit.

Next performance work should target pure read-only military/strategic calculation on immutable snapshots, then central deterministic main-thread commits. Benchmark under genuinely CPU-constrained loads with repeated controlled worlds and proper TPS/tick-tail metrics before broad activation.
