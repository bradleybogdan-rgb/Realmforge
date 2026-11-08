# Realmforge physical siege verification — experimental probe
**Date:** 2026-11-07. **Status:** observational instrumentation, not a completed automated Minecraft siege test.

## Runtime and purpose

Real server tests must use Java 21, NeoForge 1.21.1, an instrumented Realmforge build and the compatible Hundred Years' War mod (with its actual native siege-weapon entities). A 3D world with blocks and mobs is necessary to establish whether infantry really pass a gap, whether HYW guns actually modify blocks, and whether an edited path becomes navigable.

The OP-only `/siegeprobe` utility **samples real Minecraft Mob coordinates**, types, health and distance to a goal every five server ticks, together with a before/after 17×17×17 block-state snapshot. It never teleports troops, loads chunks, edits blocks, grants capture permissions, spawns artillery, or changes the live siege AI.

### Run an observational trial in a disposable world

1. Back up the test world. Stand at the breach or route-obstacle location and run `/siegeprobe start 64 180` to begin a three-minute observation within 64 blocks.
2. Run `/siegeprobe goal X Y Z` specifying a location on the *far side* of the obstacle.
3. Use existing `/regimentlab spawn infantry`, `/regimentlab spawn cavalry` or `/regimentlab spawn artillery` commands, or arrange a real NPC/kingdom siege, and issue an actual regiment order.
4. Let the real soldiers move/attack and siege engines fire. Use `/siegeprobe status` or finish with `/siegeprobe stop`.
5. Inspect the generated report in the world folder under `realmforge-siege-probes/`. It contains the real 3D positions, entity IDs, sampled health, observed no-progress intervals, blocks changed and the goal.

### Required physical test matrix

| Situation | Evidence required |
|---|---|
| Flat approach | Real soldiers cross the target point without stuck loops |
| Two-block-wide gap | Individual UUIDs successfully traverse the gap, congestion measured |
| Sealed stone wall | Actual HYW siege engine shot coincides with blocks destroyed; not merely scripted clearing |
| Opened wall | Actual units cross the previous obstacle plane, not simply reach an abstract virtual goal |
| Pit, lava or raised ramp | Physical crossing built if permitted and actually navigated |
| Defended KOTH | Correct 3×3 control region and a single breached chunk after flag victory |
| Flying/underground base | Surface control works with vertical troop positions, no impossible path orders |
| Restoration | Block states, block entities and chest inventories restored after siege and server restart |

### Interpretation safeguards

- A changed block **does not prove a siege engine caused the change** unless the experiment isolates projectiles, forbids player edits and records the actual firing/impact event.
- A mob making no progress **does not prove pathfinding is broken**; a hold order, ranged engagement or intentional defense may explain it. The next instrumentation pass should collect BannerAI movement orders and HYW navigator state.
- This probe does **not** yet run full automated headless sieges, generate custom bases, attribute projectile damage, or verify restored inventory/NBT.
- Physical reliability is **not established** until a dedicated NeoForge + HYW server has actually run these scenarios and produced the observations above.

The strategic Siege Lab remains an **abstract** model using scenario-authored troop stats. The physical probe is a first step toward real server acceptance tests, not a substitute for them.
