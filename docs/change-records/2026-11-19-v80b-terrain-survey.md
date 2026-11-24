# V8.0b — Read-only natural terrain survey pilot

## Intent / requested behavior
Connect natural terrain survey to offline adaptation; retain kingdom strategic site selection.

## Before and after
Adds RFT1 footprint and RFT2 footprint-plus-24-block-halo survey with biome and depth checks, existing loaded chunks only; offline planning rejects unsuitable ground and proposes gradual support and grading. No automatic excavation or construction.

## Files and systems touched
ArchitectureTerrainSurvey, ArchitectureRegionSurvey, terrain lab dimension, shared reader and claim guard, terrain docs. No strategy, production construction, Ledger or packets changed.

## Save and network compatibility
No existing saved schema or packet changes. New experimental lab dimension and CSV exports; disposable worlds only. Two-pass sample is not atomic clearance authorization.

## Tests and results
Four synthetic RFT1 pilots and 14 malformed rejects; six V8.0b.2 synthetic blending cases passed, ten unsuitable environments rejected. Full NeoForge and live survey/placement remain unverified.

## Artifact provenance
External cumulative generator packages and terrain evidence; Java survey sources committed, no compiled JAR. External generator transfer not complete.

## Rollback / removal
Revert lab sources/resources if needed; do not remove dimensions from saves in use. Do not merge runtime changes before build and live tests pass.

## Original change note (preserved)
Intent: progress from the void fixture lab to sampled terrain planning without editing the natural test world or changing claims, NPC/player construction, packets, Ledger, or main.

New opt-in dimension bannerclaim:architecture_terrain_lab uses the vanilla overworld noise generator. Permission 4 and -Drealmforge.architectureLab=true required. Use a disposable world, copy existing RFH1 fixtures to <world>/realmforge-architecture-lab, explicitly load the chosen footprint chunks, and run /execute in bannerclaim:architecture_terrain_lab run realmforgeterrainlab sample <fixture-id> <anchor-x> <anchor-z>. Status and cancel are under /realmforgeterrainlab. Survey command inspects WORLD_SURFACE top and 7 blocks below, only loaded chunks, 128 columns per tick, twice; changes observed between passes abort. It exports RFT1 CSV with fixture digest, dimension, coordinates, top block and unsafe flags. It checks claims in this dimension and world border. No terrain writes or chunk tickets. The two-pass sample is NOT an atomic world snapshot or clearance authorization; deeper caves, adjacent slopes, entities, protected surfaces, unknown mod behavior and natural-world placement remain unchecked. Conservative whitelist rejects vegetation, liquids and other unfamiliar material; reroute rather than clear.

Offline companion planner and regression evidence delivered externally in V8.0b package; needs cumulative V7G.20 + V8.0a catalogue generator. Four synthetic RFT1 samples (one per tier) passed audited contour regeneration. Four output files from one repeated chain match exactly. Fourteen malformed survey tests rejected. Geometry audit only; no actual Minecraft sampling/placement exercised. No compiled JAR. CI run 44513195204 failed, job 135522383026 logs unavailable (404). Local NeoForge repository DNS also unavailable. Do not merge PR #90 until a complete build and live disposable-world tests succeed. No automatic terrain excavation, construction, or production integration. Rollback: revert the new source/resource files on the experimental branch; never remove the new dimension from any existing save in use.
