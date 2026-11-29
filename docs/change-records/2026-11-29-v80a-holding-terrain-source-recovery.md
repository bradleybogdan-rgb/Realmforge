# 2026-11-29 — Recover V80a holding terrain source and bounded math audit

**Status:** Draft source recovery; isolated math audit passed. No merge.  
**Baseline main:** 4530b803ed66440a90489b4c4fcb3fa0dbd41607.  
**Branch:** fix/dragonborn-v18-trunkspark-duplicate-2026-11-29.  
**Provenance:** Exact HoldingTerrain and HoldingTerrainMath sources from Realmforge-V80a-Terrain-Fix-Full-Source.zip (SHA-256 6d182653d9faa75bd5d91cf1398efe027e4ed4b11546c93b3b9d0c313f60d0d5).

## Intent / requested behavior

Recover the exact bounded V80a terrain-plan source and its pure math dependency into the current-main recovery branch, preserving read-only planning, claim/chunk limits, conditional journal restoration, preflight, and rollback-on-write-failure logic. This is source recovery only; live placement and journal integration are not validated.

## Before and after

Before, Ledger/Holding callers referenced HoldingTerrain, but the source was absent. After, the exact archived source and the pure terrain math helper are present on this draft branch with a deterministic Java 21 math audit. No caller or saved-data migration was added.

## Files and systems touched

- src/main/java/com/bannerclaim/HoldingTerrain.java
- src/main/java/com/bannerclaim/HoldingTerrainMath.java
- src/audit/java/com/bannerclaim/HoldingTerrainMathAudit.java
- build.gradle — isolated Java 21 audit task and check wiring
- .github/workflows/source-build-and-traceability.yml — dedicated pre-build audit step
- this record

## Save and network compatibility

No registry, packet, protocol, entity, or migration changes. The recovered terrain class defines the existing conditional journal plan/apply/restore API, but this draft does not invoke it from new runtime paths or test old-world journal round trips. In-world terrain mutation, rollback against block entities, dedicated-server placement, and upgrade restoration remain unverified.

## Tests and results

- OpenJDK 21.0.12.1, exact archive sources and original fixture set: HoldingTerrainAudit passed 77,923 assertions across all 264 RFH1 fixture geometries, road/footing constraints, terrain blending, rejection cases and claim boundaries.
- OpenJDK 21.0.12.1, exact HoldingTerrainMath source plus independent deterministic math audit: 2,173,290 assertions passed, fixed seed 0x5638304155444954.
- Full current-main Gradle/NeoForge compilation and live placement remain blocked by other missing Ledger/Holding APIs; the recovered terrain journal is not runtime-validated.

## Artifact provenance

Archive SHA-256: 6d182653d9faa75bd5d91cf1398efe027e4ed4b11546c93b3b9d0c313f60d0d5. HoldingTerrain source SHA-256: f949593041fa74fb1f0a2a8adc15fabc0a8b466e1afe353c1627d8bc78325177. HoldingTerrainMath source SHA-256: 92fdeda11769c3d7cfff6ec25ff1c446430e35e70756af360ef14313c490e26b. Math audit SHA-256: 0883c19f8faa1a4b0c18e0d9714e4dc95e6fc83b6d1ebda72a515c6499235e5a.

## Rollback / removal

Remove the two recovered terrain classes, the math audit, Gradle task/check wiring, workflow audit step, and this record. No save cleanup or migration is required because no new terrain journal path was invoked.
