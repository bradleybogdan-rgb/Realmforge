# 2026-11-29 — Unified Dragon companion Guard dispatch, clean current-main port

**Status:** Draft recovery. The isolated runtime correction is contract-tested; full NeoForge compilation and in-world testing remain unverified.
**Base main at port:** `6ea5e07ca70f8e39ea532861b239ce0f7f493968`.
**Branch:** `recovery/dragon-companion-guard-current-main-2026-11-29`.
**Provenance:** Clean one-line port of the preserved Guard-dispatch correction from PR #125. PR #125/#121 and their histories remain untouched. No stale build.gradle or wing-contract stack is transplanted.

## Intent / requested behavior

Make the Unified Wheel's DragonCompanion Guard intent activate the existing authoritative DragonGameplayV21 order path instead of persisting an unconsumed marker. If the order is rejected by its tighter authoritative gate, show a concise rejection message.

## Before and after

**Before:** The Unified Wheel accepts the `unit_guard` intent for an owned DragonCompanion inside the existing 128-block server-handler range gate, but writes `rf_wheel_order=guard` to persistent entity data. The active DragonGameplayV21/DragonWarOrders path does not consume that marker.

**After:** The port dispatches `HUNT_NEUTRAL` through `DragonGameplayV21.issueSelected` after the existing ownership and distance checks. The active order maps the action to guard mode/anchor, research staying state and the existing tick path. Individual and selected-dragon intents remain unchanged. A concise rejection message is sent when the authoritative order returns false (dead companion or outside its 32-block order gate); the intent is still consumed and the authoritative gate is not loosened.

## Source identities

- Main UnifiedWheelServer before port: `b70d106fa8d2d3a962ced71fe980d2aacac20adb`.
- Ported handler from the preserved recovery branch: `4afa015c07cadb425493eba0695166425cf6e2ea`; the only production difference against current main at the port was the Guard marker replaced with the active dispatch, then rejection feedback added.
- Main dependencies: DragonGameplayV21 `e02596f785669918001aa1c9ccb67d2c09b90a7a`; DragonWarOrders `6f81dedac2bd9e09227d6db1e2c6002d54c0ea09`; DragonPackets `1b7dfb0b06fd6937004d688a8def0039e666a80f`; UnifiedWheelActions `1a438962315d0dd2e47e313d1d05c75ecf896c46`.

## Files and systems touched

- `src/main/java/com/bannerclaim/UnifiedWheelServer.java` — isolated Guard dispatch and rejection feedback.
- `tools/audit_dragon_companion_guard.py` — exact-source predicates.
- `tools/audit_dragon_companion_guard_dispatch_compile.py` — extracted dispatch fixture.
- `tools/audit_dragon_companion_guard_order_compile.py` — extracted order fixture.
- `.github/workflows/dragon-companion-guard-contract.yml` — path-filtered source/Java fixture contract.
- This record.

## Save and network compatibility

No new packet, protocol, NBT, SavedData, registry, entity, world-save or migration change. Existing client intent is unchanged. No save cleanup is required on rollback.

## Tests and results

- **PASS:** Exact-source integration mirror, 15/15 initial predicates, against fetched main dependencies and corrected handler: owner/range gates, authoritative order, guard mode/anchor, special tick, packet path and both client intents.
- **PASS:** The committed Python contract audit self-test: 15/15.
- **PASS:** OpenJDK 21.0.12.1 branch-body fixture: 9 assertions, forwarding player/entity/action, single dispatch and non-Guard non-consumption.
- **PASS:** OpenJDK 21.0.12.1 extracted order-method fixture: 26 assertions, inclusive 32-block acceptance, guard mode/anchor, owner/range/dead/missing/server-level rejection, Follow/Stay/Hunt mapping, neutral-target toggle and unsupported actions. The fixture was independently reconstructed from exact fetched order-method/enum blocks; it is not a full production compile.
- **PASS (hosted):** Guard contract run [46353638622](https://github.com/bradleybogdan-rgb/Realmforge/actions/runs/46353638622) ran self-test, source contract, dispatch fixture and order fixture successfully.
- **BLOCKED (hosted):** Source-build run [46353638817](https://github.com/bradleybogdan-rgb/Realmforge/actions/runs/46353638817) failed at the reversible-change-record gate before compile. The record now includes the required sections; that gate/build must rerun.
- **NOT VERIFIED:** Full Gradle/NeoForge compile, actual payload/client/server, dedicated server, actual entity behavior or in-world Guard.

## Artifact provenance

The source port was recovered from preserved Guard dispatch PR #125, retaining the clean current-main scope rather than transplanting its stale build/wing/target-policy stack. Dependency source identities are listed above. Validation fixtures are intentionally reconstructed harnesses, not claims of full production-source compilation.

## Rollback / removal

Revert the isolated Guard dispatch/rejection-feedback branch and remove its three audit files, contract workflow and this change record; no save cleanup. The rollback is bounded to these six files.
