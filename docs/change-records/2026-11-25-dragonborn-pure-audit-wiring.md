# 2026-11-25 — Wire Dragonborn pure-rule regression audits into check

**Status:** Verification wiring merged in PR #123; exact-source offline validation performed. Gradle invocation and NeoForge build remain unverified.  
**Baseline main:** `70137a69d46128999a369efa93ad74556b97c3c1`.  
**Merge commit:** `803dba058baf552ed5cb2be340b5b6971e70f73a`.  
**Original branch:** `recovery/wire-dragonborn-pure-audits-2026-11-25`.

## Scope

Wire the existing isolated Java 21 audits for DragonbornGraph, DragonBreathRules and DragonWingPhysics into Gradle `check`. One JavaCompile task compiles only these six pure-Java production/audit files without Minecraft or NeoForge dependencies; three JavaExec tasks run their independent audits.

## Validation

- Fetched all six source files from current main and verified their Git blob identities against the exact hashes returned by GitHub.
- Compiled the exact source content in an isolated local directory with OpenJDK 21.0.12.1, `javac --release 21`.
- Executed the three exact audit mains: graph **31**, breath **23**, wings **950** assertions (**1,004 total**), all passed.
- This is exact-source Java compilation and audit execution outside Gradle. Gradle is not installed in the local runtime; the task block, full checkout build and NeoForge build remain unexecuted.
- Hosted run [45685924871](https://github.com/bradleybogdan-rgb/Realmforge/actions/runs/45685924871) failed before recorded steps (`steps:null`), so it provides no compile verdict. No retries were initiated.

## Compatibility

No production gameplay code, NBT/SavedData, registry, packet, save migration or protocol changes. This adds only verification tasks to `check`.

## Files

- `build.gradle` — pure-Java compilation and three JavaExec audit tasks, attached to `check`.
- This dated record.

## Rollback

Revert the build.gradle task block and delete this record. No save or runtime cleanup required.
