# Dragonborn gripping landing-safety gate — 2026-11-21

Base: recovery/dragonwing-input-guards-2026-11-21 (PR #92), stacked on PR #89, itself based on main 179cca93460b302b3c3c75209fa947dcc1fb7e8f. Historical physics source: feature/dragonborn-wyrmheart-v01. No binary patching.

## Scope and exact files
- src/main/java/com/bannerclaim/ascendancy/ability/DragonWingPhysics.java
- src/audit/java/com/bannerclaim/DragonWingPhysicsAudit.java
- docs/DRAGONWING_GRIP_LANDING_GATE_2026-11-21.md

The timed advanceDeployed() path previously returned the ideal GRIPPING result immediately, allowing stabilized=true with zero deployment ticks and a fresh -0.7 fall. Grip now retains its historical immediate braking motion but grants stabilization only after at least eight deployment ticks and when the *incoming* descent was already >= -0.22. Four focused audit assertions cover zero ticks, eight ticks with a fast fall, eight ticks with controlled descent and seven ticks with controlled descent.

## Validation and limitations
Source/audit changes require exact-source Java 21 compilation, audit execution, full NeoForge build, and in-world landing tests before merge. Historical 935-assertion report and PR #92's five new assertions are not evidence that these new assertions ran. The direct advance() API still models idealized gripping and reports stabilization; runtime must use advanceDeployed() for landing safety. This gate is a conservative fix, not proof of full Dragonborn v25.4 physics parity. No runtime hook or packet wiring is introduced.

## Compatibility, provenance, rollback
No changes to save schemas, network packets, registries, existing feudal, Vampire/Lich/Lycan, or other gameplay classes. Revert this branch's three commits in reverse order to restore PR #92 behavior; no save migration. Keep draft until exact-source tests and live validation. Do not double-merge stacked PRs.
