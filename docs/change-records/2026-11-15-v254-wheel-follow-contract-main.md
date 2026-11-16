# 2026-11-15 — Verified v25.4 quick-wheel contract and owner-follow policy

**Status:** Two tested original rule contracts in main; **not** actual v25.4 in-game wheel or player-follow behavior.
**Date:** November 15 America/Edmonton, November 16 UTC.
**Main base SHA:** `b22eeb5f94347d32d781a175f750fa108abcdfc1`.

## Intent / requested behavior

Continue the full Realmforge v25.4 source recovery by promoting independently verified, dependency-free rule logic to the authoritative main branch, while leaving still-uncompiled Minecraft client/server gameplay handlers in draft PRs.

## Before and after

Before: v25.4 wheel command IDs/order and regiment-owner Follow decision logic existed in stacked source PRs #51–52, but not as first-party code in current main. After: the exact original pure Java `V254WheelContract` and `RegimentFollowRules` classes, plus audits, exist on main. The command contract enumerates Guard, Stay, Follow, Hunt and Targets, mapping to expected command IDs; the follow logic encodes distance thresholds (stop 16, start 24, retarget 12, maximum separation 256) and offline/invalid dimension/world-border stop conditions.

**No runtime activation:** On main, `RegimentCommandBridge` does not yet accept the new follow command; `PatrolManager` does not yet follow owners, and `V254QuickWheelScreen` is not registered. The pure command contract's `follow_owner` is a documented future server action, NOT a working control. Likewise no claim is made that the historical companion-specific UnifiedWheelScreen or Dragonborn wheel is rebuilt.

## Files and systems touched

- `src/main/java/com/bannerclaim/V254WheelContract.java`: exact source blob `9e6a4bdae012bc2e3c3fdc84ceb861efeb5a0a23`.
- `src/audit/java/com/bannerclaim/V254WheelContractAudit.java`: exact audit blob `cfed8811946f3849bc733977c26108155f688b03`.
- `src/main/java/com/bannerclaim/RegimentFollowRules.java`: exact source blob `7fbfa0845dd4ee8501e26e91b4468c0be4d79963`.
- `src/audit/java/com/bannerclaim/RegimentFollowRulesAudit.java`: exact audit blob `d53d542b24327fa0310fd4da99fd168042fd916f`.
- `build.gradle`: add standalone Java 21 compilation and audits `auditV254WheelContract` and `auditRegimentOwnerFollow` under `check`.
- This reversible change record. Source history remains intact in `recovery/v254-continuous-follow-source-20261115` (draft PR #52).

## Save and network compatibility

This patch adds only unreferenced pure Java classes and Java-only audits. No player save, world NBT, registry, mob state, server tick, client event, command packet codec, texture, GUI or networking behavior changes. Previously saved worlds behave exactly as before. Follow activation later will require a new optional `rfFollowOwner` NBT key, server ownership validations, and real multiplayer/in-game regression testing; none are performed or claimed by this patch.

## Tests and results

- **PASS:** Exact `V254WheelContract.java` and `V254WheelContractAudit.java` compiled using JDK 21 `javac --release 21` and executed, **27/27 assertions passed**. Both local `git hash-object` values match original Github Git blobs above.
- **PASS:** Exact `RegimentFollowRules.java` and `RegimentFollowRulesAudit.java` compiled using JDK 21 `javac --release 21` and executed, **39/39 assertions passed**, matching both historical Git blobs.
- **66/66 actual executed pure-Java assertions** cover action order/angles, control mapping, follow distance deadbands, logout, invalid destination and excessive player separation.
- **PENDING:** Full Java 21 NeoForge 1.21.1 Gradle `clean build`, UI rendering, packet authorization, server tick progression, continuous Follow in the world and physicalization. GitHub Actions jobs fail before runner assignment (zero steps/time), not as confirmed Java compile errors.

## Artifact provenance

Source/authored audit blobs from PR #52 branch `recovery/v254-continuous-follow-source-20261115`; main parent `b22eeb5f94347d32d781a175f750fa108abcdfc1`. Latest v25.4 Riverstone test JAR reference SHA-256 `57dd2e2a1ea3c53b31f9ca330f9dff3f482b3cd7f81847620b9dbf2dbe59f82a`. No new executable or source-built mod jar created.

## Rollback / removal

Revert the four unreferenced Java files and two Gradle audit tasks without world migrations. Keep historical source links and this dated record as needed. When integrating stacked runtime PRs #51/#52 into main, deduplicate these source and audit tasks rather than overwriting newer fixes.
