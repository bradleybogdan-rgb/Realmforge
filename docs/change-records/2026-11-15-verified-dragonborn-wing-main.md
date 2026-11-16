# 2026-11-15 — Audited Dragonborn wing physics promoted into main

**Status:** Source-only, independently executed JDK 21 validation. No gameplay activation or client/server registration.
**Date:** November 15, 2026 (America/Edmonton), November 16 UTC.
**Main parent:** `63fd4f0733a0005ecd5ac0ea2d76680f533aed3f`.

## Intent / requested behavior

Continue the source-first v25.4 Realmforge recovery campaign by bringing independently verified authored Dragonborn logic into the GitHub main branch, with exact provenance, tests and straightforward rollback. This commit recovers Dragonborn wing deployment and glide mathematics only.

## Before and after

Before: historical `DragonWingPhysics` and its audit were available on `feature/dragonborn-wyrmheart-v01` and in a draft stacked recovery PR, but not part of the authoritative mod source. After: both original byte-exact Java files are under production and audit source, with the Java 21 test registered under Gradle `check`. The underlying model specifies eight-tick wing unfolding, controlled descent, no infinite hovering, finite/bounded motion, restrained diving and fall-damage stabilization criteria. This does not turn on Dragonborn flight, an input handler, entity rendering or fall-damage interception.

## Files and systems touched

- `src/main/java/com/bannerclaim/ascendancy/ability/DragonWingPhysics.java` — exact historical Git blob `305102f01588aec0b9a944e73e8797b73282fc76`.
- `src/audit/java/com/bannerclaim/DragonWingPhysicsAudit.java` — exact historical Git blob `04faa1cb928cd822467af055060a9d88f0adb8bd`.
- `build.gradle` — registers `compileDragonWingRecoveryAudit` and `auditDragonWingRecovery` under `check`. No existing tasks or plugin versions are changed.
- This source traceability/rollback record. Both exact files also occur in draft PR #53; deduplicate source and Gradle tasks when integrating that PR.

## Save and network compatibility

No world NBT or save migration, no added registry IDs, entities, items, worldgen, NPC AI, client packets, server events, external APIs or runtime hooks. The new pure Java class is unreferenced by active Minecraft gameplay, so existing saves and multiplayer behave as before. The incomplete Dragonborn runtime remains disabled on main.

## Tests and results

- **PASS:** The exact original `DragonWingPhysics.java` plus `DragonWingPhysicsAudit.java` compiled with local `javac --release 21` and executed via `java com.bannerclaim.DragonWingPhysicsAudit`: **935 of 935 assertions passed**.
- **PASS:** `git hash-object` of both locally executed files matched both historical GitHub blob SHAs above exactly; contents on the intended PR branch are imported using those same blobs.
- **PASS:** Cases include invalid/nonfinite input, deployment timing, last-second fall protection, bounded horizontal speed, negative fall velocity, controlled glide, pitch-sensitive dive, grip braking and 300-loop sustained finite motion.
- **NOT VERIFIED:** Full Gradle/NeoForge `clean build`, actual client or server gameplay, wing animations and in-game fall damage, graphics, multiplayer. GitHub Actions has repeatedly failed *before* a runner starts; do not infer Java compile success or failure from that status.

## Artifact provenance

Main parent `63fd4f0733a0005ecd5ac0ea2d76680f533aed3f`, exact Java Git blobs from `feature/dragonborn-wyrmheart-v01`. Reference v25.4 Riverstone JAR SHA-256: `57dd2e2a1ea3c53b31f9ca330f9dff3f482b3cd7f81847620b9dbf2dbe59f82a`. No new playable mod binary was built here.

## Rollback / removal

Revert this source-only change adding the two Java files and Gradle task; retain the dated historical record where helpful. No migration required. If later activating Dragonborn wings, do that in a separate PR with complete build, game movement safety, fall damage and multiplayer verification.
