# 2026-11-29 — native Dragonborn Codex current-main reconciliation (r3)

**Status:** Draft source recovery; not merged. Full NeoForge compilation, payload registration/codecs, client rendering, multiplayer and in-world behavior remain unverified.
**Baseline:** authoritative main `4530b803ed66440a90489b4c4fcb3fa0dbd41607`.
**Origin:** preserved PR #138 head `f40c0cc53ae56f9762872c18fd9d1e707ba97571`, which ported Codex network/screen source from PR #119 and added bounded-text and request-cooldown audits. This r3 increment reapplies the three integration hunks to exact current-main blobs; it does not transplant the older branch history.

## Change
- Add a read-only server-authoritative Codex request/snapshot pair and native chapter screen.
- Server requests require Dragonborn, alive, non-spectator; snapshots use the current server-side view, copy/clamp bounded fields and throttle refresh to 10 ticks.
- Use the native screen only as a fallback when the established Web Ledger Codex does not open, including the desk interaction and `/ascendancy codex`.
- Advance payload protocol 11→12. Compatible client/server builds are required; protocol-11 compatibility is not asserted.
- Add a deterministic source contract, UTF-16 bounds audit and clock-rewind/overflow-safe cooldown audit. The dedicated audit workflow pins checkout and Java actions to exact SHA references.

## Files
- `src/main/java/com/bannerclaim/ascendancy/dragonborn/DragonCodexNetwork.java`
- `src/main/java/com/bannerclaim/ascendancy/dragonborn/DragonCodexScreen.java`
- `src/main/java/com/bannerclaim/ascendancy/dragonborn/DragonCodexRequestCooldownRules.java`
- `src/audit/java/com/bannerclaim/ascendancy/dragonborn/DragonCodexRequestCooldownAudit.java`
- `src/main/java/com/bannerclaim/ascendancy/command/AscendancyCommands.java`
- `src/main/java/com/bannerclaim/ascendancy/dragonborn/Dragonborn.java`
- `src/main/java/com/bannerclaim/ascendancy/network/ProgressSync.java`
- `tools/audit_native_dragon_codex.py`
- `tools/audit_codex_utf16_bounds.py`
- `tools/audit_codex_request_cooldown.py`
- `.github/workflows/native-dragon-codex-source-contract.yml`
- this record

## Validation
- Inherited isolated audit evidence on PR #138: 42 source-contract predicates; 150,066 assertions for boundedText/UTF-16 fuzz; 400,013 assertions for pure cooldown rules. These are not a full NeoForge compile or runtime test.
- This r3 reconciliation awaits its hosted source-contract workflow. The main source-build workflow remains blocked by three missing V94 bridge symbols on current main.
- No JAR was produced and no in-world or save test was performed.

## Compatibility and rollback
- No NBT, SavedData, registry, entity, progression or world-save changes.
- Protocol changes from 11 to 12, so client and server must use compatible builds.
- Roll back by removing the three Codex additions, audit scripts/workflow and this record, then restoring the three modified source files and protocol-11 registration. No save migration or cleanup is required.
