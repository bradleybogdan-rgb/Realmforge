# Adaptive real-Minecraft simulation checkpoints (isolated CI prototype)

The `cycles` property in `ci/realmforge/test_request.json` is a **maximum cycle budget**. A request may include `stop_on`, causing the test to monitor actual NeoForge `KingdomSimulationDebugger.EVENT_TIMELINE.jsonl` events and stop as soon as a testable condition has occurred. This is *not* a Python replacement of the game's AI.

Example (smoke test of early-stop instrumentation):

```json
{
  "source_sha": "<exact 40-character development commit SHA>",
  "cycles": 1000,
  "seed": 713317,
  "stop_on": {
    "kind": "history_contains",
    "text": "POLITICS WAR DECLARED:",
    "min_occurrences": 1,
    "min_cycles": 20,
    "check_every_cycles": 10
  }
}
```

Other monitor:
```json
"stop_on": {
  "kind": "war_redeclared_after_strategic_peace",
  "min_occurrences": 2,
  "min_cycles": 20,
  "check_every_cycles": 10
}
```
This monitors an actual same-pair `POLITICS STRATEGIC PEACE` followed by a subsequent `POLITICS WAR DECLARED`; it does not claim every renewed war is a pathological loop. The first matched redeclaration may not fully diagnose cause or effect; use the preserved evidence to examine production campaign feasibility, troop orders, and treasury.

### Runner behavior

1. Boot the real Java 21 NeoForge 1.21.1 dedicated server and eight kingdoms on the exactly pinned source, as with existing CI.
2. Poll `npckingdom ci status` over RCON; only at `check_every_cycles` boundaries issue `npckingdom ci checkpoint`. This calls the game's **existing** recorder dump and flush, creating the current full in-game state snapshot without mutating production AI.
3. Incrementally parse only newly flushed `HISTORY` events. Deduplicate identical paired-kingdom history copies.
4. Once the configured trigger and minimum cycle floor are reached, call `npckingdom ci cancel`, which invokes the original game's `stopFastForward(server, false)`. The game writes `PERFORMANCE_REPORT.json` with status `CANCELED` and final `SNAPSHOT_*_SIMULATION_CANCELED.json`.
5. Verify the real game's completed cycle count, 180 movement steps per complete economic cycle (plus allowable partial steps), eight final kingdoms, snapshot count, event timeline, and clean server shutdown. Mark the test `PASSED_EARLY_STOP`, never `PASSED` for an uncompleted budget.
6. Upload partial trace and the exact trigger evidence. Any unprompted cancellation or missing recorder files **fails**.

Without `stop_on`, the same runner requires all requested cycles, just like the original CI.

A successful early stop means **the evidence was captured**, *not* that a gameplay bug was fixed. Diagnose, change the gameplay source on a separate experiment branch, run focused regression tests, and only then run the next long-horizon test. Use full 1,000-cycle validation on unchanged final code only when you need to measure overall stability across independent worlds.

All RCON `ci` commands are inserted into a temporary GitHub worker checkout and exist only when `REALMFORGE_CI_TESTMODE=true`. These scripts are not merged into the playable mod or `main`.
