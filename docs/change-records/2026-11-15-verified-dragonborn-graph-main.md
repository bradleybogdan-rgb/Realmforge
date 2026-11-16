# 2026-11-15 — Original Dragonborn Codex graph promoted to main

**Scope:** Source-only Dragonborn progression metadata and regression audit; no active class unlocks or player NBT modifications.
**Base:** `e83e933ef3a02a3e6cb1352833e98210a104123c` in the authoritative Realmforge `main`.
**Date:** 2026-11-15 (America/Edmonton); committed on November 16 UTC.

## Intent / requested behavior

Recover all authored source-backed features from the latest Realmforge/JAR lineage into GitHub main with precise history and tests, beginning with independently testable, nonruntime parts. This restores the original seven-node Dragonborn discovery graph and five sealed ascension bloodlines.

## Before and after

Before: original DragonbornGraph and its test were archived in GitHub feature history but not present in the active main source tree. After: the exact original compiled Java Graph and 31-assertion audit live under src/main/java and src/audit/java; Gradle check runs that audit. No runtime references, new class registration or activation are included. The five bloodlines stay intentionally sealed; this merge alone grants no Dragonborn skills or benefits.

## Files and systems touched

- `src/main/java/com/bannerclaim/ascendancy/progression/DragonbornGraph.java`: original Git blob `dbc9d891d75e51972718e74915406352f22d0500`.
- `src/audit/java/com/bannerclaim/DragonbornFoundationAudit.java`: original Git blob `9c3f6574f8898b190cd6e93ea68546771d1bec64`.
- `build.gradle`: registers `compileDragonFoundationRecoveryAudit` and `auditDragonFoundationRecovery` under `check`; leaves pre-existing test tasks intact.
- This dated change record. Original source remains in historical branch `feature/dragonborn-wyrmheart-v01` and duplicate source refs appear in stacked draft PR #53, to be deduplicated when integrating its active code later.

## Save and network compatibility

There are no changes to existing SavedData, persistence fields, player progression, registry identifiers, network codecs or versioning, custom GUI, ability/class activation, terrain/worldgen or NPC AI. The graph is a pure Java unreferenced source module until the runtime integration step. Old and current worlds behave as before.

## Tests and results

- **PASS:** `javac --release 21` compiled original `DragonbornGraph.java` and `DragonbornFoundationAudit.java`, and running `java com.bannerclaim.DragonbornFoundationAudit` passed **31/31** assertions.
- **PASS:** local `git hash-object` results on compiled source files exactly matched both GitHub blob SHAs listed above.
- **PASS:** original foundation audits cover seven nodes, five bloodlines, no duplicate or cross-class unlocks, prerequisites, discovery-gating and sealed bloodline selection.
- **PENDING:** Full Java 21 NeoForge 1.21.1 Gradle `clean build`, and in-game checks. GitHub Actions runner issue is unresolved: run 43778249121 had zero runnable steps and zero billed milliseconds, not proof of source failure. This source-only addition does not create a playable Dragonborn class.

## Artifact provenance

Parent main source commit `e83e933ef3a02a3e6cb1352833e98210a104123c`; source and audit original `feature/dragonborn-wyrmheart-v01` Git blobs as above. External v25.4 test JAR SHA-256 `57dd2e2a1ea3c53b31f9ca330f9dff3f482b3cd7f81847620b9dbf2dbe59f82a`. No new reproducible NeoForge runtime build, binary or JAR.

## Rollback / removal

Revert this main integration commit, removing the two pure Java modules, one Gradle audit registration, and optionally retaining this historical change record. No save migration or network changes required. If PR #53 is merged later, avoid reintroducing duplicate audit tasks; existing source blobs are identical.
