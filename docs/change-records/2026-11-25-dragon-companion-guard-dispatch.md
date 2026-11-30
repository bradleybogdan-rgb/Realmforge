# 2026-11-25 — Unified Dragon companion Guard dispatch correction

**Status:** Draft source recovery. Static exact-source integration review found a no-op path; corrected on an isolated branch. Full NeoForge compilation and in-world testing remain unverified.
**Base / merge-base:** `98e7da42db2e3927da7cddbb7df87aa57e14ffb0`.
**Affected runtime file:** `src/main/java/com/bannerclaim/UnifiedWheelServer.java`.
**Original main blob:** `b70d106fa8d2d3a962ced71fe980d2aacac20adb`.
**No save or protocol changes.**

## Defect and correction

The unified wheel's Guard action for a DragonCompanion was accepted by `UnifiedWheelServer.handle`, but only wrote `rf_wheel_order=guard` to persistent entity data. Current `DragonGameplayV21` / `DragonWarOrders` do not consume that marker. This left the wheel's Guard order without the active companion-order path.

The branch now dispatches `HUNT_NEUTRAL` through `DragonGameplayV21.issueSelected` after the existing server-side entity-distance and owner checks. The existing authoritative handler maps that action to the active guard mode/anchor, and the tick path processes guard through `DragonGameplayV21.specialTick`. Both individual and selected-dragon wheel intents use the same server branch.

## Validation and limits

