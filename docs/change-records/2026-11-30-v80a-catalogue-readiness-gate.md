# 2026-11-30 — Recover V80a catalogue metadata behind an explicit runtime gate

**Status:** Bounded source recovery; hosted validation pending.  
**Baseline main:** `38e92ae8bd0fac560e83adc578bbdab3fa5c6f0f`.  
**Branch:** `recovery/v80a-catalogue-runtime-guard-main-2026-11-30`.

## Intent / requested behavior

Recover the missing Minecraft-independent `HoldingCatalogue` metadata loader referenced by the current Ledger/Holding source, while keeping catalogue selection and RFH1 reads explicitly disabled. The gate requires all 264 pack assets to pass their metadata SHA-256 checks **and** an explicit activation constant to be changed only after construction-runtime verification. This PR leaves that constant false.

## Before and after

- Before: main's Ledger/Holding source references `HoldingCatalogue`, but the metadata-loader source is missing. Main has the 264-row catalogue index and RFH1 parser/footprint policy foundation.
- After: metadata is parsed and each packaged RFH1 resource is SHA-256 checked. `get`, `fixtures`, `choose`, and `read` remain closed because the activation constant is false and assets must be complete.

## Files and systems touched

- `src/main/java/com/bannerclaim/HoldingCatalogue.java`
- `src/audit/java/com/bannerclaim/HoldingCatalogueReadinessAudit.java`
- `tools/audit_v80a_catalogue_readiness_source_contract.py`
- `build.gradle`
- `.github/workflows/source-build-and-traceability.yml`
- This change record.

No terrain, block, construction, world-save, packet, protocol, entity or registry runtime behavior is activated.

## Save and network compatibility

No NBT, SavedData, registry, entity, packet, protocol, world-save or migration changes. Culture metadata queries remain available; fixture selection and construction reads remain disabled. No terrain or block writes are introduced.

## Tests and results

- Local Java 21 audit against the original verified V80a fixture archive: 264/264 original packs hash-verified; 11 audit assertions passed. The local harness used exact main parser/footprint policy sources and the recovered catalogue source.
- Local Python source-contract audit: 10 checks passed.
- Hosted exact-source Gradle audit and source-build diagnostic comparison are pending retry after correcting the change-record heading contract.
- Full NeoForge source compilation remains baseline-blocked by unrecovered Holding/Terrain/ArchitectureLab/NpcHoldTower and V94 bridge APIs. This bounded audit is not a source-built JAR or in-world test.

## Artifact provenance

Catalogue metadata loader from the verified V80a full-source recovery branch, originally sourced from `Realmforge-V80a-Terrain-Fix-Full-Source.zip` (SHA-256 `6d182653d9faa75bd5d91cf1398efe027e4ed4b11546c93b9d0c313f60d0d5`). Main's current catalogue index and partial resource tree are not claimed to be archive-identical. The explicit activation constant remains false.

## Rollback / removal

Revert this PR's merge commit and remove `HoldingCatalogue.java`, its audit/contract/workflow/Gradle task and this record. No save migration or cleanup is required.
