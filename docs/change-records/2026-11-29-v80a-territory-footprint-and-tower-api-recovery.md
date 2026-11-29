# 2026-11-29 — V80a footprint state and tower API recovery

## Intent / requested behavior
Recover the missing persistent footprint-policy state and tower replacement/revision APIs referenced by the current-main Ledger/Holding construction integration, without replacing newer kingdom, feudal, or construction source. The replacement guard must remain read-only and reject unsafe geometry, occupied containers, unrelated blocks, and player occupancy.

## Before and after
- Before: current-main `NpcKingdomManager.Territory` lacked `legacyFootprint` and `bufferedFootprint` fields/save/load handling; `NpcHoldTower` lacked `canReplace` and `revisionFor`.
- After: two footprint booleans are saved and loaded with backward-compatible defaults; the read-only `canReplace` guard is recovered from the verified V80a overlay; `revisionFor` is reconstructed from the archived JAR bytecode (12 for catalogue fixtures, 11 otherwise).

## Files and systems touched
- `src/main/java/com/bannerclaim/NpcKingdomManager.java`: add the fields, serialize them, and load absent-key defaults.
- `src/main/java/com/bannerclaim/NpcHoldTower.java`: add read-only replacement guard and catalogue/legacy revision selector.
- `tools/audit_v80a_holding_runtime_recovery.py`: source contract and compatibility simulation.
- `.github/workflows/source-build-and-traceability.yml`: run the audit before full compilation.
- `docs/change-records/2026-11-29-v80a-territory-footprint-and-tower-api-recovery.md`: provenance and rollback.

## Save and network compatibility
- New Territory defaults: `legacyFootprint=false`, `bufferedFootprint=true`.
- Existing saved territories lacking the keys load as `legacyFootprint=true`, `bufferedFootprint=false` to preserve legacy footprint semantics.
- Both booleans are serialized in the existing Territory NBT compound. No new SavedData type, registry, entity, packet, protocol or migration is introduced.
- This is an additive NBT read/write change. Actual Minecraft save round-trip remains untested.

## Tests and results
- Local offline source-contract test on exact V80a archived sources, with the bytecode-reconstructed revision method: **26 checks passed**, including four simulated old/new NBT default and round-trip cases.
- This audit is wired to hosted CI before full compilation. It is a source contract and model simulation, not a NeoForge compilation, actual save/load, placement, terrain restoration or in-world test.
- The hosted workflow attempt before this record correction stopped at the required change-record gate; no source audit or compile ran in that attempt.

## Artifact provenance
- V80a holding overlay archive SHA-256: `1d730bd0a45f3fbfa782da295a3c923d641d648bddd9f35c8320b1d8f50ab5e8`.
- Archived V80a `NpcKingdomManager.java` SHA-256: `787896259c4e5d0e5492986c1629fb4891457cb401d5f6d48c0e36d52dcdacd1`.
- Archived V80a `NpcHoldTower.java` SHA-256: `d67563a8607fb58da82587e5f962a5eed8d24a73f9be5c4e0353a8c4ac67eb93`.
- Reference holdcatalogue JAR SHA-256: `652a0d3357aa4a5dbdb3f195881120115744fcb548fdfb39491aabb5b3fe14fe`.
- `revisionFor` bytecode disassembly confirms the 12/11 conditional. The source was reconstructed, not recovered from an original Java file.

## Rollback / removal
Revert this bounded source recovery in PR #143: the Territory fields/save/load lines, the two NpcHoldTower methods, audit script, workflow step and this record. No save cleanup is required.
