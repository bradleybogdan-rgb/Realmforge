# Bat Form revision: Slam / Swarm / Veil
**Date:** 2026-11-11
**Branch:** `feature/vampire-core-polish-pass1-2026-11-11`

This supersedes the *Night Dive / Echo Locator / Decoy Flock* behavior and descriptions in
`VAMPIRE_PREDATION_SHADOW_MODIFIERS_2026-11-11.md`. The old IDs remain for save
compatibility. There are **no new skill nodes** or changes to unrelated Vampire abilities.

## Modifier mapping (legacy node IDs retained)
| Node ID | New name | Action |
| --- | --- | --- |
| `mod_bat_form__night_dive` | Slam | Bat Form flight + hold Sneak to boost into high-inertia momentum |
| `mod_bat_form__echo_locator` | Swarm | Summon loyal autonomous bat flocks instead of transforming |
| `mod_bat_form__decoy_flock` | Veil | Cast a fixed-area 32x32-block vortex instead of transforming |

These remain mutually exclusive modifiers on the existing `bat_form` skill.

## Slam
- W/A/S/D/Jump permit ordinary Bat Form flight until the vampire holds Sneak in the air. The boost starts at 0.83 blocks/tick and accelerates to a bounded 2.08, with gradual, inertia-heavy turning in the camera's 3D direction (no forced downward pull).
- The boost runs **3 seconds +1 second per Duration tertiary rank** (max 7 seconds), with an increasing cap of 28 red speed streaks per emission. Letting go reduces acceleration, but does not magically pivot the player.
- Fly through a validated hostile mob at or below approximately humanoid size (1.2 wide, 2.25 tall, <=60 maximum health) to capture it. Up to 3 enemies can be held; their AI and gravity are temporarily suspended while they fly beside the vampire. The first captive reduces top movement speed to 30%; additional captures to 20% then 12%, so hauling prey far is difficult. Friendly troops, pets, bosses, players, and unvalidated targets are excluded.
- Slam into **terrain** or a **too-large enemy** (or a fourth prospective pickup) to detonate. The server transfers actual motion speed into an outward shockwave, includes each captured enemy in its own radial launch direction, spawns ground-specific block particles, a strong sound pair and an animated 20-bat impact scatter. World blocks do **not** break.
- Timeout, death, logout, dimension transfer and normal recast all restore captured mobs' original AI/gravity without detonation. Persistent captive tags also allow recovery after a crash.

## Swarm
- Cast Bat Form with **Swarm** selected to summon **one tame-like virtual flock**, +1 flock per **Reach** tertiary rank (1–5). The flock does not change the player's movement, nor spawn independent bat AI entities. Each flock comprises 12 painted, animated sprites around a shared, server-authoritative center.
- Uncommanded flocks orbit the player, independently navigate toward hostile threats, envelop and deal small recurring bites (0.5 health damage) while healing the caster on successful hits (0.45 health). Several flocks attacking one victim lift and carry it increasingly upward and away.
- Holding **Sneak** places all flocks in a defensive side-by-side wall **2 blocks in front of the player's gaze**. They maintain this formation and push hostile creatures away on contact. Releasing Sneak returns to tame-like following/attack behavior.
- Server-controlled group steering includes capped flight speed, simple obstruction avoidance, and smooth client interpolation. Each flock uses only 12 animated quads, not 12 independent entities.
- Recast to dismiss; counts are stored in the player's persistent data and recover after reconnect and player cloning. The individual cosmetic bats cannot be attacked as vanilla tame entities; the magical flocks behave as loyal server-authoritative summons.

## Veil
- Cast Bat Form with **Veil** selected to create an anchored **32x32-block** vortex filled with 72 animated bat sprites, red/gray cloud turbulence and Minecraft gust particles.
- Duration **30 seconds +10 seconds per Duration tertiary rank**, up to 70 seconds.
- Every 5 ticks, non-allied eligible creatures within the square and a +/-10-block height range receive a stronger random-direction impulse (horizontal 0.48–0.72 with upward lift). The expensive entity scan now runs four times per second instead of twenty. Blindness and Slowness II refresh every 20 ticks for continuous coverage.
- Excludes players and all tame creatures to honor the current no-PvP and pet-protection policy; hostile/neutral untamed creatures can be affected.
- Veil's area is anchored at the cast location. Its visuals use heartbeat packets; sounds are spatialized to the vortex center.

