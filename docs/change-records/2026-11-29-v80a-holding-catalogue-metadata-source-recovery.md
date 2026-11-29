# 2026-11-29 — V80a holding catalogue metadata/parser source recovery

**Status:** Draft source recovery only; not merged.  
**Baseline main:** `4530b803ed66440a90489b4c4fcb3fa0dbd41607`.  
**Branch:** `fix/dragonborn-v18-trunkspark-duplicate-2026-11-29` (PR #143).

## Scope

Recover the exact bounded metadata catalogue loader and RFH1 parser sources into the isolated PR branch, then audit the current catalogue metadata and the parser with synthetic fixtures. This does **not** recover or activate the 264 original `.rfhold` assets or construction/terrain integration.

Files added:
- `src/main/java/com/bannerclaim/HoldingCatalogue.java`: exact V80a metadata loader/selection source.
- `src/main/java/com/bannerclaim/ArchitectureLabPlan.java`: exact bounded RFH1 parser source with stream and path entry points.
- `src/audit/java/com/bannerclaim/HoldingCatalogueMetadataAudit.java`: metadata selection and synthetic parser audit.
- `build.gradle`: standalone Java 21 compile/run tasks and `check` wiring.
- `.github/workflows/source-build-and-traceability.yml`: independent pre-build audit step.
- This record.

The main catalogue CSV is already present and unchanged. Git blob SHA: `1fa5e92808f4e9e63bf4301cd7d97b38a63dde33`. The exact current-main CSV was checked through GitHub: 264 rows, 22 cultures, 88 groups, three variants per group, and zero footprint-margin failures under the recovered policy.

## Provenance

- Holding integration overlay archive SHA-256: `1d730bd0a45f3fbfa782da295a3c923d641d648bddd9f35c8320b1d8f50ab5e8`.
- Archive source SHA-256: catalogue `c100884acddb686c6a8ab61cfdcc4a3c7dda4f96d3639eec9b3bea0197316dde`; parser `5860ca7590c93a5e9f3f117b60d43cdedf2bbb7ce604c839330add0801af639e`; audit `3adbda5b2200914e091624bd2c1654afe676ba2e1c06af6facc33cd62d545a65`.
- GitHub branch source SHA-256 (contents API omits the terminal LF): catalogue `797c5209e12856b29f0323c6df224cad5c3ac354b56affb330ebeb7a85aa59e`; parser `325b135399fe6fc3d942f0e2613e08d5cde3d1ff439bc299d57ff1955e9fd0db`; audit `9076ad24c8d72ade2894e7b81346d3eaef418c4db58503869c9c0d4fc2b19bd1`.
- The footprint policy remains the exact source already recovered in PR #143 from the full-source archive (SHA-256 `3701dce10f4b6b3021e7971b5d1a0870029f02e64d4323b3a7bdd3763ef4eb14`).

## Tests

- OpenJDK 21.0.12.1, exact archive sources, `javac --release 21` and execution: **24,842 assertions passed** using the overlay archive's catalogue CSV. Checks include 264 metadata rows, 22 cultures, 88 groups, deterministic selections, all three variants reachable, synthetic valid RFH1 parsing, path read, and bounds/invalid-header/occupancy/palette/entity/trailing-data/file-size rejection.
- The local audit reports **264 packaged RFH1 resources missing**. This local run does not read back any original pack.
- The current-main CSV was separately validated against GitHub's exact current content; the hosted task will read that current resource rather than the older archive CSV.
- Full NeoForge compilation and in-world placement remain blocked/unverified.

## Missing assets and integration blocker

The catalogue loader's `read(Fixture)` method requires `src/main/resources/data/bannerclaim/hold_catalogue/<id>.rfhold`. The current main branch has the catalogue index but not the 264 pack files (sample paths returned 404; the audit reports 264 absent). The current connector workflow cannot transfer the archive's binary pack files into a GitHub commit in this bounded run. Therefore the recovered loader is **not safe to merge or use for actual construction yet**. The parser is tested with synthetic packs only.

The full compile still has the other missing APIs documented in PR #143: `HoldingTerrain`, `ArchitectureLab`, `FeudalIndependenceV94`, `PlayerWarFatigueV94`, `NpcHoldTower.canReplace/revisionFor`, and `Territory.legacyFootprint/bufferedFootprint`.

## Compatibility / rollback

No NBT, SavedData, registry, packet, protocol, entity, progression, or world migration changes. No construction/terrain runtime integration is activated on main. Roll back this draft by removing the two main source files, audit, Gradle tasks, workflow step, and this record; no save cleanup is required.