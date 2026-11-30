# 2026-11-30 — Dragonborn graph fuzz audit, clean current-main port

**Status:** Draft recovery. The graph and original 31-case foundation audit are already on main; this is a test-only extension.
**Base main:** \`64dcf069abe4d828bf67c6fe10fcb06a49515e8d\`.
**Branch:** \`recovery/dragonborn-graph-fuzz-audit-current-main-2026-11-30\`.

## Provenance

The graph and original foundation audit were already integrated into main via commits \`64cd40b2fb3f396b620ce01222dd0905921f1666\` and \`f9e9a161e1a17e08b2626d3bd826776fbbf3ca52\`. This port adds a deterministic prerequisite-decision audit and wiring only.

- Original graph Git blob: \`dbc9d891d75e51972718e74915406352f22d0500\`.
- Original foundation audit Git blob: \`9c3f6574f8898b190cd6e93ea68546771d1bec64\`.
- New fuzz audit Git blob: \`3b3ba2c311eaeac0acfcc10d25da810fa3c593bb\`; SHA-256 \`59e42cd3f72eb3ff89a59381b7fec9dda31b298fca13a0bbbd4e970df6106c5c\`.

## Scope and validation

- Add a seeded Java 21 audit for graph uniqueness, known clues, immutable metadata, prerequisite decision logic and unknown node IDs.
- Wire it into the existing pure-Java graph/breath/wing audit compilation and \`check\`.
- **PASS locally:** OpenJDK 21.0.12.1 \`javac --release 21\` compilation of exact graph, original audit and fuzz audit.
- **PASS locally:** Original foundation audit — **31 assertions**.
- **PASS locally:** Deterministic graph fuzz audit — **110,022 assertions**.
- **PASS locally:** Source-contract self-test and exact-source/wiring predicates (hosted run pending).

**Test-only. No save** / NBT / SavedData / protocol / packet / registry / world migration / gameplay change. The graph is not integrated into ClassCatalog, Progress, AscendancyCommands, selection, purchases, Codex rendering or runtime.

## Rollback and limitations

Rollback is reverting the fuzz audit source, Gradle task wiring, contract workflow/script and this record; no save cleanup. Full Gradle/NeoForge build and in-world parity remain blocked by unrelated missing V94 ledger bridge sources. No source-built JAR or playable Dragonborn parity is claimed.
