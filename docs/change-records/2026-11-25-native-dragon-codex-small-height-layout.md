# Dragonborn Codex small-height chapter layout — November 25, 2026

## Scope
Make all five read-only Codex chapter rows fit inside the screen's existing minimum panel height (220 px), so chapter five is not unreachable at GUI heights below the former 274 px threshold.

## Change
- Derive chapter row stride from the available list area and chapter count, clamped to a 22–34 px range.
- Use a two-pixel inset row height capped at the previous 28 px size, with compact title/impression baselines when the screen is short.
- Use the same adaptive row geometry for drawing, visible-row count and mouse selection; keyboard bounds follow that visible-row count.
- Extend the source-contract audit by one predicate.

## Validation
- Independent exact-fetched-source contract review and geometry simulation across screen heights 160–480 px (321 height cases): all five chapter rows fit and remain within the list area, with the same row-index mapping for selection.
- The committed Python audit and a full Gradle/NeoForge build are not run from a full checkout in this environment. Actual GUI rendering, minimum-resolution clipping and multiplayer are still unverified.

## Compatibility and rollback
Client-only layout change; no packet, protocol, world-save, NBT, registry or progression changes. Rollback is the screen/audit/record commit. No migration.
