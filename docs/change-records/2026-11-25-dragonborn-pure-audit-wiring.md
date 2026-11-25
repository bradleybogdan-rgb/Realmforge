# 2026-11-25 — Wire Dragonborn pure-rule regression audits into check

**Status:** Draft validation infrastructure; no gameplay source changed.  
**Baseline main:** `70137a69d46128999a369efa93ad74556b97c3c1`.  
**Branch:** `recovery/wire-dragonborn-pure-audits-2026-11-25`.

## Scope

Wire the existing isolated Java 21 audits for DragonbornGraph, DragonBreathRules and DragonWingPhysics into Gradle `check`. One JavaCompile task compiles only these six pure-Java production/audit files without Minecraft or NeoForge dependencies; three JavaExec tasks run their independent audits.

## Validation

- OpenJDK 21.0.12.1 isolated local fixture reproduction: graph audit 31 assertions, breath audit 23 assertions, wing audit 950 assertions (**1,004 total**).
- These fixture copies were compiled with `javac --release 21` and executed independently. The full repository Gradle task execution, exact-checkout compilation and NeoForge build are **not yet verified**.
- Hosted Actions runner allocation is currently failing before recorded steps; no retries were initiated.

## Compatibility

No production gameplay code, NBT/SavedData, registry, packet, save migration or protocol changes. This only adds verification tasks to `check`.

## Files

- `build.gradle` — pure-Java compilation and three JavaExec audit tasks, attached to `check`.
- This dated record.

## Rollback

Revert the build.gradle task block and delete this record. No save or runtime cleanup required.
