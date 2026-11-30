# 2026-11-30 — V80a terrain and guarded ArchitectureLab port onto current main

**Status:** Draft source recovery; not merged.
**Baseline main:** `69c2a0297cd77a70da92fd24148d8fc34e69b0a5`.
**Branch:** `recovery/v80a-terrain-runtime-current-main-69c2-2026-11-30-r2`.
**Supersedes:** PR #161's port based on `5fda31eea6b53c1da9310bed69205410a4283d87`; that older branch's full compile was blocked by three V94 bridge callsites on its stale base.

## Intent / scope

Port the recovered V80a terrain planner and explicitly opt-in ArchitectureLab source to the current main tree. Include the additive Territory footprint defaults, read-only replacement guard, and catalogue/legacy revision selector that the recovered holding source references. This increment is deliberately draft: source contracts and compile audits are not proof of world-save safety or in-world terrain restoration.

Main commit `69c2a029` replaced the older LedgerWebBridge path that produced the three missing V94 symbols on PR #161's base. The port is therefore revalidated on this newer main, not presumed compatible from the earlier run.

## Recovered files

- `HoldingTerrain.java`: bounded terrain planning, loaded-chunk and safe-cell checks, preflight, reverse rollback, journal and conditional restoration.
- `ArchitectureLab.java` and `architecture_lab.json`: permission-4/JVM-opt-in disposable dimension experiment; no player/NPC construction callsite.
- `ClaimEvents.java`: bounded claim guard for the disposable lab.
- `NpcHoldTower.java`: read-only `canReplace` guard and `revisionFor` API.
- `NpcKingdomManager.java`: additive per-Territory `legacyFootprint` / `bufferedFootprint` save/load fields.
- `ArchitectureLabCompileStubs.java`: audit-only compile stubs, not production classes.
- Source-contract audits, isolated compile tasks, Gradle/workflow wiring and this record.

## Safety / save / network compatibility

No packets, protocol, registry or entity changes. Two additive Territory booleans are serialized: missing `legacyFootprint` defaults to legacy mode and missing `bufferedFootprint` defaults false. The replacement guard is read-only. `revisionFor` is reconstructed from archived JAR behavior (catalogue fixtures map to revision 12, legacy to 11), not verbatim recovered Java source.

The terrain planner and journal/restore source are recovered but not wired into player or NPC construction in current main. No live block writes, save round-trip, block-entity restoration or multiplayer test is claimed.

ArchitectureLab requires the explicit JVM property and permission 4, refuses dimensions with claims and never force-loads chunks. Its experimental placement is bounded, but interruption can leave partial blocks in the disposable dimension; it has no automatic rollback and must not be promoted as a playable feature.

## Validation

**Pending hosted revalidation on this branch.** Prior PR #161 base evidence is not carried forward as a result for current main: its source contracts and isolated compiles passed, but its full compile failed on three stale LedgerWebBridge V94 references. This branch will record the new run IDs and diagnostics after execution.

## Provenance

- HoldingTerrain exact-source SHA-256: `f949593041fa74fb1f0a2a8adc15fabc0a8b466e1afe353c1627d8bc78325177`.
- V80a full-source archive SHA-256: `6d182653d9faa75bd5d91cf1398efe027e4ed4b11546c93b3b9d0c313f60d0d5`.
- ArchitectureLab experiment source is preserved in PR #90's history.
- The 264 RFH1 fixture archive is not transferred to main; 240 packs remain absent and catalogue readiness remains closed.

## Rollback

Revert this PR's merge commit if later promoted. Remove the recovered terrain/lab source, dimension resource, claim guard, Territory fields/defaults, replacement APIs, audit-only stubs, source-contract tools, Gradle/workflow wiring and record. No packet or registry migration is introduced. The additive NBT fields and live restoration behavior have not been round-trip tested; do not merge until that validation and in-world checks are completed.
