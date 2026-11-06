# Realmforge Simulation Lab — first real 20-cycle pass

**Run date:** 2026-11-06  
**Result:** PASS — actual Minecraft 1.21.1 / NeoForge 21.1.248 server ran the real Realmforge NpcKingdomManager fast-forward logic.  
**Source revision:** `601c283449f5a0c47979c877333297271b1bfb2a` on `testing/remote-sim-lab` (based on the older November 3 source snapshot; **not yet verified as the latest gameplay build**).  
**GitHub Actions run:** [42307835886](https://github.com/bradleybogdan-rgb/Realmforge/actions/runs/42307835886)  
**Artifact:** `realmforge-real-simulation-42307835886`, artifact ID `13548085058`, 30-day retention. [Open artifact](https://github.com/bradleybogdan-rgb/Realmforge/actions/runs/42307835886/artifacts/13548085058).

## Test results independently confirmed from uploaded evidence

| Assertion | Actual result |
| --- | --- |
| Real NeoForge dedicated server boots | PASS |
| CI-only RCON creates eight genuine NPC kingdoms and starting holdings | PASS |
| Real game's existing fast-forward finishes 20 cycles | **20 / 20**, status `COMPLETED` |
| Genuine virtual military movement steps | **3,600** (180/cycle) |
| Full state snapshots | **23** |
| Kingdoms in final saved simulation snapshot | **8** |
| Real game event timeline | **1,533** recorded events |
| State/history changes in trace | **758** |
| Regiment state changes | **16** |
| Decision evaluations examined | **1,844** |
| Treasury transactions | **128** |
| Server shuts down cleanly / Gradle process exit | PASS / exit 0 |

### Measured performance (one run only)

- Real strategic fast-forward wall duration: **18.705 seconds**, **1.069 cycles per wall-clock second**.
- Server-thread CPU: **2,830.61 ms** across that window; includes non-Realmforge work on the server thread.
- Total test-subprocess duration including the second Gradle launch and shutdown: **77.604 seconds**.
- Runner: GitHub-hosted Linux; **2 logical CPUs visible**. No multicore comparison has been performed.
- Selected recorded subsystem totals: virtual movement **363.71 ms**; military strategic orders **409.78 ms**; economic cycle **455.17 ms** including a snapshot substage of **134.69 ms**; diplomacy-cycle metric **145.05 ms**. Subsystem measurements can overlap or be nested: **do not sum these as independent wall times**.
- Individual measured acceleration tick max: **138.08 ms**; this is an instrumentation maximum, **not** server p99 MSPT or a confirmed TPS benchmark.

### First 20-cycle state observations

- Eight founding kingdoms: Saharim, Greenwarden, Eastfold, Grukmar, Khazrad, Aeloria, Mournhollow, and Ashenreach.
- Each began with treasury **500** and growth progress **0**; all reached growth progress **30**.
- Ending treasuries: Saharim **367**, Greenwarden **380**, Eastfold **402**, Grukmar **390**, Khazrad **382**, Aeloria **397**, Mournhollow **372**, Ashenreach **412**.
- Total treasury was **4,000** initially and **3,102** at cycle 20; this is a short-run observation, **not yet an economic-balance judgment**.
- The standard-level trace contains full state and history events, but this short smoke simulation alone does not demonstrate long-term conquest, economy health, stable multicore performance, or absence of deadlocks.

## Test method

1. Build and audit the mod using the same source revision in GitHub Actions.
2. Boot a real NeoForge server on a disposable, fixed-seed flat Minecraft world.
3. RCON executes the specially gated `npckingdom ci quickstart`, which invokes existing eight-kingdom quickstart logic.
4. RCON executes `npckingdom ci start 20`, which invokes the **same existing startFastForward** used by the admin interface.
5. Poll `npckingdom ci status` and **assert completion**; parse the original `KingdomSimulationDebugger` report.
6. Verify 20 cycles, 3,600 movement steps, 8 final kingdoms, >21 full snapshots, and event timeline; preserve the full trace as an Actions artifact.
7. Send real server `stop`, require process exit code 0, and upload results.

**Important limitation:** The CI gate is applied only on the testing branch. `main` remains untouched, and the runner does not yet automatically check out each newest main-development build. Next task is to make testing requests pin a specific development commit and exercise it with this same harness. The runner is not serverless; it starts a temporary real Minecraft dedicated server.
