# Realmforge Siege Lab — First Seeded Baseline (2026-11-07)

**Status:** exploratory Python cohort model only; not the production NeoForge siege AI or BannerPath.

## Reproducible benchmark
- Claim: radius 12, 25×25 chunks, 2 abstract navigation cells per chunk (8 blocks per cell).
- Fuzz seeds: 100 through 129 inclusive (30 scenes); exactly the same scene and combat seed before/after.
- Baseline commander target score: route_cost + 3 × (Manhattan chunk distance to core).
- Revised commander target score: route_cost + 10 × (Manhattan chunk distance to core).
- No physics, vertical navigation, per-entity collisions, inventories or full siege engineering simulation in this model.

| Metric | Baseline | Revised |
|---|---:|---:|
| Attacker victories | 24/30 | 24/30 |
| Defender victories | 4/30 | 4/30 |
| Timeouts | 2/30 | 2/30 |
| Mean chunk captures | 37.3 | 26.37 |
| Mean path-search nodes | 178,401 | 127,194.73 |

**Interpretation:** about 29% fewer captures and 29% fewer path-search expansions at unchanged win count in these 30 seeded mock scenarios. These improvements are not proof of better Minecraft TPS.

### Obstacle baseline
Wall-and-pit scenario, five seeds (42..46): 5/5 attackers victorious; revised commander averaged 27 chunk captures, 251 mock ticks, 136,868 path-search nodes. Earlier planner averaged 52 chunk captures in the same scenario.

## Replayable cases
- Timeouts: seeds **104** and **125**, both captured 103 chunks before timing out with the initial planner. A more goal-directed planner reduced broader overhead but did not yet resolve these two timeouts.
- Defending forces eliminated attackers: **111**, **113**, **117**, **128**. These are not necessarily AI defects; compare force balance, combat model and casualty events.
- All unsuccessful runs save full scenario inputs and an event replay under the fuzz failure directory.

## Next required experiments
1. Separate legitimate military defeat from commander or pathfinding deadlock; add a direct stuck/no-progress classifier.
2. Create hard cases for wall battlements, traps, lava moats, underground/floating keeps and intentionally unreachable chunks.
3. Move the commander into a shared Java module used by both the mock and the actual Realmforge runtime.
4. Add real NeoForge GameTests with physicalized soldiers, collisions, block editing, terrain restoration, ownership and chunk loading.
5. Fix the AI's inefficient zigzag/sidetrack behavior without removing the deliberate one-chunk-at-a-time siege progression.

Never generalize mock results to production battles without real-server validation.
