# 2026-11-30 — DragonBreathRules deterministic fuzz audit, current-main port

## Intent / requested behavior
Recover independent boundary and monotonicity coverage for the existing Dragonborn breath-charge math without activating runtime behavior.

## Before and after
Main already contains the pure DragonBreathRules helper, its 23-assertion audit, and the deterministic fuzz source. This increment adds isolated Java 21 Gradle tasks and a narrowly scoped workflow to compile and execute the existing fuzz source. It does not change Dragonborn runtime, class selection, progression, client/server packets, or world data.

## Files and systems touched
- build.gradle — isolated compile and audit tasks, included under check
- tools/audit_dragonbreath_rules_fuzz_source_contract.py
- .github/workflows/dragonbreath-rules-fuzz-source-contract.yml
- This record.
The existing fuzz source is already present on main at the exact recovered Git blob and is not re-added.

## Save and network compatibility
Test-only. No NBT, SavedData, world-save migration, packet/protocol, registry, progression or runtime callsite changes. The fuzz audit calls only the existing pure rules helper and uses deterministic java.util.Random.

## Tests and results
- OpenJDK 21.0.12.1 isolated harness: original helper audit 23 assertions passed and the reconstructed boundary-weighted fuzz harness 800,240 assertions passed, seed 0x5246445245415448.
- The local harness was manually reconstructed from fetched source excerpts and was not hash-identical to the exact branch source. The dedicated source-contract workflow pins Git blob identities for the exact main fuzz source, main helper and original audit before compiling/running the branch's isolated Gradle tasks. The local test is corroborating reproduction, not an exact-source checkout execution.
- Full Gradle/NeoForge build and hosted runner execution remain unverified; the main baseline compile has unrelated pre-existing errors, and separate hosted jobs have repeatedly failed before runner assignment.

## Artifact provenance
- Main helper Git blob: 84891dfb30eb3abb96ed2c4c5d0fc979abd9c82f.
- Main original audit Git blob: c734ce4249f56ca0a5c88b4537eebed063cdc884.
- Exact fuzz audit Git blob already on main: ab823c8061ce04c4b7bad40023f11757afbf3fd4.
- Preserved source/test-only PR #133, based on 43372f93af8ae8a771da5d0c5d47defe6c91d65e, is not transplanted wholesale; this port is based on main 6cd3f54901501aa3bbe95a36eda4bd42e0a0214d.

## Rollback / removal
Remove the isolated Gradle task registrations, source-contract script, dedicated workflow and this record. No save cleanup or migration is needed.
