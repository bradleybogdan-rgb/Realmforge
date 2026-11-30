# 2026-11-30 — V80a terrain and guarded ArchitectureLab port onto current main

**Status:** Draft source recovery; not merged. Current-main Ledger compile callsites reconciled; vassalization explicitly gated pending exact-source recovery.
**Baseline main:** `69c2a0297cd77a70da92fd24148d8fc34e69b0a5`.
**Branch:** `recovery/v80a-terrain-runtime-current-main-69c2-2026-11-30-r2`.
**Supersedes:** PR #161's port based on `5fda31eea6b53c1da9310bed69205410a4283d87`; that older branch's full compile was blocked by three V94 bridge callsites on its stale base.

## Intent / requested behavior

Port the recoverable V80a terrain planner and explicitly opt-in ArchitectureLab source to the current main tree. Include the additive Territory footprint defaults, read-only replacement guard, and catalogue/legacy revision selector that the recovered holding source references. This increment is deliberately draft: source contracts and compile audits are not proof of world-save safety or in-world terrain restoration.

Main commit `69c2a029` replaced the older LedgerWebBridge path that produced the three missing V94 symbols on PR #161's base. The port is revalidated on this newer main, not presumed compatible from the earlier run.

## Before and after

- Before: current-main Ledger/Holding source references the recovered terrain/lab APIs and footprint behavior, but the planner, ArchitectureLab experiment and additive footprint/replacement APIs were absent.
- After (draft branch): recovered `HoldingTerrain`, ArchitectureLab source, bounded claim guard, and save-compatible footprint fields are ported, with source contracts and isolated Java 21/NeoForge compile tasks. No JAR is produced by this draft.

## Files and systems touched

- `src/main/java/com/bannerclaim/HoldingTerrain.java` — recovered transactional terrain plan/apply/journal/restore source.
- `src/main/java/com/bannerclaim/ArchitectureLab.java` and its empty test dimension resource.
- `src/main/java/com/bannerclaim/ClaimEvents.java` — dimension claim guard.
- `src/main/java/com/bannerclaim/NpcHoldTower.java` — read-only replacement guard and revision selector.
- `src/main/java/com/bannerclaim/NpcKingdomManager.java` — saved footprint flags with old-save defaults.
- `src/audit/java/com/bannerclaim/ArchitectureLabCompileStubs.java` — compile-only stubs, not part of main.
- Three source-contract audits plus two isolated Java 21 compile tasks; workflow wiring and this record.

## Save and network compatibility

No packets, protocol, registry or entity changes. Two additive Territory booleans are serialized: absent `legacyFootprint` defaults to legacy mode and absent `bufferedFootprint` defaults false. The replacement guard is read-only. `revisionFor` is reconstructed from archived JAR behavior (catalogue fixtures map to revision 12, legacy to 11), not verbatim recovered Java source.

The terrain planner and journal/restore source are recovered but not wired into player or NPC construction in current main. No live block writes, save round-trip, block-entity restoration or multiplayer test is claimed.

ArchitectureLab requires the explicit JVM property and permission 4, refuses dimensions with claims and never force-loads chunks. Its experimental placement is bounded, but interruption can leave partial blocks in the disposable dimension; it has no automatic rollback and must not be promoted as a playable feature.

## Tests and results

- **Current port:** pending hosted revalidation. The first source-build run [#46503803614](https://github.com/bradleybogdan-rgb/Realmforge/actions/runs/46503803614) failed at the reversible-record gate before compilation because the headings were not exact; this record was corrected. No compile result is inferred from that gate failure.
- Current RFH1 bounded parser run [#46503803404](https://github.com/bradleybogdan-rgb/Realmforge/actions/runs/46503803404) passed. DragonBreathRules fuzz [#46503803306](https://github.com/bradleybogdan-rgb/Realmforge/actions/runs/46503803306) and Dragonborn graph fuzz [#46503803328](https://github.com/bradleybogdan-rgb/Realmforge/actions/runs/46503803328) were in progress at this record update.
- Prior PR #161 base evidence only: HoldingTerrain source contract (20 checks), ArchitectureLab contract (26 assertions), holding footprint/tower contract (26 checks and 4 NBT cases) and both isolated Java 21/NeoForge compile tasks passed in run #46489648119. That old-base full compile failed on three V94 bridge errors; those results are not a current-main compile verdict.
- No current-main source-built JAR, live placement, save round-trip, block-entity restoration or multiplayer test is claimed.

## Artifact provenance

- `HoldingTerrain.java`: exact archived source SHA-256 `f949593041fa74fb1f0a2a8adc15fabc0a8b466e1afe353c1627d8bc78325177`, from the V80a full-source archive SHA-256 `6d182653d9faa75bd5d91cf1398efe027e4ed4b11546c93b3b9d0c313f60d0d5`.
- ArchitectureLab source: recovered from the preserved PR #90 experiment; this current-main port is source-contract and isolated-compile checked only.
- The 264 fixture archive is not transferred here. Main's 24 current pack blobs do not match the materialized archive SHA readback; 240 packs remain absent. Catalogue readiness remains gated.

## Rollback / removal

Revert this draft branch/PR. Remove the recovered terrain/lab source, dimension resource, claim guard, Territory flags and replacement APIs, compile-only stubs, source-contract tools, Gradle task/workflow wiring, and this record. No save migration or cleanup is required until the source is validated and integrated. The additive NBT fields and live restoration behavior have not been round-trip tested.


## Current-main Ledger compile-blocker reconciliation (2026-11-30)

- Replaced the missing `DiplomacyManager.cultureForTeam` / `rgbHexForTeam` calls with existing `LedgerV94Ext.playerCulture` and `playerRgbColor` methods.
- Routed kingdom creation through the existing `LedgerV94Ext.establishKingdom` API, passing the validated hexadecimal color string instead of an integer to an absent overload.
- The referenced `FeudalIndependenceV94.handlePlayerAction` source was not found in main, the visible recovery tree, or the searched source history. The Web Ledger vassalize action is therefore explicitly gated with a clear error; no replacement vassalization behavior or free transaction is invented.
- Added a pinned source-contract audit for these callsites and gate. Hosted full compilation is pending after this correction.
- No new NBT, SavedData, network, protocol, registry, entity, or world-write changes from the Ledger callsite correction. The vassalize action is unavailable until its source is recovered.

