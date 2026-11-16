# 2026-11-15 — continuous owner-follow for v25.4 player regiment wheel

**Status:** Source authored and rule-audited on stacked recovery branch; full NeoForge compilation, integration and in-game testing pending.
**Date (UTC):** 2026-11-16 (requested Nov 15 America/Edmonton)
**Issue / PR / source commit:** Stacked on PR #51 commit `bbd762f2ce1ecd2e0cd962de77c3671d846d528b`. New integration PR/commit recorded on GitHub.
**Resulting artifact:** None verified. Do not distribute as a tested mod.

## Intent / requested behavior

Complete v25.4's Follow option as a real, continuous server-authoritative order for selected player regiments, not an instant move to a stale player location or a teleported unit. Keep source-of-truth, tests and rollback records on GitHub.

## Before and after

Before: the recovered five-command wheel displayed Follow as disabled and had no player-follow state. After: Follow dispatches a new `follow_owner` action through the same owner-validated RegimentCommandPayload and RegimentCommandBridge. Player regiments follow their *owning player*, not a client-chosen UUID or position, using the existing 40-tick saved-patrol simulation and BannerAI physical movement. The owner may walk while a regiment follows; goals update only after 12-block displacement. Regiments halt within 16 blocks and resume after separation exceeds 24 blocks. They suspend when the owner logs off, changes dimension or separates by more than 256 blocks, without teleportation, chunk tickets or new soldier entities. They may resume if the owner returns within range in the same dimension. Combat remains authoritative while inBattle.

## Files and systems touched

- `src/main/java/com/bannerclaim/RegimentFollowRules.java`: pure Java decision policy and thresholds.
- `src/main/java/com/bannerclaim/PatrolManager.java`: owner-only Follow entry, periodic retargeting and stop logic, optional follow state in saved patrol data, cancelation by manual routes / Hold / Hunt / encamp orders.
- `src/main/java/com/bannerclaim/RegimentCommandBridge.java`: authorizes Follow only through the existing player-regiment ownership, 256-block soldier range and routed-regiment checks.
- `src/main/java/com/bannerclaim/V254WheelContract.java` and `V254QuickWheelScreen.java`: enable Follow as a server-validated command and update its UI label.
- `src/audit/java/com/bannerclaim/RegimentFollowRulesAudit.java`: 39 offline Java 21 assertions; `V254WheelContractAudit.java` rechecks the enabled Follow action; `build.gradle` registers the new audit under Gradle check.

## Save and network compatibility

The existing `bannerclaim_patrols` SavedData gets one optional boolean `rfFollowOwner`, written only for active follows. Old saves default to false. This is separate from `rfTargetMode` target profiles and uses the unchanged regiment-command packet type / action length from PR #49. The server derives the destination from the regimental owner and checks same dimension and world border. The owner UUID is not supplied by the client. No new entity types, registries, teleportation, chunk loading or forced deployment. Manual waypoints, Patrol, Guard/Stay and Hunt deactivate following; editing target profiles does not.

## Tests and results

- **PASS:** Local Java 21 `javac --release 21` + `java com.bannerclaim.RegimentFollowRulesAudit` — 39 assertions on deadbands, retargeting, online/offline, dimension validity, world border and separation limits.
- **PENDING:** Full Java 21 NeoForge 1.21.1 source compile, end-to-end multiplayer packets, actual BannerAI follow paths, 40-tick timing, physical/virtual transition, save reload, owner rejoin, NPC engagement and Y-level pathing, due to missing functional GitHub Actions runners. This audit is not a substitute for game testing.
- **CAVEAT:** The original v25.4 UnifiedWheelScreen and Dragonborn/companion functionality remain unrecovered; this implements selected *player regiments only*.

## Artifact provenance

PR #51 parent: `bbd762f2ce1ecd2e0cd962de77c3671d846d528b`. Original v25.4 patched JAR reference SHA-256 `57dd2e2a1ea3c53b31f9ca330f9dff3f482b3cd7f81847620b9dbf2dbe59f82a`. No new source-built or audited JAR hash.

## Rollback / removal

Revert this PR's follow changes, audit and saved-data hooks. Optional `rfFollowOwner` values left behind in saved games are ignored by older code; no destructive migration. If later replacing Follow with a complete original wheel and companion support, keep a migration path for this flag, remove superseded action handlers and preserve the owner-verification boundary.
