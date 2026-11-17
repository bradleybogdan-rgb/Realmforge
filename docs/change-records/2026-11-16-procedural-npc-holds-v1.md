# NPC procedural cultural holds V1

- Baseline: v25.4 main plus Architect's Table draft PR #64 (user reports in-game success).
- Scope: all eight existing NPC cultural suites, all four physical tiers.
- Status: experimental source branch; full Gradle and live Minecraft tests pending.

## Behavior

NPC new construction and physical tier changes choose a deterministic versioned ID `<baseline>_proc1_<seed>` from dimension, coordinates and target culture/tier. Repeated reconciliation, repair, removal, staged cancellation and restarts use that exact ID. Existing same-tier plain IDs are retained; culture replacement and tier changes use the new target suite. NPC construction completion carries forward the staged ID. Upgrading claim sizes within one physical tier does not reroll the design. No economy, diplomacy, claim-size, garrison-capacity or player-architect changes.

The native generator rotates square templates with centered cores (including directional block states and heraldic flag markers), adds seeded cultural masonry crest/merlon/finial shapes within exposed masonry columns, and applies matching facade trim bands. Off-center Rohan L1 retains its orientation. Gate/room openings, floor plans, bounds, vertical limits, core and flag columns remain intact. New physical blocks are constrained to empty baseline cells atop masonry. Existing templates remain the source of truth, and legacy IDs still load unchanged. Variant cache is bounded; eviction regenerates from the same seed; garrison sampling uses the actual regenerated grid. Failed placement restoration skips untouched sparse void cells.

This is deliberately a first structural variation pass, not a new freeform castle layout planner. The packaged v25.4 cultural NBTs are preserved byte-for-byte; originals outside the active footprint are not automatically imported. Does not require RPG Prefab Houses for NPC holds. V1 rules must remain available exactly as implemented for existing saves; introduce a separate version for future changes.

## Validation and rollback

Inspect source diff, run standalone `auditHoldVariation`, then `gradlew build` and test fresh NPC founding/upgrade L1 through L4 for multiple cultures. Verify gates, marker position, banner recolor, physical spawn, construction cancellation, deletion, restart and older saves. No in-game claims changed by this source commit. Reverting after worlds have saved procedural IDs requires a matching world backup or preserving the v1 decoder in the rollback; never open saved procedural worlds with a build that cannot resolve those IDs.

## Executed checks

- Java 21 standalone policy audit: 1,009 assertions passed. Both local Java files matched the committed Git blob hashes. This tests deterministic identity, legacy pinning, rotation bijections, and crest choice diversity, not Minecraft runtime behavior.
- Inspected the 32 bundled NBT files from the v25.4 test JAR, including dimensions, palette entries, marker coordinates and exposed masonry crest eligibility. No replacement of these NBTs was performed.
