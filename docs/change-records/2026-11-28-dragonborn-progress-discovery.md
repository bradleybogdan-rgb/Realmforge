# 2026-11-28 — Dragonborn discovery persistence and progression safety

**Status:** Draft source recovery; standalone rules audit passed (100,019 assertions), and 19 source-contract predicates passed against exact fetched files. The Java source-audit class compiled but was not executed against a local repository tree. Full NeoForge build and in-world Dragonborn discovery remain unverified.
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

- Standalone Java 21 rules audit: **100,019 assertions passed**, including 50,000 discovery-key fuzz cases, 50,000 point-bound fuzz cases and fixed gate/boundary assertions. The local helper and rules-audit Git blob hashes match the exact fetched PR files.
- **19/19** source-contract predicates passed against exact fetched PR source. The source-audit Java class compiled, but it was not run against a locally materialized repository tree.
- Gradle was not run locally (no Gradle installation; container networking cannot resolve GitHub to clone the private repo). Hosted CI failed before runner steps. Full NeoForge build, save round-trip, player discovery events, Codex display and in-world progression remain unverified.

## Rollback

Revert this PR. Remove `DragonbornProgressRules.java`, its audit files and task wiring, and the additive fields/methods in `Progress.java`. Existing saves remain compatible; removing the feature does not delete the NBT keys or alter the old `unlocked` list.
