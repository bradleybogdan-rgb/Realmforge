# Realmforge physical HYW siege overhead replay

This is the **real-entity** counterpart to the abstract Siege Lab cohort replay viewer.

## Run the headless physical test and view it

1. On draft branch `feat/siege-lab-exploratory-v1`, run
   `./gradlew runGameTestServer -PsiegeHywRuntime=true` with Java 21. This
   resolves the official HYW NeoForge 1.21.1 runtime only for the test run.
   It does not bundle the vendor jar in Realmforge.
2. `SiegeHywGameTests.native_hyw_cannon_breach_allows_real_warrior_to_cross`
   logs actual cannon/engineer/warrior positions and a 15×24 test fixture's
   wall block states every **two Minecraft ticks**. It records projectiles
   actually present in the server world and important crossing events.
3. The GameTest writes
   `<test-world>/realmforge-siege-replays/hyw-cannon-breach-*.json`,
   including a **failed** movement attempt when the test does not finish.
4. Render the standalone replay from the repository root:

   ```sh
   python tools/siege_lab/physical/render_trace.py \
     --out build/reports/siege-physical/physical_siege_replay.html
   ```

5. Open `build/reports/siege-physical/physical_siege_replay.html` in any
   modern browser. No server connection required. Controls: Play/Pause,
   scrub timeline, 0.5–8× speed, jump to the moment a wall opens, and jump to
   a soldier's recorded wall-plane crossing. Hover shows the column and
   whether its Y1–Y4 wall blocks remain.

GitHub Actions workflow `.github/workflows/siege-hyw-physical.yml`
automatically runs and uploads both this standalone HTML viewer and its
machine-readable physical trace JSON in the
**actual-hyw-physical-overhead-replay** artifact. Download the artifact from
the Actions run. A failed physical test can still have a useful viewer;
**a CI failure is not turned into a success by the renderer**.

## What the video-like replay actually shows

The canvas draws:

- A fixed 15×24 block overhead map of the **real stone-floored test fixture**.
- Each of 15 wall columns, based on the actual in-world blocks at heights
  Y1–Y4 (a clear two-high space is outlined in gold).
- Real HYW cannon, siege engineer, infantryman and sampled native HYW projectiles.
- Recorded infantry route and the actual far-side destination.
- Wall blocks removed, walkable two-high openings, individual unit coordinates,
  and events when a projectile appears, a gap forms, or a soldier crosses.
- A pass/fail outcome from the physical GameTest itself, not the strategic mock.

It is a **post-run interactive replay**, not live Minecraft video or a real-time
network-streaming viewer. Only positions that were measured appear. There are
no invented frames, pathfinding trajectories, troop cohorts, weapon impacts,
or artificially removed blocks.

## Known limits

- The **focused** cannon-to-gap regression deliberately uses one HYW cannon
  and one native HYW warrior so it can isolate an individual projectile/route.
  The **full 384×384 battlefield GameTest** models an artillery company as
  **four real cannons with four mounted siege engineers** and records all
  eight members under a verified Assault Artillery Company roster.
- The full battlefield is still an assault observation fixture; it is not
  proof of a registered NPC claim or a successful red-banner KOTH capture.
- A passage can become physically two-high and nevertheless fail infantry
  navigation; the replay preserves this diagnostic outcome.
- Only the controlled wall's state is shown; vertical structures and full
  3D block topology require additional observation layers.
- Full NPC siege authorization, multiple red flags, combat under resistance,
  multi-regiment crowding and terrain restoration are not validated by a
  successful overhead animation.
- `tools/siege_lab/viewer/replay_template.html` remains the separate
  **strategic/mock** viewer; do not mix its cohort JSON format with this real
  physical trace schema `realmforge.siege.physical.replay.v1`.

## Real regiment grouping and commander cost controls

- `SiegePhysicalTrace.registerRegiment` records **explicit** troop UUID membership for
  the full battlefield and battalion fixtures. The physical replay's Observed entities
  panel expands a verified regiment into its real troops, roles, types and positions.
  Older JSON traces remain compatible but show *unverified capture groups*.
- The deployed physical battlefield commander collects one shared sight report and
  selects NPC enemies. Regiments in the battlefield also share a **four-search-slices
  per server tick path budget** across active battlefields. This avoids one
  simultaneously advancing route planner for every regiment when many formations
  move together. Per-soldier A* is not used.
- Minecraft still resolves real entity collision, damage, HYW weapon operation,
  and short-range combat execution per soldier. Centralized commands do not turn
  the combat into virtual damage rolls.


## Watch the full four-cannon battlefield live in your own Minecraft client

Use a disposable creative test world, never an existing save: the test paints a
real 384x384 battlefield into nearby chunks, and will destroy/replace terrain.

1. On branch `feat/battlefield-command-roster-four-guns`, install Java 21.
2. From the source project in Windows PowerShell:
   ```powershell
   .\gradlew.bat runClient -PsiegeHywRuntime=true
   ```
   Gradle launches the **visible NeoForge 1.21.1 developer client** with the
   exact HYW integration jar. This is NOT the headless `runGameTestServer`.
3. Make a new creative world with cheats enabled, preferably superflat.
   Set `/gamemode spectator` and `/time set day` for viewing.
4. In the in-game chat, start `/test run` and use **Tab completion** to select:
   `siegefullbattlefieldgametests.physical_full_12_chunk_radius_fortified_hold`.
   The available command argument may be displayed with a namespace; accept
   the game-provided completion rather than typing an assumed namespace.
5. Fly over the spawned field. The full fixture creates 4 native HYW cannons,
   4 mounted engineers, 24 assault soldiers, 24 defenders, fortress walls,
   towers, a solid central keep and real native combat/projectiles. The test
   self-finishes after 1,500 ticks (75 in-game seconds); the fixture discards
   the test entities, then can be launched again with `/test run`.

IMPORTANT: The current 384x384 full-physical test is a controlled assault
**observation** (it has no registered claim KOTH or full red-flag progression).
The scenario's prior headless CI integration has had failures; this run path
makes it accessible to watch and debug, but cannot guarantee a successful
siege. Test performance can be expensive because it loads 576 real chunks.
