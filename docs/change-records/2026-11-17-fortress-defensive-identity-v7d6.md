# V7D.6 — fortified keeps and defensive identity

Base V7D.5: 27e6781093d94fd7fabc947d73c33757081cdae7. Opt-in authored Ranger L2 Royal fort path only; main/live generation unchanged.

## Design
- Symmetrically pad the 89-block design by eight blocks, exporting a 105x105 footprint at (-52,0,-52). Original perimeter and plots stay at the same world coordinates. Gate entrances, towers and outward parapets have an unclipped construction envelope.
- Exterior merlon progression follows each wall's dominant axis rather than x+z, including negative-slope diagonals. Preserve the authored gate shoulders and actual canopy bearings.
- Fortified keep has three occupied floors at y0,6,12 and an accessible stone terrace at y18, with a continuous parapet, narrow glazed slits, roof supply barrel and upper armory. Low wings remain two-storey with gabled roofs. Main core no longer has a domestic gable. Stair starting positions inset from the core edge.
- Optional raised tower deck requires four independent masonry bearings, supported span within five Manhattan blocks, and all original routes. None of the raised trials passed in this suite; supported roofed or lower towers are retained instead. This is deliberate rejection, not a tested new tall masonry tower variant.
- Added final physical audit for unclipped footprint, outer parapets and merlon rhythm (except gate shoulder/canopy structural pillar), all four keep anchors and continuous terrace rim.

## Validation
Local Java 21 standalone suite seeds 1–61: 55 composition passes, 54 full-fort/defense passes (54 distinct signatures), 54 independent schematic readbacks, 378 bed pairs. Same additional seeds excluding 31: 53/60 vs V7D.5 52/60. 19,098 outer-edge cells (9,792 merlons, 8,990 crenels, 316 canopy bearings); 4,344 keep rim cells; 216 reachable keep levels. All 6 families. Seed 4: 367 outer-edge cells, 4 reachable levels, 80 rooftop rim cells. Rejected seeds 17/24/28/51 circulation, 29/53 packing, 50 enclosure. Legacy 32 meshes 2,440,821 assertions, seed31 SHA256 851bf342c70d5df863bc286f47abffa79cc874d919d2d126d6669f7618773579 unchanged. Audit mask cloned in final code; seed4 re-export byte-identical.
 
Limitations: only Woodland Ranger L2 authored full-fort program verified; no full NeoForge build, Minecraft runtime, NPC integration, or tall raised masonry lookout accepted. Additional stairwell fall protection, stronger keep variants, shared walls, galleries and ward subdivisions remain future work. No change to released/live generator or main branch.
