# 2026-11-29 — Dragonborn discovery persistence, clean current-main port

**Status:** Draft recovery; no merge.  
**Baseline:** main `6ea5e07ca70f8e39ea532861b239ce0f7f493968`.  
**Branch:** `recovery/dragonborn-progress-discovery-current-main-2026-11-29-r2`.  
**Preserved source:** PR #135, based on `43372f93af8ae8a771da5d0c5d47defe6c91d65e`, whose branch is 18 commits behind current main. This is a clean current-main port, not a merge of that stale branch.

## Scope

- Add optional `dragonDiscoveries` and `lastDragonBreathTick` fields inside the existing `ascendancy_data` compound.
- Bound discovery storage to 64 keys and 64 UTF-16 units per stored key; preserve unknown future IDs within those limits.
- Gate the award method to Dragonborn, known clue IDs and duplicates, with points capped at 100,000.
- Keep generic Dragonborn skill purchases and unfinished archetype selection gated.
- Add the pure Java bounds audit and source-contract audit to Gradle `check`.

## Provenance

- Rules and audit source reproduced from PR #135 exact blobs: `69a14e68811e32649b09083b5fda1e0e53d73e0f`, `e84d55ae62ba5f5c297fc6a9374ead695ec5fb96`, and `738e7a299a07dd697f8f58cf81d725396068c37c`.
- The current `Progress.java` was fetched from current main blob `2ab6fc7ae243d5a4cc8727a435b1e9e31b981f6f` and patched with anchored additions only. The current Dragonborn graph remains unchanged.

## Compatibility / limitations

Both new NBT keys are optional. Old saves default to an empty discovery set and cooldown sentinel. No registry, entity, packet, protocol, world-level SavedData or migration. Existing Vampire/Lich/Lycanthrope progression and `unlocked` data are untouched. Discovery award hooks remain unactivated. `discoverDragon` is a data-layer helper, not a server-side guard; future event wiring must call it only from authoritative server hooks.

## Validation

- The preserved rules audit source reports 100,019 Java 21 assertions on the original clean recovery branch.
- The current-main port is wired for `check`, but hosted CI and a complete NeoForge compile/save round-trip remain unverified due pre-runner GitHub Actions failure. Do not merge this port or claim runtime/save validation until the build and world tests are available.

## Rollback

Revert this branch/PR. Remove the rules helper and audit files/tasks/record, then remove the additive fields, load/save blocks, `discoverDragon` and gates from `Progress.java`. The optional NBT keys do not require migration.
