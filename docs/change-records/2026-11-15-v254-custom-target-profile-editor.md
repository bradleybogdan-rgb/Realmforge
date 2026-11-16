# 2026-11-15 — v25.4 custom target-profile editor recovery

**Status:** Source implemented on stacked draft recovery branch; local Java 21 pure serialization audit passed. NeoForge build and in-world behavior not verified.
**Date (UTC):** 2026-11-15 (change initiated Nov 15 America/Edmonton; GitHub commit may be Nov 16 UTC)
**Issue / PR / source commit:** Based on `d7c51772c3d25ec0cd3ac5bd8d81a446e68106bf` (target policy draft PR #49); new stacked PR created after commit.
**Resulting artifact:** No validated gameplay JAR.

## Intent / requested behavior

Continue v25.4 source recovery by reconnecting the historical player-customizable targeting editor to the existing Realmforge Commander and player-regiment selection, instead of relying on bytecode-only patches. Preserve local named profiles and server-authoritative application.

## Before and after

Before: PR #49 contains the server-side targeting and three built-in targeting modes, but no UI to create per-species custom profiles. The archived editor expects the missing UnifiedWheelScreen and V254TargetRules. After: Commander > Behavior > Target Policy > Custom Profiles opens the restored local editor; profiles can be created/copied/renamed/deleted, categorized by hostile/neutral/peaceful registered entities, assigned offensive/defensive/ignore rules, and applied to selected regiments through the existing server-owned `tg:set:custom` and `tg:rule|` actions. Nothing activates for a player who has not explicitly applied a profile.

## Files and systems touched

- `src/main/java/com/bannerclaim/V254TargetsClient.java`: imported and adapted original v25.4 client profile management and packet transport; removed missing UnifiedWheelScreen linkage and uses existing RegimentTargetPolicy.
- `src/main/java/com/bannerclaim/V254TargetsScreen.java`: imported original editor UI, adapted profile model and category defaults.
- `src/main/java/com/bannerclaim/TargetProfileStore.java`: pure Java validated persistence compatible with `config/realmforge_target_profiles.properties`; caps profiles, rules, names, IDs and invalid saved entries.
- `src/main/java/com/bannerclaim/RegimentLabClient.java`: adds read-only selected regimen UUID snapshot for the client editor.
- `src/main/java/com/bannerclaim/RegimentWheelScreen.java`: adds explicit Custom Profiles menu action.
- `src/audit/java/com/bannerclaim/TargetProfileStoreAudit.java`: Java 21 save/load/corruption regression suite; `build.gradle` registers check task.
- Source provenance: `recovery/2026-11-v254-command-wheel/authored/src/com/bannerclaim/V254TargetsClient.java` and `V254TargetsScreen.java`.

## Save and network compatibility

Existing optional `rfTargetMode` and `rfTargetRules` server-side NBT from draft PR #49 remain unchanged. This PR only adds a client-private `realmforge_target_profiles.properties` file using the original property key names, URL-safe base64 rule keys and UUID-backed selected profile indices. Reads clamp 24 profiles and 2,048 rules each, reject malformed keys and rules, and keep named profile rules local until explicitly applied to selected regiments. Application uses `RegimentCommandPayload` commands defined in PR #49; server validates owner and entity IDs, and old worlds lacking profile data retain original behavior. No new packet types, registries, saved world IDs or server data schemas.

## Tests and results

Java 21 `javac --release 21` and `java com.bannerclaim.TargetProfileStoreAudit`: **PASS, 28 assertions**, including Properties serialization, Unicode, selected UUID indices, custom rule preservation, bad IDs and roles, invalid counts, profile cap and 2,048-rule cap. Current main GitHub Actions runner attempts have failed before any execution steps, so no complete NeoForge 1.21.1 Gradle build or in-world rendering, interaction, packet delivery, save restart or modded-mob test has passed. In particular the exact adapted UI sources still require a real NeoForge compilation and Minecraft client test.

## Artifact provenance

This stacked branch starts from target policy commit `d7c51772c3d25ec0cd3ac5bd8d81a446e68106bf` on PR #49, which itself is based on main commit `6528a6880c0d217f8eb1bb592c3030abfc0fc2cf`. v25.4 external/test JAR reference SHA-256: `57dd2e2a1ea3c53b31f9ca330f9dff3f482b3cd7f81847620b9dbf2dbe59f82a`. Not a reproducible v25.4 release.

## Rollback / removal

Revert this PR's editor/client/store/audit/menu source commit. No server SavedData migration required; existing applied target rules remain stored on regiments unless removed by a separate data migration. Keep archival originals intact. Requires PR #49 to be present first. Later complete UnifiedWheel recovery can use these source classes instead of restoring duplicate per-profile logic.
