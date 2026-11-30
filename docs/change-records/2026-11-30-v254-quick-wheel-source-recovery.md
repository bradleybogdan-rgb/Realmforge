# 2026-11-30 — v25.4 five-command quick-wheel source recovery

**Status:** merged into main via commit `506419f92cb2396086672988c9303a629f0aca8b`; full source-build and in-world verification remain pending.  
**Baseline main:** `f0cfbe3f0debf6eb5347dd42d663ea25302f6618`.  
**Recovery branch:** `recovery/v254-quick-wheel-current-main-2026-11-30`.

## Intent / requested behavior

Recover the bounded five-command v25.4 quick wheel for selected player regiments, accessible from the existing Commander screen. This is not a recreation of the unrecovered companion/Dragonborn UnifiedWheel.

## Before and after

- **Before:** the five-command source contract existed on the stacked v25.4 recovery branch, but the current main Commander screen had no quick-wheel entry or screen.
- **After (isolated PR):** the Commander menu opens the recovered five-entry quick screen. Guard, Stay, Hunt and Targets use existing safe paths; Follow remains visibly pending and disabled.

## Files and systems touched

- `src/main/java/com/bannerclaim/V254QuickWheelScreen.java`
- `src/main/java/com/bannerclaim/V254WheelContract.java`
- `src/audit/java/com/bannerclaim/V254WheelContractAudit.java`
- `src/audit/java/com/bannerclaim/V251WheelLayoutAudit.java`
- `src/main/java/com/bannerclaim/RegimentWheelScreen.java`
- `build.gradle`
- `.github/workflows/source-build-and-traceability.yml`
- `tools/audit_v254_quick_wheel_source_contract.py`
- `tools/audit_v254_quick_wheel_screen_simulation.py`
- This change record.

## Save and network compatibility

No packet, protocol, NBT, SavedData, registry, entity, progression, or world-save schema changes. Guard, Stay and Hunt reuse existing owner-checked server order actions. Targets cycles existing client target modes. Follow sends no command. The screen is for player regiments only, does not pause the game, and ESC returns to Commander.

## Tests and results

- **PASS:** V25.4 wheel-layout audit — 23 assertions.
- **PASS:** quick-wheel source contract — 18 assertions.
- **PASS:** Java 21 screen simulation against minimal Minecraft API stubs — 19 assertions.
- **PASS:** quick-wheel Java 21 contract audit — 28 assertions.
- Hosted source-build workflow run [#46408387284](https://github.com/bradleybogdan-rgb/Realmforge/actions/runs/46408387284) executed all pre-build audits successfully.
- **Full NeoForge compile failed at `compileJava`** on the existing Holding/V94 dependency gaps. The normalized compiler diagnostic and warning sets matched baseline run [#46399967741](https://github.com/bradleybogdan-rgb/Realmforge/actions/runs/46399967741): zero PR-only diagnostics or warnings.
- In-world UI, multiplayer, selection and shader checks remain unverified. No source-built JAR is claimed.

## Artifact provenance

Merged via PR #154: https://github.com/bradleybogdan-rgb/Realmforge/pull/154. Ported the five-command quick-wheel screen and contract from PR #51 (`recovery/v254-five-command-wheel-source-20261115`, source head `bbd762f2ce1ecd2e0cd962de77c3671d846d528b`). The source branch's `V254QuickWheelScreen.java` Git blob was `c39dc23dad30110ea30bb3b6b657db7269cf8369`; its `V254WheelContract.java` Git blob was `5f198ea0ede89389d0fe8fbc9e5049339d8ddad3`.

The existing v25.4 layout/text/marker helpers and patrol-origin ring integration are already present on current main; they are not duplicated or reworked in this PR.

## Rollback / removal

Revert the merge commit, or remove the quick-wheel entry and screen/contract files, isolated layout and quick-wheel audits/tasks, workflow steps, simulation/source-contract scripts, and this change record. No save migration is required.
