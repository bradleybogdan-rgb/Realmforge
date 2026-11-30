# 2026-11-29 — V19 storm-ground audio debounce rules on current main

**Status:** Bounded current-main refactor; hosted isolated contracts and Java audit passed. Full NeoForge build remains blocked by unrelated Holding/Ledger/V94 dependencies.
**Base main:** `1952c0a6458c13fa4270ecffc7e436cfd20e8d58`.

## Intent / requested behavior

Make the V19 charged storm-ground electrocution cooldown and per-chunk key arithmetic independently testable without bootstrapping Minecraft, while preserving the sound event, per-area cooldown, storm-only behavior, and per-level map cap.

## Before and after

Before: the current-main caller directly calculated a packed chunk key and 55-tick debounce inline. After: the current-main caller delegates those pure rules to a small Java 21 helper. Tick rollback remains an immediate refresh. The helper handles signed arithmetic extremes without overflow. Sound dispatch, positional source, volume/pitch, weak per-level map, map cap, and particle suppression remain in the Minecraft-dependent caller.

## Files and systems touched

- `src/main/java/com/bannerclaim/ascendancy/dragonborn/DragonStormGroundAudioRules.java`: pure cooldown/key helper.
- `src/main/java/com/bannerclaim/ascendancy/dragonborn/DragonStormGroundAudioV19.java`: delegates key and cooldown decisions.
- `src/audit/java/com/bannerclaim/ascendancy/dragonborn/DragonStormGroundAudioRulesAudit.java`: seeded boundary and fuzz audit.
- `tools/audit_dragonstorm_ground_audio_v19.py`: 13-predicate source contract.
- `tools/audit_v19_ground_audio_source_contract.py`: exact source-hash contract.
- `build.gradle`: isolated Java 21 audit task wired into `check`.
- `.github/workflows/source-build-and-traceability.yml`: source contract and audit before full compilation.
- this record.

## Save and network compatibility

No save/NBT, registry, entity, packet, protocol, progression, sound-registration, world-write, or migration changes. This is a refactor of the existing V19 audio gate and an arithmetic safety improvement; no sound behavior is intentionally added or removed.

## Tests and results

- OpenJDK 21.0.12.1 isolated compile/execution: **300,109 assertions passed**, fixed seed `0x563139415544494f`. The audit compares cooldown behavior against a `BigInteger` oracle across random signed tick pairs, checks exact 54/55-tick and rollback boundaries, and exercises packed chunk keys and floor-to-chunk coordinate boundaries.
- Python 3.13 \`py_compile\` and audit self-test: **13 regexes compiled**; the pinned source contract passed **21 predicates** locally.
- Hosted PR run #46332510610: reversible record gate passed; target-profile contract/audit passed (300,112 assertions); HoldingFootprintPolicy contract/audit passed (20 predicates, 8,802 assertions); V19 hash contract, regex contract and Java audit passed (21 predicates, 13/13, 300,109 assertions); V18 fallback contract/simulation passed (13 checks, 921,084 assertions); pinned dependency fetch passed.
- Full Gradle/NeoForge compilation failed on unrelated missing Holding/Ledger/V94 APIs: \`HoldingCatalogue\`, \`legacyFootprint\`, \`bufferedFootprint\`, \`NpcHoldTower.canReplace\`, \`NpcHoldTower.revisionFor\`, \`FeudalIndependenceV94\`, \`PlayerWarFatigueV94\`, \`ArchitectureLab\`, \`HoldingTerrain\`, and \`ArchitectureLabPlan\`. The V19 caller/helper/audit are not among the diagnostics.
- Actual sound engine/3D attenuation and in-world audio remain unverified; no source-built JAR was produced.

## Artifact provenance

- Current-main caller baseline blob: `1ccde87849bbb896390db96ac6270413931c5916`.
- Refactored caller blob: `2d85ef16db80d8ae8e4d8c75eaa5792f9252e26c`.
- Pinned source-contract script SHA-256: `196fd94cce9751378c0b86b5806b81525e53308bc884bde4c02da1e7696237ec`; Git blob `b2e7bb71400c4014410514d6156cdb98d0c88855`.
- Source inventory file SHA-256: `401005fbd0218a40f14fc52e4a691928794104954a6d429968fb0fa2d328e223`.
- The November 15 source inventory lists `DragonStormGroundAudioV19.java` in `Realmforge-V19-Thunder-Lightning-Patch.zip` and reports source blob `76af328dbaf15930f54e4f6f778838f74dfb5d6b`; the original patch kit itself was not materialized or independently verified this run. This refactor is based on current-main source, not a claim of exact v25.4 source parity.

## Rollback / removal

Revert the caller delegation and remove the pure helper, Java audit, Python contracts, Gradle task, workflow steps, and this record. No save migration or cleanup is required.
