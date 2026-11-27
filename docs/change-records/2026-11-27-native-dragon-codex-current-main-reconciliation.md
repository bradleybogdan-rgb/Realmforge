# 2026-11-27 — Native Dragonborn Codex branch reconciliation

- Reconciled draft PR #119 onto current main `10cf79c135fd0994fdfa96ae10bffc5ee82ff38c` without changing main.
- Previous Codex branch head: `48d55dc3eaea13b44025a763dab34a08cd16942e`; retained as the second parent of the reconciliation commit.
- Main tree: `9321fedf90d5e6cd43015e4d3addca99bb46db47`; Codex branch tree: `4d617678655c441c49fdcc79c36c02b3b13b03df`.
- Direct file-path intersection between the 16 Codex PR files and the five main paths since the original base `98e7da42db2e3927da7cddbb7df87aa57e14ffb0`: **0**. No conflict-resolution edits were required; the 16 branch blobs were carried unchanged.
- Validation evidence is carried from the existing PR record: 42 source-contract predicates, 5,457 adaptive-layout assertions, and 64 UTF-16-bound harness assertions. Those tests were not rerun in this reconciliation.
- **Not verified:** full Gradle/NeoForge compilation, protocol-12 codec registration/classloading, live GUI rendering, client/server handshake, multiplayer or in-world testing. Protocol 12 remains a client/server compatibility requirement.
- Save/NBT/registry changes: none. No save migration.
- Rollback: move the PR branch back to the previous head `48d55dc3eaea13b44025a763dab34a08cd16942e` or revert the reconciliation commit; main remains untouched.
