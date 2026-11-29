# 2026-11-29 — V80a footprint state and tower API recovery

## Scope
- Add the missing persistent footprint-policy booleans to the current `NpcKingdomManager.Territory` without replacing its newer kingdom/feudal source.
- Recover the read-only `NpcHoldTower.canReplace` guard from the verified V80a integration overlay.
- Reconstruct `NpcHoldTower.revisionFor` from the exact bytecode of the archived holdcatalogue JAR. It returns revision 12 when `HoldingCatalogue.get(t.towerTemplate)` resolves a fixture and 11 otherwise.
- Add a pre-build source-contract and NBT-default simulation audit.

## Provenance
- V80a holding overlay archive SHA-256: `1d730bd0a45f3fbfa782da295a3c923d641d648bddd9f35c8320b1d8f50ab5e8`.
- Archived V80a `NpcKingdomManager.java` SHA-256: `787896259c4e5d0e5492986c1629fb4891457cb401d5f6d48c0e36d52dcdacd1`.
- Archived V80a `NpcHoldTower.java` SHA-256: `d67563a8607fb58da82587e5f962a5eed8d24a73f9be5c4e0353a8c4ac67eb93`.
- Reference holdcatalogue JAR SHA-256: `652a0d3357aa4a5dbdb3f195881120115744fcb548fdfb39491aabb5b3fe14fe`.
- `revisionFor` bytecode disassembly confirms the 12/11 conditional. The source was reconstructed, not recovered from an original Java file.

## Save compatibility
- New Territory defaults: `legacyFootprint=false`, `bufferedFootprint=true`.
- Existing saved territories lacking the keys load as `legacyFootprint=true`, `bufferedFootprint=false` to preserve legacy footprint semantics.
- Both booleans are serialized in the existing Territory NBT compound. No new SavedData type, registry, entity, packet or migration is introduced.
- This is a backward-compatible additive NBT read/write change, but actual Minecraft save round-trip remains untested.

## Validation
- Local offline source-contract test on the exact V80a archive source, with the bytecode-reconstructed revision method: **26 checks passed**, including 4 simulated old/new NBT default and round-trip cases.
- The audit is wired to hosted CI before full compilation. It is a source contract and model simulation, not a NeoForge compilation, actual save/load, placement, terrain restoration or in-world test.

## Rollback
Revert this bounded source recovery in PR #143: the Territory fields/save/load lines, the two NpcHoldTower methods, audit script, workflow step and this record. No save cleanup is required.
