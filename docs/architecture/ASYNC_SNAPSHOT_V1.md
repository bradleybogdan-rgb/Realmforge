# Realmforge multicore/async iteration 1 — snapshot processing off server thread

**Status:** Experimental, branch-only implementation; not enabled by default.  
**Baseline source:** `f08393f179ec9dcc000b4a9ea20a36088226b16b` from development `main` on November 7, 2026.  
**Implementation branch:** `performance/async-snapshot-v1-20261107`  
**Target:** NeoForge 1.21.1 / Java 21.

## First safe performance target

The original `KingdomSimulationDebugger.snapshot()` performs state capture, SNBT conversion, JSON conversion, and disk writing on Minecraft's server thread. This iteration moves **only the JSON conversion and disk write** onto a bounded background worker for the simulation recorder. It does not alter normal gameplay strategy or concurrency semantics.

State capture, including `Kingdom.save()`, reading game time, all living kingdom/territory/trade objects, and updating gameplay state, **remains on the Minecraft server thread**. Strings, primitives, and detached maps/lists are passed to the worker. No live Minecraft objects should be touched from the worker.

## Switching modes

The feature is disabled by default. For test runs set one of:

- `REALMFORGE_ASYNC_SNAPSHOT_IO=true` for the server process, or
- JVM system property `-Drealmforge.asyncSnapshotIo=true`.

To restore baseline behavior, omit the setting or set it to `false`.

This is intentionally a test-only runtime switch in iteration 1. No persistent saves or player settings are changed.

## Correctness protections

- One daemon JSON/IO worker; maximum **four outstanding snapshots** using a semaphore. Submissions block under saturation; there are no dropped snapshots or unbounded queues.
- Single writer ensures FIFO ordering of file processing. Every file uses a new, unique snapshot name.
- The output writer exposes `drain()`; final completed reports wait for every submitted snapshot to be persisted, and explicit dumps drain before reporting success.
- Worker errors become visible at the next submission/drain and are written to the performance report, with `FAILED_SNAPSHOT_IO` rather than quietly claiming full success.
- `close()` drains and shuts down the worker.
- `auditAsyncSnapshotWriter`, wired into normal Gradle `build`/`check`, tests 40 byte-identical synchronous vs asynchronous outputs, actual worker execution, 4-slot boundedness, drain and IO-error propagation.

## What this does *not* do

- It does not move strategic decisions, kingdom mutation, pathfinding, movement simulation, physical regiments, blocks or chunk access to another thread.
- It does not improve unrecorded gameplay where snapshot recording is off.
- It does not prove server TPS gain merely by increasing CPU usage; snapshot capture still runs on the main thread.
- It does not implement worker-count scaling (this first unit uses **one** worker in addition to the server thread). Further parallelism needs immutable calculation snapshots and deterministic main-thread commit.

## Real-Minecraft benchmark

`.github/workflows/realmforge-async-ab.yml` tests `false` then `true` modes against the exact feature-branch source, with eight founding kingdoms, Minecraft 1.21.1, and **100 real strategic cycles** each. Temporary CI commands are injected only into the disposable runner checkout from the previously validated test-lab harness; the feature branch and development source remain unmodified by instrumentation.

The tests require:
1. Real NeoForge server startup and eight real NPC kingdoms.
2. 100/100 completed cycles and 18,000 virtual movement steps.
3. Complete original KingdomSimulationDebugger snapshots, event timeline, and clean server shutdown.
4. No IO errors; asynchronous mode performs actual background writes, synchronous mode performs none.
5. Compare simulation wall time, server-thread CPU, `ECONOMIC_DEBUGGER_SNAPSHOT`, `LOGGER_SNAPSHOT_CAPTURE`, `LOGGER_SNAPSHOT_SUBMIT`, worker CPU and queue wait.

**Benchmark interpretation:** One A/B on GitHub-hosted CPUs is provisional due to runner variability and simulation nondeterminism; repeat on the same hardware and test 300–1,000 cycles before enabling by default. Improved snapshot processing does not demonstrate multicore kingdom AI.

## Later iteration

After successful real-server parity, profile main-thread economic and military calculation stages. Choose a **pure read-only strategic scoring** function, feed immutable input snapshots to a bounded executor, and apply results only on the server thread with deterministic ordering, stale-result checks and a single-thread fallback. Compare with controls using the same game rules.
