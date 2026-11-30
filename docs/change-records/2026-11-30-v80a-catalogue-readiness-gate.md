# 2026-11-30 — Recover V80a catalogue metadata behind an explicit runtime gate

**Status:** Bounded source recovery; hosted validation pending.  
**Baseline main:** `38e92ae8bd0fac560e83adc578bbdab3fa5c6f0f`.  
**Branch:** `recovery/v80a-catalogue-runtime-guard-main-2026-11-30`.  
**Provenance:** `HoldingCatalogue.java` metadata loader from the verified V80a full-source recovery branch, originally sourced from `Realmforge-V80a-Terrain-Fix-Full-Source.zip` (SHA-256 `6d182653d9faa75bd5d91cf1398efe027e4ed4b11546c93b3b9d0c313f60d0d5`). Main already contains the 264-row catalogue index and RFH1 reader/footprint policy foundation.

## Intent and bounded change

Recover the missing, Minecraft-independent catalogue metadata loader used by current Ledger/Holding source, while explicitly keeping construction selection and RFH1 reads disabled. The gate requires all 264 pack assets to pass their metadata SHA-256 checks **and** the explicit activation constant to be changed only after construction-runtime verification. This PR leaves that constant false.

## Validation

- Java 21 isolated audit validates metadata dimensions, group/culture counts, verified pack coverage, and confirms that partial/incomplete fixture assets cannot be selected, exposed through `get/fixtures`, or read.
- Python source-contract audit checks the exact gate in the recovered source.
- Full NeoForge source compilation remains baseline-blocked by unrecovered Holding/Terrain/ArchitectureLab/NpcHoldTower and V94 bridge APIs. This bounded audit is not a full JAR or in-world test.

## Compatibility, save and network

No NBT, SavedData, registry, entity, packet, protocol, or world-save changes. Catalogue metadata queries remain available; fixture selection and construction reads remain disabled. No terrain or block writes are introduced.

## Rollback

Revert this PR's merge commit and remove `HoldingCatalogue.java`, its audit/contract/workflow/Gradle task and this record. No save migration or cleanup is required.
