# 2026-11-30 — Recover V80a catalogue metadata behind an explicit runtime gate

**Status:** Merged in PR #160; merge commit `279c99f1824b04fd9b741bef30d3cdb9180cf69b`.  
**Baseline main:** `38e92ae8bd0fac560e83adc578bbdab3fa5c6f0f`.  
**Main at merge:** `279c99f1824b04fd9b741bef30d3cdb9180cf69b`.

## Intent / requested behavior

Recover the missing Minecraft-independent `HoldingCatalogue` metadata loader referenced by the current Ledger/Holding source, while keeping catalogue selection and RFH1 reads explicitly disabled. The gate requires all 264 pack assets to pass their metadata SHA-256 checks **and** an explicit activation constant to be changed only after construction-runtime verification. The activation constant remains false.

## Before and after

- Before: main's Ledger/Holding source references `HoldingCatalogue`, but the metadata-loader source is missing. Main has the 264-row catalogue index and RFH1 reader/footprint policy foundation.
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

- Local Java 21 audit against the original verified V80a fixture archive: **264/264** original packs hash-verified; **11** audit assertions passed. The local harness used the exact main parser and footprint-policy sources.
- Local Python source-contract audit: **10** checks passed.
- Hosted source-contract and readiness audit passed in PR source-build run [#46476187565](https://github.com/bradleybogdan-rgb/Realmforge/actions/runs/46476187565): the current main resource tree verified **24/264** packs; the gate stayed closed.
- Hosted post-merge source build [#46476658673](https://github.com/bradleybogdan-rgb/Realmforge/actions/runs/46476658673) failed at `compileJava` with **17 errors / 21 warnings**. Baseline [#46468652081](https://github.com/bradleybogdan-rgb/Realmforge/actions/runs/46468652081) had **31 errors / 21 warnings**. The normalized diagnostic comparison found **zero PR-only errors or warnings**. The recovered source audit passed; no source-built JAR or in-world test is claimed.

## Artifact provenance

The metadata loader is based on the V80a full-source recovery branch, originally sourced from `Realmforge-V80a-Terrain-Fix-Full-Source.zip` (SHA-256 `6d182653d9faa75bd5d91cf1398efe027e4ed4b11546c93b3b9d0c313f60d0d5`). Main's current catalogue index and partial resource tree are not claimed to be archive-identical. The activation constant remains false.

## Rollback / removal

Revert merge commit `279c99f1824b04fd9b741bef30d3cdb9180cf69b` and remove `HoldingCatalogue.java`, its audit/contract/workflow/Gradle task and this record. No save migration or cleanup is required.
