# 2026-11-29 — native Dragonborn Codex current-main reconciliation (r3)

**Status:** Draft source recovery; not merged. Full NeoForge compilation, payload registration/codecs, client rendering, multiplayer and in-world behavior remain unverified.
**Baseline:** authoritative main `4530b803ed66440a90489b4c4fcb3fa0dbd41607`.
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
- Hosted Native Codex source-contract run `46314570822`: passed. Extracted bounded-text/UTF-16 audit, self-test, 42 source-contract predicates and the cooldown audit completed successfully.
- Source-build run `46314570826`: reversible-change record gate, V18 source contract/simulation and pinned dependency fetch passed; Gradle compile failed on the current-main duplicate `TrunkSpark` declaration in `DragonBreathLightningV16.java:347`. A secondary Gradle compile NPE occurred after that Java compile error. No JAR/provenance artifact was produced.
- Separate PR #143 branch has the bounded `TrunkSparkV18` rename correction, but its broader compile still reports three missing V94 bridge symbols. That overlapping fix is not duplicated in this Codex port.
- Inherited isolated PR #138 evidence: 42 source-contract predicates; 150,066 bounded-text/UTF-16 assertions; 400,013 pure cooldown assertions. This is not full NeoForge/runtime validation.
- Payload codec/classloading, client rendering, multiplayer and in-world behavior remain unverified. No source-built JAR or save test was produced.

## Artifact provenance
- Baseline main: `4530b803ed66440a90489b4c4fcb3fa0dbd41607`.
- Reconciled Codex source origin: PR #138 head `f40c0cc53ae56f9762872c18fd9d1e707ba97571`.
- Original PR #119 network/screen blobs: `0d50f374283e0b87b4b78f74ce7898324321586e` and `7aeba28431240a37ac620ab9a7d2598636b694f0`, as recorded in PR #138.
- Current branch: `recovery/native-dragon-codex-current-main-2026-11-29-r3`; hosted evidence above refers to commit `5747866cf66b7bf1819a6917a9166b12c0ea0cb2`.

## Rollback / removal
Remove the Codex additions, audit scripts/workflow and this record; restore the three modified files to the baseline and protocol-11 registration. No save migration or cleanup is required.
