# 2026-11-30 — V80a asset audit and current-main source reconciliation

**Status:** Verified source/archive audit only. Documentation-only change; no runtime behavior, save migration, network or registry changes. Full source-built JAR and v25.4 parity are not established.

**Main at audit start:** `cc91040f9962839569d28f59842cc2becfbf09dc`.

## V80a fixture archive

Materialized the Library file `realmforge-v80a-264-holding-fixtures.zip` (5,542,186 bytes; SHA-256 `2ca6cd83316a075d81a53e40598a9fdad09b3170c8448a99aa21b94291b5377f`). It contains 264 positive RFH1 fixtures and 11 negative reader inputs.

The exact standalone Java 21 reader/audit from the archive compiled and passed:

- 264 fixtures, 88 culture/tier groups.
- 35,999,219 occupied blocks, 214,697,682 cells, 16,238 block entities.
- 30 prior fixtures preserved; 11 negative packs rejected.

The Python regression audit rejected all eight catalogue mutations: missing slot, duplicate ID, duplicate family, ineligible L1 family, unknown culture, wrong anchor, wrong pack hash and duplicate source hash. Java used OpenJDK 21.0.12.1.

## Asset identity and transfer limits

Main currently tracks 24 `.rfhold` file paths; the full archive contains 264. All 24 corresponding filenames exist in the archive, but Git blob SHA-1 computed from the archive content differs from main's tree SHA for **all 24**. The catalogue index also differs: archive blob `295581205185eb05db6cb03e6034422331518a4a` vs main blob `1fa5e92808f4e9e63bf4301cd7d97b38a63dde33`. The 24 files in main and PR #143 are identical to one another, not verified as archive-identical.

The 240 remaining binary fixture packs have not been transferred. The available GitHub connector writes text; container network DNS failed during a direct Git clone. No files were fabricated or uploaded. The full archive remains locally audited only.

## Current-main compile blockers

Hosted source-build run [46337426334](https://github.com/bradleybogdan-rgb/Realmforge/actions/runs/46337426334) on the audit main failed at `:compileJava`. Missing/reconciled APIs include `HoldingCatalogue`, `HoldingTerrain`, `ArchitectureLabPlan`, `ArchitectureLab`, `Territory.legacyFootprint/bufferedFootprint`, `NpcHoldTower.canReplace/revisionFor`, and V94 bridge classes `FeudalIndependenceV94` / `PlayerWarFatigueV94`. No source-built JAR was produced.

## V94 source search

The materialized v25.4 test JAR `realmforge-1.6.2-dragonborn.18-command-wheel-targets-v25.4-TEST-VERIFYFIX(1).jar` (134,386,322 bytes; SHA-256 `82c719b062ee08ec0dbe270a0993195ecba3dd0df65c8e8037acd616ebe554f8`) contains neither V94 bridge class nor `HoldingCatalogue` / `LedgerV94Ext`. The three ZIP snapshots `Realmforge-compile-fix.zip`, `Realmforge-main-compile-fix.zip`, `Realmforge-main (5).zip`, plus `Realmforge-v25.4-source-recovery-kit.zip`, were also scanned; no V94 wrapper source or matching classes were found. GitHub repository code search returned zero for both exact V94 class names. This is a recovery gap, not proof the sources never existed.

## Dragonborn branch reconciliation

PR #53's 210 Dragonborn-related tree paths were compared to current main: 207 blobs are identical, one dated change-record is absent, and two files differ because main has later `DragonWingPhysics` and audit versions. Do not merge the stacked branch wholesale. The graph foundation is already on main; PR #149 added the seeded fuzz audit.

## Rollback and limitations

Revert this documentation-only file to roll back the record. No runtime code was changed by this audit. Save round-trip, multiplayer, client rendering, real-world holding construction and in-world Dragonborn tests remain outstanding. Full v25.4 source parity is not established.
