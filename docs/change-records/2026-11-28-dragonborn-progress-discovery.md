# 2026-11-28 — Dragonborn discovery persistence and progression safety

**Status:** Draft source recovery; pure-Java rules audit and source-contract audit are pending local execution in this run. Full NeoForge build and in-world Dragonborn discovery remain unverified.
**Baseline:** main `43372f93af8ae8a771da5d0c5d47defe6c91d65e`.
**Provenance:** Additive `Progress` data and safety gates adapted from preserved PR #53 head `c0dc7e0a8322066c1bde98afe7744c63d7c791c1`. The current-main `DragonbornGraph` is byte-identical to that branch; no older Graph, ClassCatalog, Vampire, Lich or Lycan source was transplanted.

## Change

- Adds bounded, optional `dragonDiscoveries` persistence (64 keys; each stored key at most 64 UTF-16 units), preserving unknown future IDs for later recovery builds.
- Adds the optional `lastDragonBreathTick` field with a safe absent-key sentinel.
- Adds a server-side `discoverDragon` data method: only the Dragonborn primary, known clue IDs and undiscovered keys can award one point; the points cap is 100,000.
- Adds explicit generic skill-purchase and archetype-selection gates for Dragonborn until its authored runtime is integrated.
- Adds a dependency-free Java audit and source-contract audit.

## Save and network compatibility

Both new NBT keys are optional inside the existing `ascendancy_data` compound. Old saves default to an empty discovery set and the cooldown sentinel. No registry, entity, packet, protocol, world-level SavedData or migration changes. The existing `unlocked` and Vampire/Lich/Lycan progression are untouched. Discovery award hooks are not activated by this increment.

## Tests and results

- Standalone Java 21 deterministic rules audit: 50,000 discovery-key fuzz cases and 50,000 point-bound fuzz cases plus fixed gate/boundary assertions.
- Static source audit verifies `Progress` load/save integration, limits, point reward and gate wiring.
- Full Gradle/NeoForge build, save round-trip, player discovery events, Codex display and in-world progression remain unverified; hosted CI runner allocation is a known infrastructure blocker.

## Rollback

Revert this PR. Remove `DragonbornProgressRules.java`, its audit files and task wiring, and the additive fields/methods in `Progress.java`. Existing saves remain compatible; removing the feature does not delete the NBT keys or alter the old `unlocked` list.
