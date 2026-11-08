# Realmforge Siege Lab — Physical Navigation Baseline (2026-11-07)

**Branch:** `feat/siege-lab-exploratory-v1` (experimental draft PR #22)  
**Production siege changes:** None in this test set.  
**Runtime:** Java 21, Minecraft 1.21.1, NeoForge GameTestServer, Realmforge's actual BannerAI controller and BannerPath route logic.

## Verified real-server results

**Run [42432002685](https://github.com/bradleybogdan-rgb/Realmforge/actions/runs/42432002685): all four required GameTests passed.** The headless server compiled, loaded the fixture, physically spawned Vindicator mobs, ticked the production movement controller, and exited successfully.

| Test | Verified outcome |
|---|---|
| `vanilla_navigator_crosses_wall_gap` | Real Minecraft vanilla control mob traversed the 2-wide wall opening |
| `bannerai_infantry_crosses_wall_gap` | Real mob commanded by BannerAI physically crossed the wall plane and reached its goal |
| `bannerai_replans_after_wall_gap_opens` | Mob got an initial movement order, fixture removed the obstruction at tick 100, mob crossed and reached target |
| `four_soldiers_cross_narrow_gap` | Four mobs registered to one BannerAI regiment; at least three individually crossed the 2-wide opening **and** arrived beyond it |

The test fixture is a disposable 15×24 stone platform and 3-high cross-wall with a 2-block center opening. The dynamic-opening test uses **scripted GameTest block removal** as an isolated route-replanning check, **not** a real siege weapon. It does not validate player claim permissions, red flag deployment, capture meters, artillery fire, or terrain restoration.

## Why the first runs failed

- Run [42431346535](https://github.com/bradleybogdan-rgb/Realmforge/actions/runs/42431346535) failed to load a malformed NBT structure. The binary fixture was byte-corrected.
- Run [42431440110](https://github.com/bradleybogdan-rgb/Realmforge/actions/runs/42431440110) then loaded successfully but both tests failed navigation.
- Run [42431628893](https://github.com/bradleybogdan-rgb/Realmforge/actions/runs/42431628893) added a vanilla control; it died in the fixture, while two BannerAI mobs made almost no forward movement. The failure was attributable to unreliable fixture ground; these observations did not prove a BannerPath bug.
- Run [42431792603](https://github.com/bradleybogdan-rgb/Realmforge/actions/runs/42431792603) set up a real block floor and clear headroom with assertions; all three single-mob tests passed.
- Run [42432002685](https://github.com/bradleybogdan-rgb/Realmforge/actions/runs/42432002685) added the shared four-mob formation and passed all four tests.

## Strategic matrix (separate from real-server trials)

The paired-seed `matrix.py` benchmark supports arbitrary HYW-style and modded unit IDs with explicitly user-authored proxy characteristics, all placements, force sizes, terrain shapes and budgets. Eight initial scenarios all produced attacker victories, so we extended the matrix with unusually strong forward defenders, no artillery against sealed walls, and unbreakable barriers. These new failure scenarios expose army elimination and unreachable-frontier problems without conflating combat balance with pathfinding bugs.

## Next gates — not yet verified

1. Real HYW mod and actual HYW infantry/cavalry/artillery units instantiated on a NeoForge test server; the existing real mob GameTests use vanilla Vindicators as controlled stand-ins.
2. True HYW cannon/trebuchet impact: projectile is spawned/fired, target block changes are attributed to its firing, damage permissions obey the siege state.
3. Multi-regiment physical battles with dozens or hundreds of individual soldiers and congestion, 3D ramps/pits/lava, mob behavior, and TPS/profiler metrics.
4. Real red-banner flag placement at a legal frontier chunk, 3×3 KOTH, one-chunk breach, AI engineering in previously breached chunks.
5. Persistent full terrain restoration across block entities/inventories/server restarts (not merely snapshot comparison).

Use this as a **physical navigation baseline**, not as evidence of a complete NPC siege. Do not merge the draft into production until acceptance gates are met.
