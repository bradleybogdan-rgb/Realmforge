# 2026-11-29 — Recover V80a ArchitectureLab source and compile dependency

**Status:** Draft source recovery; isolated source-contract audit passed on the verified archive source. No merge.  
**Baseline main:** 4530b803ed66440a90489b4c4fcb3fa0dbd41607.  
**Branch:** fix/dragonborn-v18-trunkspark-duplicate-2026-11-29.

## Intent / requested behavior

Recover the source-backed ArchitectureLab class needed by LedgerV94Ext block-state resolution, with its permission-4 / explicit JVM opt-in, bounded test-placement command and empty disposable dimension. This is not an NPC/player construction integration and is not a source-built JAR or in-world test.

## Before and after

Before, current-main LedgerV94Ext referenced ArchitectureLab.resolve but the class and dimension resource were absent. After, the class, dimension resource and minimal claim guard are ported into this isolated draft, with a source-contract audit wired ahead of the build.

## Files and systems touched

- src/main/java/com/bannerclaim/ArchitectureLab.java
- src/main/java/com/bannerclaim/ClaimEvents.java — only the dimension-scoped claim guard
- src/main/resources/data/bannerclaim/dimension/architecture_lab.json
- tools/audit_architecture_lab_source_contract.py
- .github/workflows/source-build-and-traceability.yml
- this record

## Save and network compatibility

No packets, protocol, entity, block registry, NBT, SavedData, or migration changes. The added dynamic dimension key is bannerclaim:architecture_lab; existing worlds are unaffected unless the dimension is accessed. The test-placement command requires JVM opt-in and permission level 4, refuses claims, loaded-chunk gaps, world-border/build-height violations, entities, and non-empty cells, and rechecks before writes. It never force-loads chunks. Partial placement can remain after an abort; no automatic rollback. Any in-world trial must use a disposable, backed-up world.

## Tests and results

- Local Python 3.13 source-contract audit against the verified V80a Terrain-Fix archive's ArchitectureLab, ClaimEvents guard, ArchitectureLabPlan and dimension files: **25 assertions passed**. This checks source invariants only; it is not Minecraft runtime validation.
- Hosted source-contract step will run on the exact PR source after commit.
- The prior hosted Gradle build (run 46293067216) showed ArchitectureLab as two missing symbols in LedgerV94Ext; this port is intended to remove those, but the full build remains blocked by unrelated missing V94/tower/territory APIs. No merge until compilation and runtime validation.

## Artifact provenance

ArchitectureLab source ported from the direct Git source of PR #90 (blob 5cf433397fa1d66a317289149a3a8ad709dea315); dimension resource blob 72df8d053171979b64409a31216de9940456e72f. The minimal claim guard is adapted from PR #90 ClaimEvents blob ef1eb23f1ac360b50d0119a22a3630b57764e948 into current ClaimEvents (current base blob 48a73fff43266947afff6ed0bbe4f89a1ffdd5f0). The verified archive Realmforge-V80a-Terrain-Fix-Full-Source.zip SHA-256 is 6d182653d9faa75bd5d91cf1398efe027e4ed4b11546c93b3b9d0c313f60d0d5; archive audit was used as a local contract reference, not transplanted wholesale.

## Rollback / removal

Remove ArchitectureLab.java, the claim guard helper, the dimension resource, the source-contract audit, the workflow step and this record. No save migration is required; if the dimension has been generated in a test world, preserve a backup and clean its dimension data only when safe. No deployment or release.


## ArchitectureLab source-contract audit correction (2026-11-29)

- The first hosted audit attempt, run [46294601593](https://github.com/bradleybogdan-rgb/Realmforge/actions/runs/46294601593), stopped at Python parsing: the RFH1 path assertion used a double quote inside a double-quoted Python literal. No source-contract predicate ran in that attempt.
- Corrected the assertion to use a single-quoted Python literal; production source is unchanged.
- This correction is test-only and does not establish Minecraft runtime, dimension, placement or save safety. The source audit explicitly pins the current lab's partial-write/no-rollback warning.
- Rollback: revert the audit-script correction and this record subsection; no save cleanup.


## Package-visible palette resolver compatibility fix (2026-11-29)

- Hosted run [46295621284](https://github.com/bradleybogdan-rgb/Realmforge/actions/runs/46295621284) passed the 25-predicate ArchitectureLab source contract and the preceding isolated audits, but `compileJava` reported two access errors: current `LedgerV94Ext` calls `ArchitectureLab.resolve` from the same package while the recovered method was private.
- Changed only the resolver's visibility from private to package-private; added a source-contract predicate pinning the package-visible signature. No public API, save, packet, registry or runtime behavior change is intended.
- The subsequent hosted full build is still required; this correction is expected to remove those two access errors but does not resolve the unrelated missing feudal/tower/territory APIs.
- Rollback: restore the private modifier and remove the audit predicate and this subsection; no save cleanup.


## Hosted validation after resolver visibility correction

- Run [46295869367](https://github.com/bradleybogdan-rgb/Realmforge/actions/runs/46295869367): reversible-record gate, ArchitectureLab source contract (**26 predicates**), V18 fallback contract/simulation, pinned dependencies, holding-footprint audit, catalogue metadata/parser audit and terrain math audit all passed. No source-built JAR or runtime/in-world test was produced.
- Full Gradle compilation failed with **8 missing-symbol error sites**: two `FeudalIndependenceV94` references, one `PlayerWarFatigueV94`, `Territory.legacyFootprint`, `Territory.bufferedFootprint`, `NpcHoldTower.canReplace`, and two `NpcHoldTower.revisionFor` references. The two ArchitectureLab resolver-visibility errors from the previous run are gone.
- No merge. These remaining APIs require exact source recovery and save/feudal reconciliation; no stub or guessed behavior was introduced.