## Visual/audio choices
- Reuses the existing transparent 4-frame `vampire_bat_swarm.png` with untinted RGB (preserving the painted charcoal, crimson wings and eyes).
- Slam visually stretches the flock behind the player's velocity and emits increasing numbers of speed streaks. Swarm has separate orbit, attack envelope and defensive wall animations, and Veil opens into a spiraling 72-bat vortex.
- Layered spatial vanilla audio: Bat Takeoff, Phantom Flap, Illusioner cast harmonics, Bat Ambient, and the pitched explosive impact. No external audio dependency or new custom OGG is required.
- Client is cosmetic: all targets, damage, knockback, catches, healing, statuses and durations come from the logical server.

## Validation
- `auditVampireMovementModifiersTest`: 42 pure-Java assertions for wall/leap regressions, Slam acceleration/inertia/carry drag, Swarm counts, Veil duration and velocity-based shock; the Java rules suite was also run locally.
- `auditVampireModifierIntegrationAudit`: source-level checks for server/client dispatch, packets, lifecycle, VFX and revised tooltips.
- A complete NeoForge `./gradlew build`, dedicated server boot, and in-game shader/render validation remain to be performed using the updated branch. Do not treat pure-Java or static checks as proof of in-game behavior.

### Manual smoke test
1. **Slam:** Aim level, hold Sneak midair and confirm increasing forward speed, slow cornering and density of streaks; aim upward and verify no downward suction. Test 3sec and 4sec boosts, then catch 1–3 zombies, notice severe slowdown, and collide into wall. Verify captives scatter and regular nearby enemies receive force proportional to approach speed; verify no world changes or PvP.
2. **Swarm:** Cast with Reach 0 and Reach 4, count one and five flocks; hold Sneak and rotate view to see the wall follow exactly two blocks ahead; release to see follow/attack/healing/lift. Reconnect, respawn and verify persisted followers. Make sure AI/gravity of hostile mobs are unaffected by ordinary follow behavior.
3. **Veil:** Cast in an area with multiple eligible hostile/neutral untamed mobs. Verify 32x32 area, staggered gusts and 72 spiraling bats, Blindness and Slowness II, randomized force every tick, 30sec and 70sec expiry, pet/friendly exclusions and no effect outside radius.
4. Repeat all three on a dedicated server with two spectators, Iris shaders on and off, and remote clients joining after a cast.

## Compact HUD and cooldown indicators

- Vampire HUD registered above all GUI layers, centered at the bottom of the screen above vanilla XP. It respects F1/hide-GUI and pauses while a full-screen menu is visible.
- **Slam:** Crimson duration meter drains for the actual remaining active boost time, alongside `SLAM` and a seconds-and-tenths label.
- **Swarm:** Segmented bar shows live flock capacity and total painted bat sprites (`12 / 60 BATS` through `60 / 60 BATS` when five groups are available). Each of up to five segments stands for a 12-bat group.
- **Veil:** Purple timed meter drains for the actual remaining active duration, with its duration-rank extension reflected by the bar.
- **Cooldown indicators:** Compact Gothic text chips appear just above the main ability meter (or directly above XP when no meter is running). Up to six currently recovering abilities are shown with remaining seconds. The selected wheel ability gets priority and a gold highlight.
- All meters and cooldowns are sampled on the server. `VampireAbilityHudPayload` synchronizes actual live Slam/Swarm/Veil state plus persisted cooldown clocks; a 10-tick heartbeat updates the HUD and successful casts also sync immediately. The client smooths the timer between packets but cannot change game state.
- A 35-tick stale-packet timeout, world change cleanup and non-Vampire checks prevent ghost HUD elements after disconnection.

