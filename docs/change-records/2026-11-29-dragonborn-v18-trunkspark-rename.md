# 2026-11-29 — V18 lightning fallback particle-name collision

Status: Draft source correction; not merged.  
Base main: `4530b803ed66440a90489b4c4fcb3fa0dbd41607`.  
Branch: `recovery/dragonborn-v18-trunkspark-rename-main-2026-11-29`.

## Intent / requested behavior

Remove the duplicate nested `TrunkSpark` declaration collision in `DragonBreathLightningV16.java` by giving the V18 fallback particle a unique `TrunkSparkV18` name.

## Before and after

- **Before:** the V18 fallback declared and constructed a nested `TrunkSpark` type that collided with the existing same-file type, preventing Java compilation.
- **After:** the fallback's two constructor calls, nested class declaration and constructor name use `TrunkSparkV18`. Particle parameters and implementation remain unchanged.

## Files and systems touched

- `src/main/java/com/bannerclaim/ascendancy/dragonborn/DragonBreathLightningV16.java` — four identifier-only rename sites.
- `tools/audit_v18_lightning_simulation.py` — renamed particle stub and harness references to match the extracted emitter.
- This record.

## Save and network compatibility

Client-side particle class name only. No save/NBT/SavedData, network protocol, registry, gameplay, entity state, world or migration change.

## Tests and results

- PASS: exact four-line source diff verified against the recovered PR #143 current-main branch candidate.
- PASS: hosted V18 fallback source contract on run [46326343486](https://github.com/bradleybogdan-rgb/Realmforge/actions/runs/46326343486).
- PASS: hosted V18 simulation on run [46326343486](https://github.com/bradleybogdan-rgb/Realmforge/actions/runs/46326343486): **921,084 assertions**, six path cases and 2,000 deterministic random endpoints. The initial stub-name mismatch was corrected in the test harness.
- PASS: pinned dependency fetch on the same run.
- FAIL: full `clean build` is still blocked by missing source dependencies: `HoldingCatalogue`, `HoldingFootprintPolicy`, the `legacyFootprint`/`bufferedFootprint` Territory fields, `NpcHoldTower.canReplace/revisionFor`, `FeudalIndependenceV94`, `PlayerWarFatigueV94`, `ArchitectureLab`, `HoldingTerrain`, and `ArchitectureLabPlan`. These are not changed by this PR and remain recovery blockers; no JAR was produced.
- NOT VERIFIED: full NeoForge compile or in-world lightning/particle rendering.

## Artifact provenance

The four-line rename is sourced from PR #143 head `da45d91e47911efdca8948e799642a6bf1944315`, source blob `34b69e496360d4c8bf7b7a45f1d749a514f5cf47`. The current-main file before the rename is blob `50293e0c3ed01f9430fdb114244ea0f8f7453a73`. The candidate's hosted V18 source contract/simulation passed in PR #143 run `46303746811`, but this isolated PR must validate independently.

## Rollback / removal

Revert this PR's particle rename, simulation-harness stub update and dated record; no world-save cleanup or migration is required.
