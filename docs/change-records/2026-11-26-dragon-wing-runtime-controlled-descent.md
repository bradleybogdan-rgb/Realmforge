# 2026-11-26 — Controlled glide descent wired to the DragonWingPhysics helper

**Status:** Draft behavior integration; exact-source contract reviewed before commit. Full NeoForge compilation and in-world testing remain unverified.  
**Base main:** `98e7da42db2e3927da7cddbb7df87aa57e14ffb0`.  
**Scope:** Mode-1 controlled glide only; mode-2 vault and mode-3 crosswind legacy paths are retained.

## Source provenance

- `Dragonborn.java` original main blob: `bc63257f7613893ba0ad836691f1e6621293babb`; adds only an ephemeral `glideOpenTicks` counter to Activity.
- `DragonPowers.java` original main blob: `4c9fa93b10c960de586995351d3a3349729bc905`; mode-1 glide now calls the existing `DragonWingPhysics.advanceDeployed` and only resets `fallDistance` after the helper reports stabilized descent.
- `DragonWingPhysics.java` original main blob: `dee8e00bb56d384d5c59d48141b0cdf371e46e31`; unchanged.
- `Progress.java` original main blob: `2ab6fc7ae243d5a4cc8727a435b1e9e31b981f6f`; unchanged.
- Source-build workflow original blob: `3df47f37931b91bb56bad7672699387c36f84aa2`.

## Change

- Reset the ephemeral counter when the glide ability starts or its shift-cancel condition ends it.
- Unfurl the controlled glide across eight ticks, bounded at eight.
- Use the existing pure helper for mode 1; shift changes the helper from glide to controlled dive.
- Keep mode 2 (vault) and mode 3 (crosswind) on their existing branch, avoiding unrelated changes.
- Do not reset fall distance until the helper's controlled-descent result is stabilized.
- No persistent field, NBT, SavedData, packet, registry, protocol or progression changes.

## Validation and limits

- **PASS:** 14 exact-source pre-write predicates against fetched main content; verified replacement anchors were unique.
- **PASS:** Existing exact-source `DragonWingPhysics` audit reported 950 assertions in the prior recovery iteration; this run did not recompile the full helper/audit checkout.
- **Added:** Python source-contract audit with 14 predicates and synthetic self-test, wired before Gradle build.
- **NOT VERIFIED:** Python audit executed against a complete local checkout, Gradle task, Java/NeoForge compile, runtime behavior, dedicated server, real player descent/fall-damage, dimension-change, or multiplayer tests.
- CI remains blocked before runner steps (`steps:null`); this is not a compile verdict.

## Rollback

Revert the two production source changes, remove the source-contract audit and workflow step, and delete this record. No save cleanup or migration.