New pure-JDK Gradle checks: `auditVampireHudMathTest` (HUD timing/segments and Veil's quarter-second cadence) and `auditVampireHudIntegrationAudit` (source wiring). Full NeoForge build and multiplayer visual checks are still outstanding.

## Revision: Bat Arts names and Veil form toggling

The shared Vampire tree skill `bat_form` now displays as **Bat Arts**. The three mutually exclusive modifiers are displayed as **Slam**, **Swarm**, and **Veil**. All six tertiary diamonds use updated names that describe their actual effects: **Bat Art Recovery**, **Blood Offering**, **Flock Multitude**, **Storm Longevity**, **Slam Cataclysm**, and **Swarm Uplift**. The ability wheel also displays **Bat Arts**. Existing save IDs (`bat_form`, `mod_bat_form__night_dive`, `mod_bat_form__echo_locator`, `mod_bat_form__decoy_flock`, `ter_bat_form_*`) remain unchanged, so old purchases and wheel loadouts are not migrated or lost.

**Veil now transforms the caster on the original cast.** The same 14 painted bat sprites, flight physics and multiplayer transformation packet from Bat Form are used. The transformation lasts as long as the *original* persistent Veil storm (30 seconds +10 per Storm Longevity rank), replacing the shorter ordinary Bat Form timer. The original vortex continues its optimized every-five-tick buffeting and all normal status effects.

During that same Veil, reactivating Bat Arts **switches to human form**, leaving the storm running at its original timer; another activation **switches back to flying bat form**. There is no blood charge, no additional cooldown, and no timer restart for either toggle. The initial Veil cast still pays the usual blood and starts the normal Bat Arts cooldown. While Veil is active the HUD hides the otherwise misleading Bat Arts cooldown chip, because toggling is free; the original cooldown is not reset.

The caster may remain transformed **only within the 32×32 horizontal area and 20-block-high storm envelope** around the original cast point. Crossing a boundary automatically reforms the caster into human form; the storm persists. Walking back into the area allows another free bat-form activation for the remaining duration. Storm expiry, death, dimension change, leaving the field, or spell cleanup restores the original flight/no-gravity abilities and sends clients the bat-disguise-off packet. The remaining Veil bar remains visible even during human form.

**Swarm Uplift tertiary** is also implemented in the Swarm movement controller, multiplying lift and wall knockback by +10% per Control rank to match its renamed description.

Regression tasks: `auditVampireVeilToggleTest` validates the pure 2×2-chunk area and repeated free toggles; `auditVampireVeilIntegrationAudit` verifies tree names, reusable flight render, form expiry, boundary cleanup, and early cast bypass of normal cooldown gating. Both run under `./gradlew check`.

**In-game acceptance test:** Start Veil, inspect your own bat silhouette in third-person and a second player's view, recast twice inside the field, verify normal cooldown/blood unchanged and the Veil HUD timer never restarts. Fly across each of the four horizontal boundaries and above the storm; verify instant human form and the Veil vortex continues. Reenter and recast with 1 second remaining, then verify expiry returns you to human form. Test in a dedicated server, with and without Iris shaders.

## Revision: art-specific tertiary upgrade cards and spatial SFX

**Correction to earlier generic Bat Arts descriptions:** The six tertiary families are shared across the exclusive Slam, Swarm and Veil choices, but their **displayed titles and tooltips now resolve against the purchased modifier**. This happens for the Bloodweb's selected inspector, hover card, and text search. It does not add nodes, duplicate ranks or migrate save IDs. The old `echo_locator`/`decoy_flock`/`night_dive` suffixes remain private save-compatibility identifiers; their user-visible names are **Swarm**, **Veil** and **Slam**.

| Tertiary family | Slam (kinetic flight) | Swarm (loyal flocks) | Veil (anchored storm) |
|---|---|---|---|
| Tempo | **Kinetic Recovery**: initial cooldown −5%/rank | **Brood Recovery**: initial cooldown −5%/rank | **Storm Recovery**: initial cooldown −5%/rank; toggles remain free |
| Economy | **Predator's Reserve**: initial blood −1/rank | **Bloodbound Brood**: initial blood −1/rank | **Storm Offering**: initial blood −1/rank; toggles remain free |
| Reach | **Predatory Catch**: pickup radius +8%/rank | **Flock Multiplication**: +1 flock/rank, up to five | **Outer Winds**: outer-edge gust strength +8%/rank; width fixed at 32 blocks |
| Duration | **Sustained Acceleration**: Slam boost +1 sec/rank | **Relentless Bites**: interval −1 tick/rank (12 → 8) | **Veil Longevity**: +10 sec/rank |
| Force | **Cataclysmic Impact**: collision knockback +5%/rank | **Fang Pressure**: small bite damage +5%/rank | **Howling Winds**: buffeting impulse +5%/rank |
| Control | **Wing Steering**: turn response +8%/rank, still inertial | **Swarm Uplift**: lifting/wall force +10%/rank | **Lingering Disarray**: Blindness and Slowness II linger +5 ticks/rank |

Each rank affects server mechanics, and Slam's steering modifier is used in the client predictor as well. `VampireBatArtUpgrades` is the pure Java display rulebook; `VampireGraph.displayTitle/displayEffect` and `VampireGraphScreen` display the right variant. Prior tree API `Node.id` and graph purchase IDs remain identical.

### Sound palette and performance
- **Every successful Vampire cast** now has a layer of audible, spatialized vanilla Minecraft 1.21.1 sound cues via `VampireAudio.cast`, triggered by `VampireArtFx.cast` after cast validation. Specific motifs distinguish predation, domination, bloodcraft, monstrous strength, shadows and other Ascendancy powers; failed casts do not play the success cue.
- **Slam:** layered bat-wing takeoff and gust initiation; speed-responsive bat-flap/wind pulses every 16 ticks; pickup snap; 3-layer explosion/wind/bat impact. Loops are rate-limited instead of played each tick.
- **Swarm:** bat release/incantation; retreat; fluttering defensive wall every 30 ticks; low-volume bite attack on the first flock; quiet idle bat ambience every 80 ticks.
- **Veil:** initial bat takeoff, low-pitched sorcery and strong wind; 80-tick localized ambient wing/wind loop anchored at the vortex center; rising, thinning retreat sound on expiry. The player's Veil bat/human toggle also plays a distinct bat formation/reformation cue.
- All audio is sent by the logical server and audible to nearby players. **No separate custom OGG recordings are bundled**: this pass layers existing Minecraft sound resources to keep the mod portable and avoid new binary assets. Custom-recorded audio can replace these cues later without changing ability timing or logic.

### Regression
- New `VampireBatArtUpgradeTest` runs pure JDK assertions across all 18 art/tertiary combinations, checking correct distinct names and no retired labels.
- New `VampireBatArtUpgradeIntegrationAudit` checks the Bloodweb inspector/search wiring, all art-specific tier mechanics, multiplayer bat-form transitions, spatial sound hooks and loop throttles.
- `VampireHudIntegrationAudit` was adjusted to recognize Veil's newly rank-scaled strong pulses, avoiding another obsolete source-assertion build failure.
- Both new tasks are attached to Gradle `check`. A full NeoForge compile and live in-game audio mix still require validation on the new feature-branch source.

### In-game acceptance checklist
1. Select each of Slam, Swarm and Veil on a fresh test character, inspect each of the six tertiary cards, hover them, and search by a newly shown name. All names/effects should match the chosen art. Older save unlocks should still be present.
2. Level Slam's Catch and Steering dials separately, confirming expanded physical pickup reach and better but still deliberate turning; observe that control updates match on a dedicated-server spectator.
3. Test 1–5 swarms with the duration and damage upgrades; confirm quicker, still low-damage bites and expected health recovery, and check defensive wall/lift effects.
4. Test Veil's edge winds, gust force and lingering status upgrade while remaining within its fixed 32×32 horizontal boundary.
5. Turn all sound categories on, cast and dismiss each art; verify takeoff, gusts, accelerate, carry, impact, bitten-prey, storm ambience and end cues. Check nearby multiplayer clients hear the effects without per-tick sound spam.
