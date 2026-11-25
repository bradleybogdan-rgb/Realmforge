# 2026-11-25 — Dragonborn Codex visible-row selection bounds

**Scope:** Client-only correction on the draft native multiplayer Codex branch `recovery/native-dragon-codex-multiplayer-2026-11-24`.

## Change
- Mouse selection now requires the chapter row to be within the screen's content-bottom boundary and fully drawn (the same `row + 30 <= bottom` rule used by rendering).
- This prevents the fifth chapter from being selectable through a click region below the visible list/footer on the minimum-height screen.

## Regression audit
- Added a 29th source-contract predicate requiring the mouse-selection bound and fully-visible-row condition.
- Updated the audit's self-test predicate count to 29.

## Exact-source geometry simulation
Executed against the formulas and patch anchors in the fetched branch source for screen heights 220, 240, 260, 280, 320 and 480 pixels:
- PASS: At 220/240/260 px, row 5 is not drawn and the new hitbox rejects it; the old hitbox accepted it.
- PASS: At 280/320/480 px, row 5 is fully drawn and remains selectable.
- The simulation is a geometry regression, not a Minecraft GUI render test.

## Compatibility and limitations
No progression state, save/NBT, registry, payload codec, network version or gameplay behavior changes. NeoForge compilation, actual screen rendering, resize behavior and multiplayer tests remain unverified because hosted Actions jobs are runnerless and a local Gradle checkout/executable is unavailable.

## Rollback
Revert this screen selection change, remove the added audit predicate/count update, and delete this change record. No migration required.
