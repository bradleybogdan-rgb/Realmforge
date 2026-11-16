# 2026-11-15 — v25.4 regiment target policies

**Status:** Authored recovery branch; Java 21 pure rule audit passed; full NeoForge CI/in-game verification pending.
**Date (UTC):** 2026-11-15
**Issue / PR / source commit:** branch `recovery/v254-regiment-target-policy-20261115`, based on `6528a6880c0d217f8eb1bb592c3030abfc0fc2cf`; see PR once created.
**Resulting artifact:** None verified. Do not substitute for the original v25.4 JAR.

## Intent / requested behavior

Recover original v25.4 target modes and custom per-mob server rules as real source in the current regiment architecture, without copying incompatible bytecode or overwriting the existing Commander controls.

## Before and after

Previously the source's native regiment AI inherited the default targeting rules, with no saved user profile. Now Commander > Behavior > Target Policy exposes Hostile Only, Neutral Only and Hostile + Neutral. The packet handler recognizes original `tg:set:` and `tg:rule|` actions with owner checks. Saved regiments gain opt-in target policy and custom overrides (custom editor not yet available). Native mob target hooks and fallback scanning observe settings after kingdom diplomacy. Old saves and regiments without a policy retain the legacy behavior.

## Files and systems touched

`src/main/java/com/bannerclaim/RegimentTargetPolicy.java` (new pure rule math); `PatrolManager.java` (private saved patrol policy, owner-checked actions, optional NBT read/write, per-enlisted-mob policy lookup); `MobUnitBridge.java` (automatic/native/command targeting); `RegimentCommandBridge.java` (target order dispatch); `RegimentCommandPayload.java` (192-character action codec); `RegimentWheelScreen.java` (Behavior > Target Policy submenu). Added `src/audit/java/com/bannerclaim/RegimentTargetPolicyAudit.java` and Gradle check task. Historical source: `recovery/2026-11-v254-command-wheel/authored/src/com/bannerclaim/V254TargetRules.java` and `PatchV254.java`.

## Save and network compatibility

Optional `rfTargetMode` and `rfTargetRules` are stored on existing `bannerclaim_patrols` data. Absent keys preserve original behavior, invalid modes are ignored; valid `o/d/i` per-species rules are bounded to 2048 and accepted only for registered non-MISC entities in a custom profile. `tg:` actions require the player's own surviving regiment, and bad or unauthorized commands are consumed. Policy cannot authorize attacks on kingdom allies, players or owned pets. Packet type is unchanged but read/write action limit grows from 24 to 192, so old/new multiplayer client/server compatibility **must be checked**. No registry IDs or troop identities changed. Backup worlds before installation.

## Tests and results

Java 21 standalone `RegimentTargetPolicyAudit`: 49 assertions **PASS** (category and neutral exceptions, valid modes/rules, legacy behavior, hostile/neutral/mixed/custom and override cases). Full NeoForge build, packet encoding, world-save round trip, client commands, target AI, multiplayer and Minecraft in-game tests **not verified**. Existing GitHub Actions runs failed before a runner was assigned, not due to confirmed source compilation errors.

## Artifact provenance

Base `6528a6880c0d217f8eb1bb592c3030abfc0fc2cf`; commit and CI run are tracked in the PR. External/test v25.4 SHA-256: `57dd2e2a1ea3c53b31f9ca330f9dff3f482b3cd7f81847620b9dbf2dbe59f82a`. No verified source-built JAR. Missing UnifiedWheel / custom UI / Dragonborn V21 means full v25.4 parity is **not** achieved.

## Rollback / removal

Revert this PR's production/source commit(s), plus the new audit and check task. Historical records should remain preserved. Optional NBT target keys can be ignored by old source to restore legacy behavior without deleting saved worlds. Later custom profile UI must be adjusted before removing server policy API.
