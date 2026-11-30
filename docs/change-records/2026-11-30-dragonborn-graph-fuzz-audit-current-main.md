# 2026-11-30 — Dragonborn graph fuzz audit, clean current-main port

**Status:** Draft recovery. The graph and original 31-case foundation audit are already on main; this is a test-only extension.
**Base main:** \`64dcf069abe4d828bf67c6fe10fcb06a49515e8d\`.
**Branch:** \`recovery/dragonborn-graph-fuzz-audit-current-main-2026-11-30\`.

## Intent / requested behavior

Add deterministic, isolated Java 21 prerequisite decision fuzz coverage for the already-recovered Dragonborn graph, without enabling Dragonborn gameplay.

## Before and after

**Before:** Main already contained the authored graph and original 31-case audit, plus the pure graph/breath/wing audit task. It did not fuzz graph prerequisite decisions independently.

**After:** The existing isolated compile task also compiles the new fuzz audit; the generated audit task is wired into Gradle \`check\` and a dedicated source-contract workflow.

## Files and systems touched

- \`src/audit/java/com/bannerclaim/DragonbornGraphFuzzAudit.java\`
- \`build.gradle\` (existing pure-Java audit source list, task loop and \`check\` dependency)
- \`tools/audit_dragonborn_graph_fuzz_source_contract.py\`
- \`.github/workflows/dragonborn-graph-fuzz-source-contract.yml\`
- This change record.

The graph is not integrated into ClassCatalog, Progress, AscendancyCommands, client, packet, registry, world or runtime; it remains inert.

## Save and network compatibility

test-only. **No save** / NBT / SavedData changes. **No protocol** / packet / registry / world migration / gameplay changes. The graph is not integrated into class selection, purchase, Codex rendering, player runtime or entity behavior. Existing save data is untouched.

## Tests and results

- **PASS locally:** OpenJDK 21.0.12.1 \`javac --release 21\` compilation of the exact graph, original audit and fuzz audit.
- **PASS locally:** Original foundation audit — **31 assertions**.
- **PASS locally:** Deterministic graph fuzz audit — **110,022 assertions**.
- **PASS locally:** Source-contract self-test (2/2).
- **Hosted validation:** source-contract and Gradle fuzz workflow pending after record correction.

## Artifact provenance

The original graph and foundation audit were already integrated into main via commits \`64cd40b2fb3f396b620ce01222dd0905921f1666\` and \`f9e9a161e1a17e08b2626d3bd826776fbbf3ca52\`.

- Original graph Git blob: \`dbc9d891d75e51972718e74915406352f22d0500\`.
- Original foundation audit Git blob: \`9c3f6574f8898b190cd6e93ea68546771d1bec64\`.
- New fuzz audit Git blob: \`3b3ba2c311eaeac0acfcc10d25da810fa3c593bb\`; SHA-256 \`59e42cd3f72eb3ff89a59381b7fec9dda31b298fca13a0bbbd4e970df6106c5c\`.

## Rollback / removal

Revert the fuzz audit source, Gradle task-list/check wiring, source-contract script/workflow and this record. No save cleanup or migration is required.

## Limitations

Full Gradle/NeoForge build and in-world parity remain blocked by unrelated missing V94 ledger bridge sources. No source-built JAR or playable Dragonborn parity is claimed.
