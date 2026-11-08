# Realmforge Siege Lab — exploratory simulator v0.1

A **reproducible, editable, headless** siege test environment for exploring red-banner KOTH, chunk-by-chunk breach, temporary siege engineering, mob placement, and failure cases.

**This is an initial model, not the production siege AI and not an actual Minecraft simulation.** It represents a troop group as a cohort, models collision at an 8-block navigation-cell resolution by default, ignores vertical collision, and uses simple combat/capture math. A production Java adapter and instrumented NeoForge server tests are the next gates. Do not draw conclusions about actual BannerPath soldier behavior or Minecraft server TPS from these results.

## Run

Requires Python 3.10+ and only the standard library.

```bash
python siege_lab.py --scenario scenarios/open_field.json --runs 50 --seed 42 --out reports/open
python siege_lab.py --scenario scenarios/wall_and_pit.json --runs 50 --seed 42 --out reports/walls
python fuzz.py --seeds 100 --start-seed 1000 --out reports/fuzz
python -m unittest discover -s tests -v
```

The `--seed` controls deterministic combat losses; successive runs use seed+i. The fuzz generator creates different maps, budgets, compositions, defenders, and wild mobs from each seed.

## Author any scenario

Create a JSON file with `claim_radius` (12 means 25×25 chunks), `cells_per_chunk` (2 means 8-block navigation cells), `attack_edge`, `max_ticks`, `capture_ticks`, `engineering_budget`, `siege_weapon_budget`, `terrain` shapes and `groups`. Tile coordinates are **navigation-cell** coordinates, not block or chunk coordinates. The center core is chunk `(radius,radius)`.

Example terrain definitions:

```json
{"type":"wall", "from":[10,10], "to":[40,10]}
{"type":"pit", "shape":"circle", "center":[23,31], "radius":4}
{"type":"lava", "shape":"perimeter", "from":[12,12], "to":[35,35]}
{"type":"trap", "at":[22,40]}
```

Valid tile types: `ground`, `wall`, `pit`, `lava`, `water`, `trap`, `rubble`, `unbreakable`. Later terrain items overwrite earlier ones, allowing cut-through gates and deliberate gaps.

Example groups:

```json
{"id":"attacker-1", "side":"attacker", "type":"knight", "count":80, "power":1.25, "at":[25,49]}
{"id":"wall-guard", "side":"defender", "type":"archer", "count":40, "power":0.9, "behavior":"hold", "at":[25,30]}
{"id":"wildlife", "side":"hostile", "type":"spider", "count":20, "power":0.7, "at":[35,33]}
```

`side` is attacker/defender/hostile/neutral. `behavior` can be hold or intercept; `mobility` can be ground, flying, or aquatic. `type` is an arbitrary label, allowing composition comparisons. The current mock only uses `power`, `count`, `side`, `mobility` and `behavior` mechanically; troop types are not yet differentiated by equipment, reach, speed, or attacks.

## Invariants and outputs

- Attackers may walk through any **reachable** enemy chunk, regardless of ownership. They must place a real mock red banner at a navigable cell before KOTH starts.
- Banner KOTH covers the surrounding **3×3 chunks** for troop influence, but success breaches **only the flagged chunk**.
- Flags must form a cardinally adjacent breach chain from the outer border to the center white banner. Diagonal adjacency is insufficient.
- Siege weapons can demolish walls in unbreached chunks. Engineering can alter walls, pits, lava, and water **only inside breached chunks**. `unbreakable` cannot be modified.
- Terrain changes are made to a private copy of the scenario and can be replayed. This does **not** prove Minecraft block-entity/chest restoration.

Each run writes `runs.csv`, `summary.json`, `events.jsonl`, and `replay.json`; fuzz runs additionally write `runs.json`, a summary and complete failing-seed replays in `failures/<seed>/`.

Metrics include outcome, capture count, excess breaches above shortest edge-to-center chain, casualty counts, siege demolitions, engineering operations, and path-search nodes expanded. Failure seeds are reproducible and must not be discarded when the AI changes.

## Roadmap and acceptance gates

