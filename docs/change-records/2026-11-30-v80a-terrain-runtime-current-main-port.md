# 2026-11-30 — V80a terrain and guarded ArchitectureLab current-main source port

**Status:** Draft source recovery; not merged.
**Baseline main:** `5fda31eea6b53c1da9310bed69205410a4283d87`.
**Branch:** `recovery/v80a-terrain-runtime-current-main-2026-11-30-r1`.

## Intent / requested behavior

Port the recoverable V80a terrain planner and explicitly opt-in ArchitectureLab source onto the current main tree, together with the missing holding-footprint state and replacement guard APIs already referenced by current-main construction code. The source port is deliberately kept in a draft because the full build still has unrecovered V94 bridge dependencies and there is no in-world test.

## Before and after

- Before: current-main Ledger/Holding source references `HoldingTerrain`, `ArchitectureLab.resolve`, the persistent footprint flags, and `NpcHoldTower.canReplace/revisionFor`; these sources/APIs were absent.
- After (draft branch): exact archived `HoldingTerrain`, ArchitectureLab source, bounded claim guard, and save-compatible footprint fields are ported, with source contracts and isolated Java 21/NeoForge compile tasks. Existing callers are not rewritten. No JAR is produced by this draft.

## Files and systems touched

- `src/main/java/com/bannerclaim/HoldingTerrain.java` — exact recovered transactional terrain plan/apply/journal/restore source.
- `src/main/java/com/bannerclaim/ArchitectureLab.java` and its empty test dimension resource.
- `src/main/java/com/bannerclaim/ClaimEvents.java` — dimension claim guard.
- `src/main/java/com/bannerclaim/NpcHoldTower.java` — read-only replacement guard and revision selector.
- `src/main/java/com/bannerclaim/NpcKingdomManager.java` — saved footprint flags with old-save defaults.
- `src/audit/java/com/bannerclaim/ArchitectureLabCompileStubs.java` — compile-only stubs, not part of main.
- Three source-contract audits plus two isolated Java 21 compile tasks; workflow wiring and this record.

## Save and network compatibility

No packets, protocol, registry, entity, or network changes. Two additive Territory booleans are saved: absent `legacyFootprint` defaults to legacy mode and absent `bufferedFootprint` defaults false. The replacement guard is read-only. `revisionFor` is reconstructed from the archived JAR mapping (catalogue revision 12, legacy revision 11), not recovered verbatim from Java source. Terrain journaling and conditional restoration are source-recovered but not validated against a real save or live block entities. The ArchitectureLab is permission-4/JVM-opt-in and refuses dimensions with claims; its experimental placement may leave partial blocks in its disposable dimension on interruption.

## Tests and results

- The existing main terrain-math and footprint-policy audits remain unchanged.
- This branch adds source contracts for ArchitectureLab, Territory defaults/guard, and the terrain planner.
- It adds isolated compilation of the exact `HoldingTerrain` and `ArchitectureLab` source against the NeoForge/Minecraft compile classpath.
- Hosted source-build run [#46489648119](https://github.com/bradleybogdan-rgb/Realmforge/actions/runs/46489648119): HoldingTerrain source contract (20 checks), ArchitectureLab contract (26 assertions), and holding footprint/tower contract (26 checks plus 4 NBT compatibility cases) all passed.
- Both isolated Java 21/NeoForge compile tasks passed: `HoldingTerrain` and `ArchitectureLab` compiled against the actual compile classpath.
- Full `compileJava` failed on 3 unique V94 bridge errors. Main baseline [#46477008775](https://github.com/bradleybogdan-rgb/Realmforge/actions/runs/46477008775) had 15 unique errors / 21 warnings; this PR had 3 errors / 21 warnings. Twelve diagnostics were removed and no new error or warning diagnostics appeared. The remaining 3 errors are the missing `FeudalIndependenceV94` / `PlayerWarFatigueV94` calls in `LedgerWebBridge`.
- Other hosted recovery audits on this head passed: Dragonborn graph fuzz [#46489648342](https://github.com/bradleybogdan-rgb/Realmforge/actions/runs/46489648342), DragonBreathRules fuzz [#46489647930](https://github.com/bradleybogdan-rgb/Realmforge/actions/runs/46489647930), and RFH1 bounded parser [#46489647956](https://github.com/bradleybogdan-rgb/Realmforge/actions/runs/46489647956).
- No source-built JAR, live placement, save round-trip, or multiplayer test is claimed.
- Container Git clone was unavailable because network DNS failed; no local runtime compile was performed.

## Artifact provenance

- `HoldingTerrain.java`: exact archived source SHA-256 `f949593041fa74fb1f0a2a8adc15fabc0a8b466e1afe353c1627d8bc78325177`, from the V80a full-source archive SHA-256 `6d182653d9faa75bd5d91cf1398efe027e4ed4b11546c93b3b9d0c313f60d0d5`.
- ArchitectureLab source: recovered from the preserved PR #90 experiment; its current-main port is source-contract and isolated-compile checked only.
- The 264 fixture archive is not transferred here. Main's 24 current pack blobs do not match the materialized archive SHA readback; 240 packs remain absent. Catalogue readiness remains gated.

## Rollback / removal

Revert the draft branch/PR. Remove the recovered terrain/lab source, dimension resource, claim guard, Territory flags and replacement APIs, compile-only stubs, source-contract tools, Gradle task/workflow wiring, and this record. No save migration or cleanup is required until the source is validated and integrated.