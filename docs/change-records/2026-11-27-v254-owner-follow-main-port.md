# 2026-11-27 — Persistent owner-follow port to current UnifiedWheel

**Status:** Draft source recovery on a current-main branch. Production source port is not merged; full NeoForge compilation, save round-trip and in-world movement remain unverified.
**Base:** \`10cf79c135fd0994fdfa96ae10bffc5ee82ff38c\`
**Provenance:** Ported the independent owner-follow runtime hunks from stacked recovery PR #52 (\`recovery/v254-continuous-follow-source20261115\`) onto the current \`PatrolManager\`/route-mode architecture, adapting the existing \`UnifiedWheelScreen\` and \`rf_follow\` server path rather than transplanting its older quick-wheel screen or target-policy stack.

## Scope

- The existing UnifiedWheel Follow intent (\`rf_follow\`) now dispatches into \`follow_owner\` after the server ownership/range gate.
- The follow flag is optional SavedData (\`rfFollowOwner\`); absent on old saves defaults false and it is written only while active.
- The existing pure \`RegimentFollowRules\` policy uses 16-block stop, 24-block resume, 12-block retarget deadband and 256-block maximum separation.
- Follow is updated at the existing 40-tick strategic cadence, derives the destination from the online owner in the same dimension and within the world border, and pauses while the regiment is in combat/routed. No teleport, forced chunk loading, UUID from client, or new packet/protocol is introduced.
- Manual routes, queue/loop closure, encamp, Hold/Reform/Regroup and Hunt cancel owner-follow. The old transient \`REGIMENTS\` Follow loop is removed to prevent duplicate movement.
- No client UI changes: the current main already has the Follow command.

## Compatibility / save

Optional boolean key in the existing \`bannerclaim_patrols\` SavedData; old saves default to false. No new registry, entity, packet, codec, protocol or dimension-transfer path. No migration is needed. The command path currently accepts deployed player regiments only; the saved rule helper is not a teleport/materialization mechanism.

## Validation

- **PASS:** Exact fetched helper and baseline audit reproduced locally; Git blob hashes verified. OpenJDK 21 \`javac --release 21\` + original \`RegimentFollowRulesAudit\` — **40 assertions**.
- **PASS:** Extended the exact helper/audit fixture with a deterministic, boundary-weighted 50,000-case randomized decision comparison. The oracle covers owner/destination validity, separation stop/start/max thresholds, marching drift/retarget thresholds and non-finite values. OpenJDK 21 compilation/execution — **50,040 assertions**; seed \`0x52464f4c4c4f5731\` fixed for reproducibility.
- **PASS:** Exact-source contract recheck against the fetched branch source — **25/25 predicates** covering ownership/range gate, follow dispatch, persistence, dimension/border, combat/routed, no teleport/chunk ticket, 40-tick cadence, cancellation paths and Hunt dispatch.
- **PASS:** Audit self-test reproduced locally — **26 assertions**.
- **NOT VERIFIED:** Full NeoForge/Gradle build, NBT save/load round-trip, physical BannerAI movement, virtualized route state, combat interruption, dimension/world-border behavior, multiplayer packet path, in-world performance. Hosted runner allocation has repeatedly failed before steps; this is not a compile verdict. PR #130 runs 46018956543 (contract) and 46018956197 (source build) both completed failure with \`steps:null\`, \`runner_name:null\` and \`logs_url:null\`; no retry was initiated.
- The committed Python audit has not yet been executed against a full checkout; the exact-source check above was run in the tool runtime against the fetched branch blobs. Its reconstructed local self-test copy was not blob-verified against the committed script.

## Files

- \`PatrolManager.java\`: persisted flag, owner-derived follow update, cancellation and cadence.
- \`RegimentCommandBridge.java\`: owner/range gate and dispatch.
- \`UnifiedWheelServer.java\`: adapts current \`rf_follow\` wheel intent and removes obsolete transient Follow handling.
- \`src/audit/java/com/bannerclaim/RegimentFollowRulesAudit.java\`: 40 fixed assertions plus the new 50,000-case deterministic fuzz sweep.
- \`tools/audit_regiment_owner_follow_source.py\`: static contract + self-test.
- \`.github/workflows/regiment-owner-follow-contract.yml\`: source-contract and pure Java rules audit.
- This change record.

## Rollback

Revert this branch/PR. Remove the \`rfFollowOwner\` optional field read/write and update, remove the follow-owner methods/dispatch, restore the transient Follow handler if desired. Existing saves without the optional key remain unchanged; no migration or cleanup is required.

## Remaining dependency

The full v25.4 command-wheel/Dragonborn source parity is not established. This port only recovers the continuous player-regiment Follow feature; it is not a playable or released build.