1. **v0.1 model (this folder):** open field, walls, pits, lava, traps, units/mobs, flags, engineer actions, fuzzing, replay, regression tests.
2. **Shared Java planner:** isolate production commander decisions behind terrain, units and flags interfaces; have mock and actual NeoForge consume identical strategic decisions. Replace cohort mock with per-entity collision tests, verticality, line of sight and real troop behaviors.
3. **NeoForge headless test driver:** spawn structures and real regiments, instrument entity position/stuck events, enforce claim protections and restore inventories/chunks across crashes/restarts.
4. **Adaptive regression:** fixed benchmark seeds and random adversarial cases; compare baseline vs candidate on same scenarios, record regressions and performance on real JVM server.

Do **not** claim broad Minecraft siege reliability based solely on v0.1 mock victories.

## Watch a siege (interactive replay)

The standalone HTML viewer renders **actual abstract cohort positions** recorded on each tick, the one-chunk breaches, the 3×3-chunk KOTH area, flag placements, wall demolition and casualty events. It does not invent individual soldier movements.

```bash
python siege_lab.py --scenario scenarios/open_field.json --runs 1 --seed 42 --trace --out reports/visual_open
python siege_lab.py --scenario scenarios/wall_and_pit.json --runs 1 --seed 42 --trace --out reports/visual_walls
python render_replay.py reports/visual_open/replay.json reports/visual_walls/replay.json --out reports/siege_replay_viewer.html
```

Open `reports/siege_replay_viewer.html` in a desktop browser; it is self-contained, works offline, and includes controls for play/pause, playback speed, tick scrubbing, next/previous flag and next breach. Use **Load replay JSON** to inspect any other replay produced with `--trace`.

Tracing is **opt-in** to avoid large data files for hundreds of fuzz runs; if `--runs` is greater than one, only the first run records movement frames. The included GitHub Actions workflow produces traced open/wall example replays and packages a viewer in its report artifact.

**Current limitations:** troop entities are represented as abstract cohorts; the simulation is 2D, does not call BannerPath, and does not reproduce real Minecraft collisions or NPC animation. Use an instrumented NeoForge server for those validation gates.

## v0.2: arbitrary HYW and modded troop compositions (strategic proxy)

Each regiment may now contain mixed unit IDs rather than a single generic class. For such a group, replace the legacy group-level `count` with a `roster` of `{"unit":"namespace:entity_id","count":N}` entries, plus an optional `regiment_role`. Every distinct unit ID must have a matching `unit_profiles` entry with an explicitly chosen role and proxy attributes: `power`, `resilience`, `speed`, `capture`, `range_cells`, `siege_damage`, `anti_cavalry`, and `mobility`. There is no hardcoded list of allowed HYW troop IDs or regiment types; namespaced IDs are user-configurable. **These parameters are illustrative testing assumptions, not HYW combat stats or a validated list of HYW spawn IDs.**

The simulation now models mixed-roster capture strength and per-unit casualties, troop range and simple 2D wall occlusion, marching speed (the slowest component of a mixed company), cavalry vulnerability to anti-cavalry troops, and artillery/engineer *availability* for siege construction. For roster scenarios, `require_siege_team` defaults to true: infantry without artillery cannot simply spend a generic artillery budget. `require_engineer_team` optionally demands a living engineer to modify already-breached terrain. Artillery support is currently abstracted at army level, **not** a physically accurate projectile, line-of-fire or siege-engine-crew simulation.

Try the editable mixed-force example:

```bash
python tools/siege_lab/siege_lab.py --scenario tools/siege_lab/scenarios/hyw_mixed_assault.json --runs 50 --seed 42 --trace --out build/siege-lab/hyw-mixed
python tools/siege_lab/render_replay.py build/siege-lab/hyw-mixed/replay.json --out build/siege-lab/mixed_replay.html
```

The example includes mixed foot soldiers, pikes, shields, archers, cavalry, a springald battery and engineers, enemy defending troops and hostile mobs, each with configurable numbers and placements. `summary.json` includes initial force compositions and average casualties by unit, and replays include remaining per-unit rosters. Scenario authors can substitute any namespaced HYW or other mob IDs with explicitly supplied proxy profiles. Actual physical test spawning must validate those IDs against the installed HYW mod.

## Physical observation in NeoForge

A separately gated, OP-only `/siegeprobe` tool now records real mob movement and before/after block changes in an actual NeoForge world. See `docs/testing/SIEGE_LAB_PHYSICAL_PROTOCOL_2026-11-07.md`. It is **not yet an automated physical siege runner** and does not prove actual HYW artillery caused demolition or that block restoration succeeds. A successful mod compile is only the first gate; actual HYW/NeoForge movement, artillery and KOTH scenarios still must run.
