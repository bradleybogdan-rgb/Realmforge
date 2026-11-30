# 2026-11-30 — v25.4 five-command quick-wheel source recovery

**Status:** isolated recovery PR; full source-build and in-world verification remain pending.  
**Baseline main:** `f0cfbe3f0debf6eb5347dd42d663ea25302f6618`.  
**Recovery branch:** `recovery/v254-quick-wheel-current-main-2026-11-30`.

## Provenance and scope

Ported the five-command quick-wheel screen and contract from the stacked v25.4 recovery branch PR #51 (`recovery/v254-five-command-wheel-source-20261115`, source head `bbd762f2ce1ecd2e0cd962de77c3671d846d528b)). The source branch's `V254QuickWheelScreen.java` Git blob was `c39dc23dad30110ea30bb3b6b657db7269cf8369`; its `V254WheelContract.java` Git blob was `5f198ea0ede89389d0fe8fbc9e5049339d8ddad3`.

The existing v25.4 layout/text/marker helpers and patrol-origin ring integration are already present on current main; they are not duplicated or reworked in this PR.

## Files

- `src/main/java/com/bannerclaim/V254QuickWheelScreen.java`
- `src/main/java/com/bannerclaim/V254WheelContract.java`
- `src/audit/java/com/bannerclaim/V254WheelContractAudit.java`
- `src/main/java/com/bannerclaim/RegimentWheelScreen.java`
- `build.gradle`
- `.github/workflows/source-build-and-traceability.yml`
- `tools/audit_v254_quick_wheel_source_contract.py`
- `tools/audit_v254_quick_wheel_screen_simulation.py`
- This change record.

## Behavior and safety

- Adds a Quick Commands entry to the existing Commander menu.
- Guard, Stay, and Hunt use the existing owner-checked server order actions.
- Targets cycles the existing client target modes/profile editor.
- Follow is visibly pending and disabled. No move-to-player substitute is sent.
- The quick screen is for selected player regiments only; it does not recover the Dragon companion UnifiedWheel.
- No packet, protocol, NBT, SavedData, registry, entity, progression, or world-save schema changes.
- The screen does not pause the game and ESC returns to the original Commander screen.

## Verification

- **Pending PR verification:** Java 21 isolated contract audit, exact-source contract script, and Java 21 screen simulation against minimal API stubs.
- Full NeoForge compilation and in-world UI, multiplayer, selection, and shader checks remain unverified because current main still has the independent Holding/V94 compilation blockers.
- No source-built JAR is claimed.

## Rollback

Revert the merge commit, or remove the quick-wheel entry and screen/contract files, isolated audit/task, workflow steps, simulation/source-contract scripts, and this change record. No save migration is required.
