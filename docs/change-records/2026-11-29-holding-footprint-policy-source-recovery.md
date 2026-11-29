# 2026-11-29 — Recover buffered holding footprint policy source

**Status:** Draft recovery; source and isolated audit passed. No merge.  
**Baseline main:** `4530b803ed66440a90489b4c4fcb3fa0dbd41607`.  
**Branch:** `fix/dragonborn-v18-trunkspark-duplicate-2026-11-29`.  
**Provenance:** Exact policy and audit source from `Realmforge-V80a-Terrain-Fix-Full-Source.zip` (SHA-256 `6d182653d9faa75bd5d91cf1398efe027e4ed4b11546c93b3b9d0c313f60d0d5`). Exact source SHA-256: policy `3701dce10f4b6b3021e7971b5d1a0870029f02e64d4323b3a7bdd3763ef4eb14`; audit `27c8306be7f71a6c6681f121e49517d467e9b8b4a3258949b043ba0e3e611780`. The CSV index blob is `3d42545ef2a0975634c27f6d4efd2e0a1018cd2c`, independently byte-matched to the source ZIP.

## Intent / requested behavior

Recover the exact pure-Java footprint policy API referenced by current-main player-holding and claim code, removing this one missing-source compile dependency while preserving the V80a buffered/legacy policy.

## Before and after

The current source call sites reference `HoldingFootprintPolicy.BASE` and `visualTier`, but the policy class is absent from main. The exact recovered helper supplies buffered/legacy tiers, protected footprint widths, upgrade/cost/growth calculations, and the bounded margin predicate. No call-site rewrite is included.

## Files and systems touched

- `src/main/java/com/bannerclaim/HoldingFootprintPolicy.java`
- `src/audit/java/com/bannerclaim/HoldingFootprintPolicyAudit.java`
- `docs/architecture-lab-v80a-catalogue.csv` (264 fixture dimensions; not the fixture payloads)
- `build.gradle` — isolated Java 21 audit and `check` wiring
- this record

## Save and network compatibility

No NBT/SavedData keys, registries, packets, entities, world writes, construction journal, or migrations. The recovered policy is used by existing source call sites; this change does not alter those call sites. Full runtime/save validation is outstanding.

## Tests and results

OpenJDK 21.0.12.1, `javac --release 21`, exact archived helper and audit source: **8,802 assertions passed** across all 264 catalogue dimension entries, including buffered/legacy width, fort gate, price/growth, identity rounding and margin boundaries.

Hosted run [46278163381](https://github.com/bradleybogdan-rgb/Realmforge/actions/runs/46278163381) passed the reversible-record gate, V18 source contract/simulation, pinned dependency fetch, and the dedicated `auditHoldingFootprintPolicy` step (**8,802 assertions, 264 configurations**). Full Gradle compilation still failed on other missing Holding/Ledger/V94 APIs; no source JAR was built.

Earlier run [46278012747](https://github.com/bradleybogdan-rgb/Realmforge/actions/runs/46278012747) passed the record gate and V18 audits but stopped at `compileJava` before the policy audit was isolated. The subsequent workflow step now preserves policy-audit evidence independently of full compilation.


## Artifact provenance

No JAR built. Source and audit are exact files extracted from the full-source archive. The 264-row catalogue index is exact archive content, verified by Git blob SHA. The archive's SHA-256 is recorded above.

## Rollback / removal

Remove the helper, audit, catalogue CSV, Gradle task/dependency, and this record. No save cleanup or migration is needed.
