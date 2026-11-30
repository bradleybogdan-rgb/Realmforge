# 2026-11-29 — Unified Dragon companion Guard dispatch, clean current-main port

**Status:** Draft recovery. Runtime correction is isolated; hosted CI, full NeoForge compilation and in-world testing remain unverified.
**Base main:** `6ea5e07ca70f8e39ea532861b239ce0f7f493968`.
**Branch:** `recovery/dragon-companion-guard-current-main-2026-11-29`.
**Provenance:** Clean one-line port of the preserved Guard-dispatch correction from PR #125. PR #125/#121 and their histories remain untouched. No stale build.gradle or wing-contract stack is transplanted.

## Defect and correction

The Unified Wheel accepts the `unit_guard` intent for an owned DragonCompanion inside the existing 128-block server-handler range gate, but writes `rf_wheel_order=guard` to persistent entity data. The active DragonGameplayV21/DragonWarOrders path does not consume that marker.

The port dispatches `HUNT_NEUTRAL` through `DragonGameplayV21.issueSelected` after the existing ownership and distance checks. The active order maps the action to guard mode/anchor, research staying state and the existing tick path. Individual and selected-dragon intents remain unchanged.

## Source identities

- Main UnifiedWheelServer before port: `b70d106fa8d2d3a962ced71fe980d2aacac20adb`.
- Ported one-line handler from the prior recovery branch: `4afa015c07cadb425493eba0695166425cf6e2ea`; compared against current main, the only differing line is the Guard marker replaced with the active dispatch.
- Main dependencies: DragonGameplayV21 `e02596f785669918001aa1c9ccb67d2c09b90a7a`; DragonWarOrders `6f81dedac2bd9e09227d6db1e2c6002d54c0ea09`; DragonPackets `1b7dfb0b06fd6937004d688a8def0039e666a80f`; UnifiedWheelActions `1a438962315d0dd2e47e313d1d05c75ecf896c46`.

## Validation

- **PASS:** Exact-source static integration mirror, **15/15** predicates against the freshly fetched current-main dependencies and corrected handler: owner/range gates, authoritative order, guard mode/anchor, special tick, packet path and both client intents.
- **PASS:** Exact committed Python contract audit blob `f2fe7436811b9076eb6b4516d0b787d8fd16b289` was copied, Git-blob hash verified and its synthetic self-test executed: **15/15**.
- **PASS:** OpenJDK 21.0.12.1 `javac --release 21`/execution of a branch-body fixture: **9 assertions**, forwarding player/entity/action, single dispatch and non-Guard non-consumption.
- **PASS:** OpenJDK 21.0.12.1 extracted order-method fixture: **26 assertions**, covering inclusive 32-block acceptance, guard mode/anchor, owner/range/dead/missing/server-level rejection, Follow/Stay/Hunt mapping, neutral target toggle and unsupported actions. The fixture was independently reconstructed from exact fetched order-method/enum blocks; it is not a full production compile.
- **NOT VERIFIED:** Full Gradle/NeoForge compile, real payload/client/server, dedicated server, actual entity behavior or in-world Guard. Hosted runner assignment remains blocked before steps; no compile verdict.

## Compatibility and rollback

No new packet, protocol, NBT, SavedData, registry, entity, world-save or migration change. Existing client intent is unchanged. Rollback is the single runtime dispatch line plus the three audit files, workflow and this record; no save cleanup.

## Files

- `src/main/java/com/bannerclaim/UnifiedWheelServer.java` — one-line active dispatch correction.
- `tools/audit_dragon_companion_guard.py` — 15 static-source predicates.
- `tools/audit_dragon_companion_guard_dispatch_compile.py` — extracted branch fixture.
- `tools/audit_dragon_companion_guard_order_compile.py` — extracted order fixture.
- `.github/workflows/dragon-companion-guard-contract.yml` — path-filtered source/Java fixture contract.
- This record.

 
## November 29 follow-up — failure feedback for the authoritative 32-block order gate

- The Unified Wheel’s existing outer handler permits a companion within 128 blocks; `DragonGameplayV21.order` has the tighter authoritative 32-block gate. Previously, the Guard dispatch ignored `issueSelected` returning `false`, silently consuming the wheel intent.
- The Guard branch now emits a concise failure message when the authoritative order rejects the request (dead dragon or outside 32 blocks), while still consuming the wheel intent and preserving the existing ownership/128-block handler checks and authoritative order gate.
- The dispatch fixture now exercises success and rejected dispatch, feedback/no-feedback behavior and non-Guard pass-through. The source-contract audit additionally pins the rejection-feedback branch and the 32-block gate.
- No save, NBT, packet, protocol, registry, entity, world migration or target-policy change.
- Validation after fetch-back: 10/10 exact-source predicates executed against the fetched branch blobs; an independently reconstructed Java 21 branch fixture passed 13 assertions. The committed Python self-test was not executed from a full checkout. Hosted Actions and full NeoForge build remain unavailable.
- Rollback: revert the Guard branch feedback addition and the corresponding two audit updates; no save cleanup.


## November 30 follow-up — workflow action pinning

- Replaced floating `checkout@v4`, `setup-python@v5`, and `setup-java@v4` references in the recovery-only contract workflow with the same SHA-pinned checkout and setup-java actions used by current main. The audit scripts use Python's standard library, so the separate setup-python action was removed; runner `python3` is used.
- Added `permissions: contents: read` and shallow checkout.
- Workflow-only hardening; production source and save/network behavior are unchanged. Hosted execution remains blocked before runner assignment, so this change has not been runner-validated.
