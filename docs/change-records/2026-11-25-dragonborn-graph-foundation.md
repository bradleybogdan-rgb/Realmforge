# 2026-11-25 — Isolated Dragonborn graph source recovery

**Status:** Draft source-only foundation. No Dragonborn selection, purchase, runtime ability, registry or progression behavior is activated.
**Baseline:** `main` at `7de51e2e0a073f23601d73dec61147abe87dec72`.
**Provenance:** Extracted the exact original graph and audit sources from stacked PR #53, head `c0dc7e0a8322066c1bde98afe7744c63d7c791c1`; verified Git blob identities `dbc9d891d75e51972718e74915406352f22d0500` (graph) and `9c3f6574f8898b190cd6e93ea68546771d1bec64` (audit).
**Result:** No JAR or release.

## Scope

Added the pure-Java `DragonbornGraph` model with seven foundation nodes, five sealed bloodline descriptors, prerequisite/discovery/point checks, and validation for node prerequisite cycles and bloodline uniqueness. Added its independent audit and a Java 21 verifier script. The graph has no current runtime caller; this is source recovery, not an enabled class/skill implementation.

## Existing source reconciliation

Main already contains `DragonBreathRules.java` at blob `84891dfb30eb3abb96ed2c4c5d0fc979abd9c82f`. Main's `DragonWingPhysics.java` is newer than the stacked PR #53 version: it adds a separate `safeGripEntry` decision overload to avoid inferring landing protection from post-brake motion. Neither file was overwritten. No `ClassCatalog`, `Progress`, command, packet, registry or runtime source was edited.

## Files

- `src/main/java/com/bannerclaim/ascendancy/progression/DragonbornGraph.java`
- `src/audit/java/com/bannerclaim/DragonbornFoundationAudit.java`
- `tools/verify_dragonborn_graph.sh`
- This change record.

## Validation

OpenJDK 21.0.12.1, `javac --release 21`, isolated exact-source compile and execution: **31 assertions passed**. The script was executed from the isolated test directory and passed. Full Gradle/NeoForge build and actual gameplay remain blocked/unverified; GitHub hosted runner allocation failures are not compilation verdicts.

## Compatibility

No NBT, SavedData, save migration, packet, registry or existing runtime callsite changes. The new class and audit are isolated/additive. No gameplay behavior is enabled.

## Rollback

Remove the graph source, audit, verifier script and this record. No save cleanup or migration is required.
