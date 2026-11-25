# 2026-11-25 — Dragonborn Codex keyboard navigation and resize bounds

**Scope:** Client-only correction on the draft native multiplayer Codex branch `recovery/native-dragon-codex-multiplayer-2026-11-24`.

## Change
- The visible chapter count is derived from the same `top + row * 34 + 30 <= bottom` full-row geometry as the renderer.
- The screen clamps its current selection to visible chapters whenever bounds are recomputed, including render, mouse and keyboard handling.
- Right-arrow navigation now stops at the last fully visible chapter rather than selecting an offscreen plate on short screens.
- This also clamps a snapshot's initially selected chapter when the Codex opens in a short window.

## Regression audit
- Added three source-contract predicates (32 total) for right-arrow bounds, resize/current-selection clamping, and the visible-row geometry predicate.
- Added a standalone geometry simulation for heights 160, 180, 200, 220, 240, 260, 280, 320 and 480 px. It exercises all five possible initial snapshot selections and the right-arrow boundary.

## Compatibility and limitations
Client-only UI selection. No progression state, save/NBT, registry, payload codec, network version or gameplay behavior changes. The source-contract script has not been run from a Realmforge checkout, and the simulation is not an actual NeoForge screen/render test. Full NeoForge compilation and multiplayer tests remain unverified.

## Rollback
Revert the visible-chapter clamp and keyboard boundary, remove the three audit predicates and this change record. No migration required.
