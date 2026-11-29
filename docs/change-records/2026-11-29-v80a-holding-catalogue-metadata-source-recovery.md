# 2026-11-29 — V80a holding catalogue metadata/parser source recovery

**Status:** Draft source recovery only; not merged.  
**Baseline main:** `4530b803ed66440a90489b4c4fcb3fa0dbd41607`.  
**Branch:** `fix/dragonborn-v18-trunkspark-duplicate-2026-11-29` (PR #143).

## Intent / requested behavior

Recover the exact bounded holding-catalogue metadata loader and RFH1 parser source into the isolated branch, and validate metadata selection plus parser bounds with a pure Java 21 audit. This does not restore or activate the 264 original RFH1 pack assets or construction/terrain integration.

## Before and after

- **Before:** current main has the 264-row catalogue CSV index, but the `HoldingCatalogue` and `ArchitectureLabPlan` source files are absent. The intended loader/parser compile dependency is missing, and the pack assets are absent.
- **After (draft branch only):** exact metadata loader and bounded parser sources are added with a standalone audit and pre-build workflow step. The full overlay archive readback is locally verified; current main still lacks 240 of the 264 packs, so construction remains incomplete.

## Files and systems touched

- `src/main/java/com/bannerclaim/HoldingCatalogue.java`
- `src/main/java/com/bannerclaim/ArchitectureLabPlan.java`
- `src/audit/java/com/bannerclaim/HoldingCatalogueMetadataAudit.java`
- `build.gradle`
- `.github/workflows/source-build-and-traceability.yml`
- This change record.

The main catalogue CSV is already present and unchanged: Git blob SHA `1fa5e92808f4e9e63bf4301cd7d97b38a63dde33`.

## Save and network compatibility

No NBT, SavedData, registry, packet, protocol, entity, progression, world migration, or save format changes. No construction or terrain runtime integration is activated on main. The source loader reads catalogue metadata and the parser handles bounded RFH1 bytes; the original pack assets are not available in this branch.

## Tests and results

- OpenJDK 21.0.12.1 local exact-source compile/execution with the overlay archive CSV and all 264 original RFH1 packs: **25,635 assertions passed**, readback verified=264, missing=0. Checks include 264 metadata entries, 22 cultures, 88 groups, deterministic selection/upgrade selection, all three variants reachable, pack digest/dimensions/occupied-claim readback, synthetic valid RFH1 parsing, path read, and malformed/bounds rejection.
- The current-main CSV was separately validated via GitHub: 264 rows, 22 cultures, 88 groups, three variants per group, and zero footprint-margin failures under the recovered policy.
- Hosted run [46287524198](https://github.com/bradleybogdan-rgb/Realmforge/actions/runs/46287524198) passed the reversible-source-record gate, V18 audits, pinned dependencies, footprint-policy audit, and the updated catalogue readback audit: **24 pack readbacks passed, 240 missing**; it also printed the first eight missing IDs. Full Gradle compile failed on remaining Ledger/Holding/V94 APIs.
- Full compile and in-world placement/terrain restoration remain unverified.

## Artifact provenance

- Holding integration overlay archive SHA-256: `1d730bd0a45f3fbfa782da295a3c923d641d648bddd9f35c8320b1d8f50ab5e8`.
- Catalogue source archive SHA-256: `c100884acddb686c6a8ab61cfdcc4a3c7dda4f96d3639eec9b3bea0197316dde`; RFH1 parser source archive SHA-256: `5860ca7590c93a5e9f3f117b60d43cdedf2bbb7ce604c839330add0801af639e`.
- Metadata audit authored in this recovery; branch SHA-256 (contents API omits terminal LF): `e69a7841e413e0477ef59c9d89054c47e95a5b88d79313a5b333ba004cd60094`; Git blob SHA: `ad455baafda001e5fcf8facf14814d2ab6acd78c`.
- The policy helper remains the exact source already recovered in PR #143 from the full-source archive (SHA-256 `3701dce10f4b6b3021e7971b5d1a0870029f02e64d4323b3a7bdd3763ef4eb14`).

## Missing assets and integration blocker

The catalogue loader's `read(Fixture)` requires `src/main/resources/data/bannerclaim/hold_catalogue/<id>.rfhold`. Hosted readback now confirms **24 existing pack files are valid** and **240 are missing**. The first eight missing IDs reported are: `organic-ashspire-l1-trade-31-1007-axial-retain-ridge-304`, `organic-ashspire-l1-royal-37-307-offset-hillside-71`, `organic-ashspire-l1-industrial-37-1008-radial-retain-hillside-305`, `organic-ashspire-l2-royal-37-1014-bailey-notch-cross_slope-308`, `organic-ashspire-l2-trade-37-1012-offset-fit-ridge-306`, `organic-ashspire-l2-industrial-31-1013-radial-fit-hillside-307`, `organic-ashspire-l3-military-37-1020-bailey-fit-ridge-311`, and `organic-ashspire-l3-industrial-37-1018-offset-fit-hillside-309`. The current connector workflow cannot transfer the archive's binary pack files into a GitHub commit in this bounded run. Therefore the recovered loader is not safe to merge or use for actual construction yet.

The remaining compile dependencies documented on PR #143 are `HoldingTerrain`, `ArchitectureLab`, `FeudalIndependenceV94`, `PlayerWarFatigueV94`, `NpcHoldTower.canReplace/revisionFor`, and `Territory.legacyFootprint/bufferedFootprint`. The new metadata helper and parser are in the draft branch; hosted compile has not yet verified the reduced dependency set.

## Rollback / removal

Remove the two main source files, audit, Gradle tasks, workflow step, and this record. No save cleanup or migration is needed.