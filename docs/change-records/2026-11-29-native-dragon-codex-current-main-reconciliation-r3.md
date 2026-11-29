# 2026-11-29 — native Dragonborn Codex current-main reconciliation (r3)

**Status:** Draft source recovery; not merged. Full NeoForge compilation, payload registration/codecs, client rendering, multiplayer and in-world behavior remain unverified.
**Baseline:** authoritative main `c7476f0ff132b35ec9b1c2173a9829b6001c1fae`.
**Origin:** preserved PR #138 head `f40c0cc53ae56f9762872c18fd9d1e707ba97571`, ported from PR #119. This r3 increment reapplies the three integration hunks to exact current-main blobs; it does not transplant older branch history.

## Intent / requested behavior
Provide a native, read-only multiplayer Dragonborn Codex as a fallback when the embedded WebGUI Codex cannot open. The snapshot is server-authoritative, bounded and throttled; it exposes research state but no progression-changing actions.

## Before and after
Before: `/ascendancy codex` and the anchored desk depended on WebGUI opening successfully.
After: they retain the existing WebGUI attempt, then fall back to a native screen using a server-authoritative snapshot/request pair.

## Files and systems touched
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

## Save and network compatibility
No NBT, SavedData, registry, entity, progression or world-save changes. Protocol 11→12; compatible client/server builds required, protocol-11 compatibility not asserted. No save migration is needed.

## Tests and results
- Inherited isolated PR #138 evidence: 42 source-contract predicates; 150,066 bounded-text/UTF-16 assertions; 400,013 pure cooldown assertions. This evidence is not a full NeoForge compile or runtime test.
- Current r3 hosted source contract initially failed on a Python syntax error in the copied predicate list. The syntax is corrected in this commit; rerun pending.
- The main source-build record gate initially failed because this record lacked its required headings; these headings are added in this commit.
- Full Gradle compilation, payload codec/classloading, client rendering, multiplayer and in-world behavior remain unverified. No JAR or save test was produced.

## Artifact provenance
- Baseline main: `c7476f0ff132b35ec9b1c2173a9829b6001c1fae`.
- Reconciled Codex branch origin: `f40c0cc53ae56f9762872c18fd9d1e707ba97571`.
- Original PR #119 network/screen blobs: `0d50f374283e0b87b4b78f74ce7898324321586e` and `7aeba28431240a37ac620ab9a7d2598636b694f0`, as recorded in PR #138.
- PR #144 source/audit files are copied from the preserved PR #138 head, then integration hunks applied against current-main files.

## Rollback / removal
Remove the Codex additions, audit scripts/workflow and this record; restore the three modified files to the baseline and protocol-11 registration. No save migration or cleanup is required.