- **PASS:** Independent exact-source contract port: **15/15** predicates against the fetched current-main source blobs and the modified branch's exact server-handler blob. Checks include owner/range gates, order wrapper and enum, guard mode/anchor, tick handler, packet path, and both wheel intents. This port was run in the tool runtime, not from a full checkout.
- **PASS:** Updated committed audit `tools/audit_dragon_companion_guard.py` self-test executed from an isolated temporary file after exact Git-blob SHA verification (`4cb0d45bf4dc0885022e10596558ebe37965c4f1`): **13 assertions**, exit code 0.
- **PENDING:** committed Python audit from a full checkout, Java/NeoForge build, actual packet/GUI path, dedicated-server and in-world behavior. Hosted runnerless failures are not compilation verdicts.
- **CI:** current-main PR runs [45708510962](https://github.com/bradleybogdan-rgb/Realmforge/actions/runs/45708510962) (Guard contract) and [45708511239](https://github.com/bradleybogdan-rgb/Realmforge/actions/runs/45708511239) (source build) completed as failures before recorded steps; job payloads were `steps:null` and log retrieval returned 404. No retries were initiated.
- **Compatibility:** no new payload, protocol, NBT key, registry, entity, SavedData or world migration. Existing `unit_guard` client intent remains the same.
- **Rollback:** revert the single runtime change and remove the audit, workflow and this record. No save cleanup required.

## Files

- `src/main/java/com/bannerclaim/UnifiedWheelServer.java` — one-line dispatch replacement.
- `tools/audit_dragon_companion_guard.py` — 15 exact-source contract predicates and 13 self-test assertions.
- `.github/workflows/dragon-companion-guard-contract.yml` — source contract CI.
- This record.

## Provenance

The original v25.4 quick-wheel archive in `recovery/2026-11-v254-command-wheel/authored/` remains untouched. The recovered five-command wheel remains incomplete for Follow and original companion outer-ring actions; this correction only fixes current Guard dispatch. The original draft PR #121 branch is retained for provenance; this current branch is based directly on `main` at `98e7da42db2e3927da7cddbb7df87aa57e14ffb0`.


## 2026-11-27 — isolated Java 21 dispatch compile fixture

- Fresh exact-source contract recheck against current main 10cf79c135fd0994fdfa96ae10bffc5ee82ff38c and the PR handler/dependency blobs: 15/15 predicates passed.
- A temporary javac --release 21 harness compiled the copied Guard branch body against synthetic API stubs and executed 9 assertions. It verified the call compiles with the issueSelected(ServerPlayer, DragonCompanion, String) shape, forwards player/entity and HUNT_NEUTRAL, dispatches once, and does not consume a non-Guard intent. This is a branch-body fixture, not a production-file or NeoForge compile.
- Added tools/audit_dragon_companion_guard_dispatch_compile.py to extract and compile the exact branch body from a full checkout. Its synthetic checkout self-test passed the same 9 assertions. The CI workflow now installs Java 21 and runs this audit.
- Still unverified: full Gradle/NeoForge compile, actual packet/client/server behavior, and in-world Guard response. Hosted runner allocation remains blocked before steps; no retry was initiated.


## 2026-11-27 — Reconciled Guard-dispatch recovery onto latest main

- **Current main:** `10cf79c135fd0994fdfa96ae10bffc5ee82ff38c`; **prior PR head preserved:** `9ed403c5e9d8b6c4cb7cd102c0734c6c20a2fd4e`.
- The reconciliation commit uses main as parent 1 and the prior PR head as parent 2. This retains rollback/provenance while bringing the branch to current-main ancestry.
- Current-main comparison previously showed 11 ahead / 4 behind and five intended changed files; the merge-base was `98e7da42db2e3927da7cddbb7df87aa57e14ffb0`. The four main-only commits are not transplanted as PR changes.
- **PASS:** exact-source contract recheck, 15/15 predicates, using the fetched branch handler blob `4afa015c07cadb425493eba0695166425cf6e2ea` and main dependency blobs: `DragonGameplayV21.java` `e02596f785669918001aa1c9ccb67d2c09b90a7a`, `DragonWarOrders.java` `6f81dedac2bd9e09227d6db1e2c6002d54c0ea09`, `DragonPackets.java` `1b7dfb0b06fd6937004d688a8def0039e666a80f`, and `UnifiedWheelActions.java` `1a438962315d0dd2e47e313d1d05c75ecf896c46`.
- **PASS:** Java 21 synthetic dispatch fixture, 9 assertions. It compiled and executed the copied exact dispatch branch body against stub API shapes; this is not a production-source or NeoForge compile.
- **Still unverified:** committed checkout-based audit execution, full Gradle/NeoForge compile, actual server packet/runtime, dedicated server and in-world Guard behavior. Hosted CI runner allocation is still blocked before steps; no retry.
- Compatibility/rollback remains unchanged: no save, NBT, payload, protocol, registry or migration change; revert to prior branch head `9ed403c5e9d8b6c4cb7cd102c0734c6c20a2fd4e` or remove the isolated dispatch correction and its audit/workflow/record.


## 2026-11-28 — Reconcile onto latest main (branch-only)

- Latest main: `43372f93af8ae8a771da5d0c5d47defe6c91d65e`; prior PR head preserved as the second parent of the reconciliation commit: `c09807cca9c10f4a47ba28375c412ccc37740557`.
- Fresh direct comparison against main retains the seven intended files only. Four dependency files were fetched from both refs and their blob SHA values match exactly.
- Fresh independent exact-source contract: **20/20 checks** (15 dispatch/owner/range/order/tick/packet/wheel predicates plus four dependency blob identities and a seven-path scope check). This was a JavaScript mirror over freshly fetched exact source, not execution of the committed Python audit or a production Java compile.
- Previously recorded extracted Java 21 fixtures (9 dispatch assertions and 26 order assertions) are carried, not rerun here. Full NeoForge/Gradle and in-world behavior remain unverified.
- Hosted CI continues to fail before runner assignment (`steps:null`, no logs); no retry.
- No save, NBT, registry, protocol, packet, progression or world migration change. This commit reconciles the **PR branch only**, not main.
- Rollback: return the PR branch to prior head `c09807cca9c10f4a47ba28375c412ccc37740557` or revert the reconciliation commit; that prior head remains parent 2.
