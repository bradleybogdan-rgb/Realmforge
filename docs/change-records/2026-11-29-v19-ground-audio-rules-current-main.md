# 2026-11-29 — V19 storm-ground audio debounce rules

**Status:** Draft recovery; pure Java rules and source-contract audits passed locally. No merge.  
**Baseline:** main `6ea5e07ca70f8e39ea532861b239ce0f7f493968`.  
**Branch:** `recovery/v19-ground-audio-rules-current-main-2026-11-29`.  
**Provenance:** Refactor of the existing `DragonStormGroundAudioV19` debounce/key path; the preserved V19 patch kit's `DragonStormGroundAudioV19.java` source blob is `76af328dbaf15930f54e4f6f778838f74dfb5d6b`. The prior current-main audio class blob was `1ccde87849bbb896390db96ac6270413931c5916`.

## Intent / requested behavior

Make the V19 charged storm-ground electrocution cooldown and per-chunk key arithmetic independently testable without bootstrapping Minecraft, while preserving the sound event, area cooldown, storm-only behavior and per-level map cap.

## Before and after

The existing class directly calculated a packed chunk key and 55-tick debounce inline. The refactor delegates those pure rules to a small Java 21 helper. Clock rollback remains an immediate refresh. The helper handles arithmetic extremes without overflow. Sound dispatch, hostile positional source, volume/pitch, per-level weak map and map cap remain in the Minecraft-dependent caller.

## Files and systems touched

- `src/main/java/com/bannerclaim/ascendancy/dragonborn/DragonStormGroundAudioRules.java`: pure cooldown/key helper.
- `src/main/java/com/bannerclaim/ascendancy/dragonborn/DragonStormGroundAudioV19.java`: delegates key and cooldown decisions.
- `src/audit/java/com/bannerclaim/ascendancy/dragonborn/DragonStormGroundAudioRulesAudit.java`: seeded boundary and fuzz audit.
- `tools/audit_dragonstorm_ground_audio_v19.py`: source-contract checks.
- `build.gradle`: isolated Java 21 audit task wired into `check`.
- `.github/workflows/source-build-and-traceability.yml`: runs the source-contract audit.
- This dated change record.

## Save and network compatibility

No save/NBT, registry, entity, packet, protocol, progression, sound-registration or migration changes. This is an arithmetic refactor of the existing V19 audio gate. The sound remains `bannerclaim:dragonborn.ground_electrocute` through the existing registration.

## Tests and results

- OpenJDK 21.0.12.1 isolated compile/execution: **300,109 assertions passed**, fixed seed `0x563139415544494f`. The audit compares cooldown behavior against a `BigInteger` oracle across random signed tick pairs, checks exact 54/55-tick and rollback boundaries, and exercises packed chunk keys and floor-to-chunk coordinate boundaries.
- Python 3.13 `py_compile`, audit self-test and exact-source contract: **13/13 predicates passed** against the local exact source files.
- Full Gradle/NeoForge compile, actual sound engine/3D attenuation and in-world audio remain unverified. Hosted CI remains unavailable before runner assignment.

## Artifact provenance

No JAR built. Source derived from the preserved V19 patch source and current-main class; this is not binary parity evidence.

## Rollback / removal

Revert the caller refactor and remove the pure helper, Java audit, Python contract, Gradle task, workflow step and this record. No save migration or cleanup is needed.
