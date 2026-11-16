# 2026-11-15 — Dragonborn authored foundation and save preservation

**Status:** Source-recovery draft only, NOT an enabled Dragonborn playable class. Full NeoForge compile, in-game verification, and historical v25.4 parity remain pending.
**UTC date:** November 16, 2026 (requested locally November 15, 2026).
**Base:** `67d7d2a2c3298e5823c5494f9b10ec6d8b81a7cd` on `recovery/v254-continuous-follow-source-20261115`.
**Original source:** `feature/dragonborn-wyrmheart-v01` at `c2fdb91bc4455f3a28a259c672e078bc5ce0db58`.

## Purpose and changes

Restore the original 7-node Codex and 5 proposed Dragonborn bloodlines, pressure-based breath rules and constrained wing-physics arithmetic as **real first-party Java** compiled from GitHub source rather than binary-only patch material. Import original audited classes by exact Git blob SHA, preserving attribution/provenance. Surgical updates to current `ClassCatalog`, `Progress` and `AscendancyCommands` retain later Lich, Lycanthrope and Vampire features rather than overwriting them with older Dragonborn branch versions.

The Dragonborn catalog references the real `DragonbornGraph`, not generic fake skill nodes. Previously saved `dragonDiscoveries`, `lastDragonBreathTick` and `db_*` unlocks are preserved. Unknown future discovery IDs are retained (64 max, 64 chars each) to avoid damaging data from later v25.4 JARs. Existing saved Dragonborn characters may inspect their graph via `/ascendancy dragon codex` or `/ascendancy tree`.

**Deliberate safety gate:** New Dragonborn selection (primary and secondary), spending skill points on dragon nodes, and choosing an unfinished bloodline are disabled until the actual runtime and trials are integrated. Saved Dragonborn abilities are not deleted, but they are not newly granted or advertised as working. A historical character can inspect the restored metadata without losing points to unimplemented skills.

## Changed files and interactions

- `ClassCatalog.java`: register Dragonborn class identity and five historical bloodline names; no generic skill purchases.
- `Progress.java`: optional, bounded, loss-averse Dragonborn NBT read/write; preserve existing Vampire migration, Lich and Lycanthrope logic; gate incomplete purchases.
- `AscendancyCommands.java`: add read-only `dragon codex` and Dragonborn tree listing for existing saved users; prevent new irreversible class selection.
- `DragonbornGraph.java`, `DragonBreathRules.java`, `DragonWingPhysics.java`: imported verbatim from original authored feature branch.
- `DragonbornFoundationAudit.java`, `DragonBreathRulesAudit.java`, `DragonWingPhysicsAudit.java`: imported original pure Java audit sources.
- `build.gradle`: three isolated Java 21 `check` tasks for graph, breath and wing math; unchanged NeoForge plugin setup.
- This dated rollback record.

## Compatibility and tests

- No new network packet type, codec field, client screen registration, entity, worldgen, sound or texture is added in this patch.
- The existing `ascendancy_data` SavedData-in-player-NBT remains the key. Older saves simply load no Dragonborn data; later Dragonborn saves retain known/unknown discovery keys and historical breath tick.
- Prior Lich/Lycanthrope/Vampire behaviour is intentionally left intact by surgical patch. New menu and skills are **not** enabled.
- Source tests have been added under Gradle `check`; **not reported as executed** in a complete repository build because GitHub Actions jobs currently fail before starting any runner. Java 21 and NeoForge 1.21.1 full compilation, world-save roundtrip, multiplayer, and real gameplay still require validation.
- Original Dragonborn branch was diverged from `main` and must not be merged wholesale; more recent V19/V21 audio/electricity and V25.4 companion code remain outside this foundation.
- Test standalone via `./gradlew --no-daemon --no-configuration-cache auditDragonFoundationRecovery auditDragonBreathRecovery auditDragonWingRecovery`, then `clean build` when runner functionality returns.

## Artifact provenance and rollback

No source-built JAR has been verified. Reference external V25.4 Riverstone JAR SHA-256: `57dd2e2a1ea3c53b31f9ca330f9dff3f482b3cd7f81847620b9dbf2dbe59f82a`. Revert this PR to remove the new graph/physics classes, audits and read-only commands. Optional NBT fields can be safely ignored by old builds, but do not destroy their original save values during any future migration. When wiring real abilities later, remove the selection/purchase safety gates only together with proven runtime integration.
