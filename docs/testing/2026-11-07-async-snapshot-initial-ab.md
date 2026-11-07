# Realmforge asynchronous snapshot v1 — first real Minecraft A/B results

**Status:** Both configurations passed functional tests; overall performance benefit **NOT established**.  
**Date:** November 7, 2026.  
**Experimental branch:** `performance/async-snapshot-v1-20261107`, from development source `f08393f179ec9dcc000b4a9ea20a36088226b16b`.  
**GitHub Actions:** [100-cycle A/B run 42423572910](https://github.com/bradleybogdan-rgb/Realmforge/actions/runs/42423572910).  
**Version:** Minecraft 1.21.1, NeoForge 21.1.x, Java 21; hosted Linux runner (2 logical CPUs).  
**Configuration:** Eight founding NPC kingdoms, fresh flat worlds using seed 424242; 100 existing production fast-forward cycles per mode.

## Functional verification

| Assertion | Main-thread synchronous | Background JSON/IO |
| --- | ---: | ---: |
| Build and Java audit | PASS | PASS |
| Real server and NPC commands | PASS | PASS |
| Completed strategic cycles | 100 / 100 | 100 / 100 |
| Virtual movement steps | 18,000 | 18,000 |
| Full snapshots | 103 | 103 |
| Final kingdoms | 8 | 8 |
| Clean Minecraft shutdown | PASS | PASS |
| Writer failures / queued items at completion | 0 / 0 | 0 / 0 |
| Background snapshots written | 0 | **102** |

## Timing and profiling (one trial each)

| Metric | Sequential | Async one worker |
| --- | ---: | ---: |
| Real fast-forward elapsed | 99.988 s | 99.182 s |
| Minecraft server-thread CPU | 8,467.0 ms | 11,267.7 ms |
| `LOGGER_SNAPSHOT_SUBMIT` (server-thread JSON/IO stage) | **99.65 ms** | **17.98 ms** |
| `LOGGER_SNAPSHOT_CAPTURE` (still server-thread) | 353.92 ms | 453.34 ms |
| `ECONOMIC_DEBUGGER_SNAPSHOT` | 523.73 ms | 557.16 ms |
| `FAST_FORWARD_TICK` total | 4,465.59 ms | 5,724.85 ms |
| Worker CPU | 0 | **93.92 ms** |
| Worker processing JSON + disk | N/A | 126.71 ms |
| Queue backpressure | N/A | 0.51 ms |

**Interpretation:**
- The new worker is **real**: 102 snapshot files were serialized/written off the Minecraft thread, with no reported failures. It directly reduced the measured synchronous snapshot-submission portion by ~81.7 ms over 100 cycles.
- It did **not** yield proven overall CPU or Minecraft performance improvement in this comparison. The asynchronous trial had higher total server CPU and main-thread capture cost.
- **Major confounder:** The two runs independently created fresh kingdoms. Despite identical world seed, their histories diverged (for example 1,131 vs 1,500 treasury transactions, 10,560 vs 10,293 timeline events), so this is **not a controlled identical-starting-state test**.
- The normal fast-forward pace targets approximately 1 strategy cycle per real second regardless of spare CPU. Its ~100 s elapsed time cannot be used as a meaningful speedup ratio here.
- Subsystem timing categories may overlap or be nested. Do not add as unrelated CPU budgets. GitHub-hosted CPU contention/GC introduces additional variation.

**Follow-up:** A stricter **same-saved-world A/B** is being built to clone one initialized eight-kingdom world before both runs. The async setting remains disabled by default. Do not merge into `main` on the basis of these first timings.

## Artifacts

- [Synchronous test artifact](https://github.com/bradleybogdan-rgb/Realmforge/actions/runs/42423572910/artifacts/13594751612)
- [Asynchronous test artifact](https://github.com/bradleybogdan-rgb/Realmforge/actions/runs/42423572910/artifacts/13594562926)

Each includes original KingdomSimulationDebugger full snapshots, timeline, treasury reconciliation, build log and performance report. All source changes are isolated on the experimental branch.
