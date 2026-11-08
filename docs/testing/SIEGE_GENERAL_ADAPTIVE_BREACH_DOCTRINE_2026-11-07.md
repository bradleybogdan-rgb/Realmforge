# Siege General doctrine: adaptive breaches

**Decision:** Adaptive breaches selected November 7, 2026. This is the intended NPC kingdom siege doctrine, not evidence that the complete autonomous controller is implemented.

## General state machine

1. **RECON:** Identify KOTH flag, existing passable approach, protected claims, line-of-sight, defender artillery and threats. Do not fire at a wall if a safe traversable path already exists.
2. **STAGE:** Position block-damaging batteries with mounted engineers, anti-personnel artillery, ranged support, screening infantry and reserves. Hold the main assault away from the wall and outside known effective defender projectile ranges where terrain permits; do not assume perfect knowledge of unknown range.
3. **SUPPRESS / BREACH_PRIMARY:** Select a contiguous corridor to the objective and a ground-level target that will clear feet and headroom for the assigned troop types. Focus compatible cannons on this target; keep HYW native destruction mode enabled on NPC-owned eligible artillery. Anti-personnel batteries (e.g. Nest of Bees) engage troops, not walls. Counterbattery threats can temporarily preempt demolition.
4. **VALIDATE:** Inspect *actual* block states, clearance and navigability. Do not accept a high-altitude hole, a single block missing, a blocked drop, or a route that ends short of KOTH. Validate representative entity dimensions and a BannerPath route across the opening.
5. **ADAPT:** If bombardment makes insufficient progress, adjust elevation/aim and widen the same opening first. After bounded failures, blocked paths, heavy defender concentration or unacceptable losses, re-evaluate a **secondary** breach. Keep one principal assault route to minimize CPU and coordination overhead. Never infinitely retarget the same obstructed cell.
6. **ASSAULT:** Cease or redirect demolition fire away from the friendly crossing lane, *without turning off native siege destruction mode*. Send a limited vanguard, observe individual crossing, then dispatch successive waves as congestion clears. Screen artillery and ranged troops throughout.
7. **REASSESS:** If the breach is closed, units stall, or defenders counterattack, stop sending waves; widen/reopen, change approach, reinforce or retreat. Continue until troops can actually reach and contest the flag's KOTH area. Wall destruction alone is not victory.

## Invariants and operational safety

- No infantry mass-charge into an intact wall; protect the siege line and ranged units.
- Any secondary breach is justified by a measurable obstruction or tactical threat, not random parallel bombardment.
- Keep separate artillery capabilities for anti-personnel and infrastructure damage. Enabling destruction mode never grants unauthorized claim editing.
- Preserve red-banner frontier rules and KOTH radius; a 3×3 capture radius is not a 3×3 chunk edit permission.
- Recompute expensive fortress-wide plans on a bounded strategic cadence or material terrain change, not every entity tick. Keep troop-local movement asynchronous where existing BannerPath supports it.
- Persist or explicitly recover the active siege plan on chunk unload/server restart, and honor rollback/restoration requirements.

## Required physical tests and 2D replay annotations

1. High wall hole with intact lower blocks **must not** trigger assault.
2. Valid two-high ground-level opening with route to flag **must** release a small vanguard; record individual crossing and destination arrival.
3. A narrow opening with several regiments **must** throttle waves and detect congestion.
4. Missed/blocked shots must trigger aim correction, then secondary breach selection after a bounded failure threshold.
5. Defender artillery threatening the battery must trigger counterbattery or withdrawal, while main infantry remains staged.
6. Anti-personnel artillery must target troops and must not count as a block-demolition resource.
7. Live overhead replay should expose general phase, selected primary/secondary targets, artillery shots, actual wall-state changes, staging, unit positions, verified routes, and the reason for each adaptation.

**Implementation status:** Doctrine specified; prior isolated HYW cannon and infantry physical GameTests have shown both successful passage and a later repeat failure. This document does not claim the adaptive general or its acceptance tests have passed.
