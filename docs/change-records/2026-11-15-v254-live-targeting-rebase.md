# 2026-11-15 — Rebase live regiment target-policy runtime onto current main

**Status:** Draft source integration with independent Java 21 policy and permission tests passed. This is NOT a compiled or gameplay-tested NeoForge release.
**Date:** November 15, 2026 America/Edmonton / November 16 UTC.
**Parent main:** `3c57e598640f772bd850741790df4c3f0313d7aa` (validate live main SHA before using this integration).
**Origin:** Original runtime changes from draft PR #49 (`d7c51772c3d25ec0cd3ac5bd8d81a446e68106bf`), rebased on current main without duplicating pure Java policy/audit files already promoted in PR #57.

## Intent / requested behavior

Turn the existing v25.4 targeting math into a genuinely connected and owner-authorized regiment feature. Player-owned regiments gain Hostile Only, Neutral Only and Hostile + Neutral policies in Commander > Behavior > Target Policy, plus an authenticated saved custom-rule protocol for the forthcoming editor. Original behavior remains default when no policy has been configured. Never let a client-chosen species override kingdom diplomacy, pet safety or combat authority.

## Before and after

Before: main contained the `RegimentTargetPolicy` pure math and test, but no registered server packet consumer, no patrol saved rules, and no native mob-target integration. After this draft branch, `RegimentCommandBridge` recognizes `tg:set:*` and `tg:rule|namespace:entity|o/d/i`, `PatrolManager` stores opt-in `rfTargetMode/rfTargetRules`, Commander has three built-in targeting modes, and `MobUnitBridge` applies the settings at command, scanning, melee and native target-selection choke points. Diplomacy is checked before expanding wild-neutrals into possible targets. Server never trusts client-supplied ownership, registry validity or custom rule counts.

Compared with the original PR #49 runtime, this branch additionally uses `RegimentTargetOrderGate` for mode/rule changes. 45 offline assertions cover owner/survivor and custom-rule authorization; the gate is used directly by `PatrolManager.targetCommand`. Existing engine must still be tested for correct NPC and pet interactions, including when target modes are set on multiple regiments. The server's `targetPolicyDecision` currently scans saved patrols per candidate; this is a potential load/performance issue at hundreds of soldiers and should be profiled/optimized before general release.

## Files and systems touched

- `MobUnitBridge.java` — native target, commanded target, fallback melee and nearby threat selection.
- `PatrolManager.java` — persistent opt-in target mode/rules, direct server ownership and registry checks; new authorization-gate call and 2048-rule limit.
- `RegimentCommandBridge.java` — consumes `tg:` actions before ordinary regiment commands.
- `RegimentCommandPayload.java` — maximum action length 24→192 UTF-8 characters for species-rule commands.
- `RegimentWheelScreen.java` — Behavior > Target Policy (Hostile, Neutral, Mixed).
- `RegimentTargetOrderGate.java` and `RegimentTargetOrderGateAudit.java` — independently testable access decisions invoked by server runtime.
- `build.gradle` — register 45-case gate audit in ordinary `check`.
- This change record. Existing `RegimentTargetPolicy.java` and its 49-case audit are **not** duplicated or replaced on main.

## Save and network compatibility

Adds optional `rfTargetMode` and `rfTargetRules` to existing `bannerclaim_patrols` saved data, defaulting to legacy AI on old worlds. Save custom rules only when the mode is valid and cap custom species rules at 2048 per regiment. Unknown optional NBT keys are ignored by older builds; however copying/writing worlds back through an older build may discard them. Back up a test world first. `RegimentCommandPayload` wire max grows from 24 to 192, so mixed-version clients/servers must not be assumed compatible. No new packet type or soldier registry ID. Pets and players are not legitimate species policy targets; allied and neutral NPC kingdoms must remain protected. Actual in-world conflict and client packet tests are still required.

## Tests and results

- **PASS:** Original `RegimentTargetPolicyAudit` (49 tests) remains committed in main from PR #57; source verified against original Git blob.
- **PASS:** Executed local Java 21 `javac --release 21` + `RegimentTargetOrderGateAudit` **45/45 assertions**; locally tested `RegimentTargetOrderGate.java` SHA `4810534255e93e897bbd6ac67d60b5e27b25a627`, audit SHA `b191e948e3fc760330fef74f7e12afb844ecefcd`.
- **PASS:** Original runtime five files were checked against old main tree at `6528a6880c0d217f8eb1bb592c3030abfc0fc2cf`; current main has unchanged blobs for each of those paths. Modified `PatrolManager` is checked against one-anchor edits before committing.
- **PENDING:** Full NeoForge 1.21.1 compilation; `./gradlew clean build`; client GUI, 192-char packet, server save reload, hostile/neutral/custom policy behaviour, ally/pet/player no-friendly-fire tests, performance at large regiment counts and multiplayer versions. GitHub Actions currently fails before runners start (zero steps, 0 ms billable): this is not a compiler result.
- **DO NOT MERGE TO MAIN UNTIL ACTUAL NEOFORGE BUILD + IN-GAME TESTS PASS**. This source-backfill branch is a ready-to-test implementation, not a proof it will run on live worlds.

## Artifact provenance

Original live server/native AI patches from `recovery/v254-regiment-target-policy-20261115` and PR #49. Main first-party pure policy original blob `cc21817dff518095fe72c4e4303f61ada36bde80`. The prior v25.4 Riverstone test JAR reference SHA-256 `57dd2e2a1ea3c53b31f9ca330f9dff3f482b3cd7f81847620b9dbf2dbe59f82a`. No new playable JAR built or claimed.

## Rollback / removal

Revert this integration PR's five runtime files, order authorization gate/test, Gradle gate task and record. Leave the already-promoted pure `RegimentTargetPolicy` and other source foundations intact. Old saves with absent target keys retain existing AI. If reverting while worlds contain new target keys, preserve backups and re-test legacy save downgrade behavior.


## Performance follow-up — indexed live target lookup

The initial server integration repeatedly scanned all saved player patrols for each mob target candidate. A bounded, transient `RegimentTargetIndex<Patrol>` now builds a UUID lookup once per server tick (or when the roster list size changes) and is used directly by `PatrolManager.targetPolicyDecision`. This preserves the existing diplomacy checks and policy decision semantics, while reducing the hot path from a linear patrol scan per candidate to a constant-time map lookup after that tick's index build. No index is saved to NBT, and the next tick rebuilds it from authoritative data. Same-tick same-size roster substitution requires explicit invalidation; index has `invalidate()` for that case, and a future gameplay test must verify any such lifecycle path.

**PASS:** Original proposed index + Java 21 audit compiled and executed locally: **1017/1017 assertions**, including a 1000-regiment synthetic roster, 1000 lookups in the same tick with only one 1000-item scan, next-tick rebuilds, size changes, explicit same-tick invalidation, duplicate IDs and null entries. Original tested Git blobs after commit should be `333c2b4207043ca4633fdf7fe7d190033e3e1e73` (index) and `3ad743be9f707a603d479730353cd8e2000fb34b` (audit). Does not prove in-world frame-time or TPS parity; that remains a release gate.
