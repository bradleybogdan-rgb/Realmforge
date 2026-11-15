# Change ID — one feature or cohesive fix

**Status:** Proposed / Implemented / Audited / In-game verified / Reverted  
**Date (UTC):** YYYY-MM-DD  
**Issue / PR / source commit:** URLs and SHAs  
**Resulting artifact:** filename and SHA-256, or explicitly not built

## Intent / requested behavior

Record what the user asked for in clear terms. "Add to main mod" means compiled, committed source in `main`, not just a test JAR.

## Before and after

Precisely describe previous behavior, changed behavior, and preserved behavior.

## Files and systems touched

List new, edited and deleted source and asset paths, hooks, classes, menus, commands, ledger screens, NPC/player behavior and dependencies.

## Save and network compatibility

State data keys, legacy world migration, registries, mixins, packets and older-client impacts. Use "not affected" only when actually reviewed.

## Tests and results

Commands, audit results, Minecraft version, relevant test worlds and any blockers; do not infer in-game success from offline tests.

## Artifact provenance

Commit SHA, Java version, built JAR SHA-256, run ID, and original source/patch location. Mark artifacts as external or unreproducible when necessary.

## Rollback / removal

Which commit(s) to revert or source paths to delete, and whether existing saves need a backward-compatible migration. Record any dependent features that must be updated when removing it.
