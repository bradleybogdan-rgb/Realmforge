# REALMFORGE — PLANESWALKER ASCENSION
## Codex implementation master specification | Design draft v1.0 | 2026-11-15

> **Mission:** Build a complete, playable, polished Planeswalker Ascension in the existing Realmforge Minecraft 1.21.1 / NeoForge project. It must be a world-system-driven character transformation, not a collection of teleport spell buttons. Deliver source code, assets/configuration, server-safe game mechanics, animated Web Ledger, interactive minigames, progression, tests, documentation, and a verifiable build. The design below is the target product specification; it is **not a claim that these features already exist**.

**Source of truth:** `https://github.com/bradleybogdan-rgb/Realmforge` — work from the live `main` branch; verify its current head before writing. The repository previously inspected at `4e8a3c69` on November 15, 2026. Do not assume that commit remains latest. Read `AGENTS.md`, `README.md`, `docs/REALMFORGE_SOURCE_OF_TRUTH.md`, and relevant source and release guidance. Keep the real internal mod ID/registry namespace **`bannerclaim`** and Java package **`com.bannerclaim`**, unless source inspection shows an already-approved migration. Do not perform a blanket rename to `realmforge`. Use **Java 21** and **NeoForge 1.21.1** (repo README lists NeoForge 21.1.248). Do not overwrite or regress Vampire, Dragonborn, Lich, kingdom AI, NPC army systems, claims, or command wheel.

**Existing code landmarks confirmed in `main` at inspection:** `src/main/java/com/bannerclaim/ascendancy/Ascendancy.java`, `ClassCatalog.java`, `progression/Progress.java`, `progression/VampireGraph.java`, `dragonborn/DragonCodex.java`, `client/UnifiedWheelClient.java`, `LedgerWebBridge.java`, and `src/main/resources/assets/bannerclaim/web-ledger/`. Treat these as integration anchors, NOT as instructions to force existing implementations to match assumptions. `VampireGraph` has a *different* skill/tertiary grammar; preserve Vampire behavior. Build a Planeswalker-specific schema with a shared data-driven implementation where appropriate.

## 1. Non-negotiable scope and counts

- One **Planeswalker Ascension** with **exactly five mutually exclusive Ascendancy specializations:** Farstrider, Veilwalker, Riftwright, Paradox, and Worldbreaker.
- **Exactly five fully functioning signature skills in each specialization** = 25 authored active skills. Selection of one specialization provides its five skills, not all 25 simultaneously. There may be common *non-skill* movement, study, and world interactions before the choice.
- **Exactly three distinct behavioral modifiers per skill** = 75 modifiers. One modifier is equipped/active per skill; a player may learn alternatives and switch at a planar anchor using a clear respec process, but may not stack conflicting modifier behaviors.
- **Exactly six unique tertiary upgrades authored for EACH modifier** = **450 distinct tertiary definitions**. Each tertiary has its own ID, effect, prerequisite, unlock state, tooltip, UI node, and server-side effect implementation. All six are individually unlockable on their own modifier branch, subject to costs/prerequisites; there is **no arbitrary two-tertiary limit** imported from Vampire. Only the active modifier's tertiaries apply. No dummy nodes, renamed shared passives, empty callbacks, duplicate generic damage boosts, or 'TODO implement effect' disguises.
- Minimum definitional counts: **5 specializations / 25 skills / 75 modifiers / 450 tertiaries**. These are authored catalog entries, NOT simultaneous equipped abilities. Add any tiers/ranks only if the full unique 450-entry design remains intact, and avoid ballooning repetitive filler.
- Every ability requires a recognizable animation, VFX, SFX, actionable gameplay purpose, upgrade feedback, cooldown/resource UI, and at least two meaningful interactions with world systems, other abilities, equipment, NPCs, or the environment.
- The product also needs research/quest content, in-world blocks/structures/entities, world travel mechanics, secrets, emergent consequences, and polished Ledger minigames. A finished Java build without working world mechanics and visuals is NOT feature-complete.

## 2. Player fantasy and class identity

The Planeswalker perceives the Overworld, Nether, End, and unstable space between them as layers of a larger geometry. They fold distance, phase between material boundaries, construct temporary spatial architecture, borrow parallel possibilities, and weaponize catastrophic dimensional instability. **It is not an elemental mage, ordinary chronomancer, instant-travel cheat, world-claim bypass, or projectile-heavy caster.** A good Planeswalker changes combat by deciding *where* players, projectiles, foes and physical interactions can occur.

Five archetype identities must stay distinct:

1. **Farstrider — impossible travel.** Mobility, navigation, rescue, caravans, gateways, scouting, movement-based combat.
2. **Veilwalker — existence without solidity.** Intangibility, scouting, misdirection, phasing, kidnapping/extraction, hit-and-run combat.
3. **Riftwright — architecture of space.** Build non-destructive temporary bridges, anchor infrastructure, defensive citadels, trade and relief corridors.
4. **Paradox — alternative outcomes.** Record/replay actions, position rewind without health rewind, duplicates, projectiles held outside the immediate moment, tactical counterplay.
5. **Worldbreaker — reality catastrophe.** Gravity distortion, temporary terrain anomalies, controlled exile, battlefield chaos and unstable summons; greatest area threat, greatest instability risk.

No permanently destroyed terrain from combat effects by default. Temporary spatial constructs are custom ephemeral projections with real collision where needed, not edits to ordinary claimed blocks. All travel/teleport/phase capabilities must pass claim, dimension, combat and safe-exit validation.

## 3. Core systemic mechanics

### 3.1 Dual resources: Planar Charge and Instability

**Planar Charge:** 0–100, regenerated with time and meaningful exploration/anchor actions; consumed by skill use. Server calculates costs, cooldowns and valid targets. No cost should be client-trusted. Configure values rather than burying constants; suggested initial baselines: short step 12 charge/4s cooldown, large gate 35/45s, major world manipulation 60/120s. These are starting balance figures only, to be tuned by in-game tests.

**Planar Instability:** 0–100, increased by ambitious bending or failed minigames, decreases with rest, grounding and stabilizers. Thresholds: Stable 0–24; Resonance 25–49 (faint afterimages and subtle bonuses); Fracture 50–79 (stronger but less precise magic); Critical 80–99 (high-risk powers, visible tears, hostile anomalies); Rupture at 100 (controlled, non-griefing discharge, temporary lockout, local anomaly encounter, and safe reduction to 55). Provide thresholds as configurable values. All effects visible/audible and readable in HUD/ledger; no undisclosed random death. Instability **must not** encourage unavoidable permanent terrain destruction or infinite mob-farming.

**Grounding:** A safe in-world interaction at anchored sites that reduces instability using a skill-based alignment minigame, with cost and cooldown; critical instability cannot be bypassed with menu open/close or logout. Resource data persists and syncs.

### 3.2 Planar Anchors, Waygates and Atlas

Craftable/placeable **Planar Anchor** with custom multiblock visual and animated glyphs. It stores UUID, owner/team, dimension, coordinates, charge, stability, link permissions, access mode, last-visit and threat/contestation state. Bind locations by exploration and a real alignment minigame. A built **Waygate Frame** may connect previously discovered and attuned anchors. Players can name anchors and see their links on an **Atlas** map with dimensional layers, gate costs, routing, danger, owner, permissions and nearest safe entry/exit.

Anchors power infrastructure, practical fast travel, extraction, logistics and stabilization. They do NOT mint items or automatically bypass Realmforge economy. Introduce meaningful maintenance and upkeep, with configurable cost/capacity and visible warning before exhaustion. Enforce ACLs for owner, party, kingdom and public, with explicit opt-in for public use; never expose protected bases through arbitrary links. Breaking a gate must disconnect cleanly without deleting inventory or stranding travellers.

### 3.3 The Between (extradimensional traversal)

Create a bespoke, accessible interstitial realm with dramatic floating fragments, dark atmosphere, ambient spatial audio and monsters that sense instability. It is **not** a conventional infinite resource-duplicating fourth biome/dimension. Generate bounded, deterministic transit regions/corridors/islands from stable seeds, at a predictable budget; can be implemented as a registered dimension if appropriate to inspected NeoForge code. A 1:8 distance compression relative to an eligible normal-world route is a suggested target, not a hard requirement until safe coordinate mapping is tested. Nether/End anchors require legitimate progression and existing access; do not let early Planeswalkers skip dimension unlocks or spawn into unloaded, dangerous or claimed structures.

Exits resolve to safe positions with collision, height, environment, permission, world-border and active siege checks; if not safe, fail with a clear message and refund charge (or fallback to a validated entry anchor). Keep a deterministic return route; no orphaned player, infinite fall, stuck phase, logout trap or void death on load. Do not synchronously load thousands of chunks. For distant/offline locations, use virtual metadata and bounded scheduled validation with loaded chunks only.

### 3.4 Reality Scars and planar ecology

High instability or encounter events temporarily produce **Reality Scars**: local visual shimmer, spatial distortions, sound anomalies, gravity fluctuations, misplaced ephemeral platforms and a bounded chance of a distinct **Rift Predator** or **Lost Echo** spawn. Scar lifecycle: creation, active phase, stabilization or crisis, natural decay, cleanup. Do not replace real terrain, break player blocks, alter biome/worldgen permanently, spawn mobs infinitely, or leave ticking entities behind after reload. Make scars discoverable and worth resolving (knowledge, anchor stabilizers, rare non-duplicating resources, quest evidence). Scar events should interact with wandering NPCs and regiments conservatively, without invalidating their roster, identity or virtual simulation.

### 3.5 Environmental interactions and emergent play

- Portals affect players, pets, permitted regiments, nonliving projectiles and eligible item logistics **by explicit type-specific adapters**; no generic recursive teleport for all entities. Prevent dupes and re-entrant looping.
- Movement and gravity interact with water, lava, cliffs, vertical shafts, moving projectiles and flying mobs, with clear limitations. Safe rescue can be more valuable than combat damage.
- Spatial structures provide public navigation, faction infrastructure, siege relief and exploration routes without bypassing claim protection.
- Decoys and parallel echoes intentionally change AI target choices using bounded threat rules and a clean timeout. They do not clone inventories, equipment, real troop roster entries or loot.
- Major decisions cause counterplay: anchors can be sabotaged while vulnerable, portals can be stabilized/collapsed, scars can be cleansed, and telegraphed worldbreak events give opponents time to react.
- Five-plus emergent scenarios must be manually demonstrated: safe rescue from fall; non-duping cargo relay; decoy redirecting mobs; portal-assisted siege relief without illegal breach; unstable anomaly attracting a Rift Predator and then being stabilized; optional group expedition through The Between.

## 4. Story, progression and in-world exploration

**Awakening:** Discover spatial aberrations in the world; interact with a naturally found **Fractured Compass** and assemble a **Planar Atlas** at an **Astrolabe Table**. No intrusive permanent worldgen; prefer deterministic temporary encounters, structures placed only on valid loaded terrain, or existing structure hooks. Stage quest rewards unlock basic perception, first anchor use and instabilities—not additional counted combat skills.

**Studies:** Five themed research chapters: Distance, Veil, Form, Possibility, Ruin. Each chapter includes observational surveys, an object/fragment puzzle, a repeatable minigame challenge, in-world proof of mastery and a resulting permanent noncombat discovery. Each study must be performed through actual world interactions, not just an XP counter or generic kill quota. Provide accessible progress hints and no rare-biome hard-locks.

**The First Crossing:** Solve an alignment puzzle, create a safe gateway, enter The Between, find five **Axis Shards** through different exploration mechanisms, and restore a collapsed astral apparatus. Specialization becomes available after this arc. Choosing one of five Ascendancies is a meaningful identity commitment with explicit confirmation and a world-facing ritual; do not silently overwrite a player's previous calling/ascension. Respect existing Progress primary/archetype keys and add a safe migration strategy.

**Ascendancy ranks:** Progress through performing specialized interactions and unique trials. Every one of the five skills unlocks via a signature trial; modifier selection via a distinct mastery challenge; tertiary node via relevant activity or earned skill points, without encouraging AFK abuse. Default authoring schema allows all six tertiary nodes in the selected modifier path to be earned over time, with prerequisites and transparent cost; no forced two-out-of-six cap. Provide a clear, costed respecialization at a stable anchor. No unrelated class resets.

**World content:** Fractured Compass (discovery), Astrolabe Table (research/minigames), Planar Anchor (infrastructure), Waygate Frame (traversal), Stabilizer Pylon (scar control), Resonance Lens (puzzle), Rift Predator, Lost Echo, Axis Shards (non-trade progression), Atlas (dimensional map), and temporary Scar/Between encounters. Visual models, textures, blockstates, loot, recipes, localization, sounds and cleanup are part of shipping scope.

## 5. Signature skill catalog (authoritative definitions)

**Grammar:** Each skill entry has (a) a base verb/behavior, (b) three *mutually exclusive equipped* modifiers, and (c) six tertiary upgrades per modifier, each with a distinct triggered rule. All entries below are requirements. The Codex implementation may refine balance numbers, animations, text or technical delivery, but **must not silently delete, duplicate or replace any authored branch**. If a proposed effect cannot run safely, implement a mechanically equivalent interaction and record the deviation in the change log.

### 1. Farstrider — Impossible travel, scouting, rescue and logistics.

#### 1.1 Rift Step

**Base mechanic:** Aim a nearby safe destination and blink there, carrying current motion unless the cast is configured otherwise. Never cross solid claimed boundaries or exit inside entities.

**Modifier 1: Slipstream** — Convert the blink into continuous movement with a trailing air-current.

1. **Wake Draft** — nearby allies gain a short sprint current.
2. **Banked Momentum** — retain horizontal sprint after blinking.
3. **Slip Turn** — steer slightly during transit preview.
4. **Air Catch** — cancel unsafe downward velocity at landing.
5. **Chain Current** — one follow-up blink across open air.
6. **Wind Shear** — passing through hostile projectiles deflects them slightly.

**Modifier 2: Needlepoint** — Preview and select a precision arrival onto visible safe ledges or small surfaces.

1. **Edge Finder** — highlight standable ledge coordinates.
2. **Handrail** — snap to a safe wall-adjacent landing.
3. **Soft Arrival** — suppress fall damage from the blink itself.
4. **Low Profile** — crouch arrivals reduce attention from mobs.
5. **Latch Recall** — target last valid ledge within range.
6. **Glass Eye** — show a red invalid-exit silhouette before casting.

**Modifier 3: Pursuit** — Combat blink around a marked moving target, with counterplay and line-of-sight checks.

1. **Flank Mark** — arrival attempts a side rather than back position.
2. **Reposition Strike** — next melee emerges from previous facing.
3. **Prey Line** — follow an escaping tagged creature once.
4. **Counter Pursuit** — blink to a safe angle after being hit.
5. **Pursuit Break** — hostile target loses lock for a brief beat.
6. **Tether Sense** — indicate when a target crosses a safe blink radius.

#### 1.2 Horizon Fold

**Base mechanic:** Temporarily compress a visible stretch of space into a traversable corridor; distance restored when corridor expires.

**Modifier 1: Surveyor's Crease** — Create a narrow exploration shortcut across a natural gap.

1. **Line Survey** — reveal traversable endpoints through fog.
2. **Cliff Traverse** — corridor may anchor to safe vertical faces.
3. **Rope Route** — allies see the selected safe path.
4. **Step Markers** — place temporary visible distance indicators.
5. **Reverse Crease** — safely return through the same corridor.
6. **Unfold Warning** — warn travelers before corridor collapses.

**Modifier 2: Lifeline** — Create a one-way rescue fold from endangered allies to the caster's safe location.

1. **Falling Signal** — automatically tag a visible falling ally.
2. **Water Rescue** — fold an ally out of drowning water.
3. **One-at-a-Time** — queue two rescued allies sequentially.
4. **Guardian Exit** — prioritize collision-free rescue floor.
5. **Beacon Return** — prefer nearest permitted friendly anchor.
6. **Gentle Landing** — rescued entity retains safe velocity.

**Modifier 3: Ambush Line** — Stretch an unexpected attack path through a temporary spatial corridor.

1. **Crossfire Window** — eligible friendly arrows traverse the fold.
2. **Side Entrance** — allies emerge from an off-axis point.
3. **False Distance** — hostiles underestimate the corridor until close.
4. **Retract Trap** — close path after hostile line enters.
5. **Quick Sever** — manually collapse a compromised corridor.
6. **Scout's Mark** — reveal exit defenders to friendly travelers.

#### 1.3 Waygate

**Base mechanic:** Create a temporary pair of physical gate pads between permitted, previously surveyed nearby positions.

**Modifier 1: Caravan Link** — Prioritize controlled transport of item entities and permitted pack animals.

1. **Manifest Ledger** — log counted stacks entering and exiting.
2. **Pack Tether** — keep leashed animal with its owner.
3. **Overflow Stop** — block transfer if exit inventory is full.
4. **Return Crate** — return rejected items to origin safely.
5. **Cargo Filter** — choose approved item categories.
6. **Supply Pulse** — announce delivery count to authorized team.

**Modifier 2: Evacuation Route** — A friendly-only gateway that prioritizes companions and retreating allies.

1. **Buddy Check** — paired travelers emerge close but non-overlapping.
2. **Emergency Exit** — allow one wounded ally to transit instantly.
3. **Pet Return** — tame companions follow with consent.
4. **Retreat Beacon** — permitted regiment groups route to safe flank.
5. **Gate Shield** — briefly reduce knockback at destination.
6. **Last Out** — collapse after last registered traveler crosses.

**Modifier 3: Raider's Gate** — Short tactical flanking gate in contested open terrain; cannot bypass protected siege boundaries.

1. **Decoy Portal** — display a harmless phantom entrance first.
2. **Crossing Strike** — first legal melee after transit gains reach angle.
3. **Smoke Exit** — create momentary obscuring exit particles.
4. **One-Way Assault** — lock reentry to prevent ping-pong.
5. **Rear Guard** — allies gain brief projectile alert on exit.
6. **Sabotage Sense** — highlight vulnerable enemy-made gate frames.

#### 1.4 Pathless Passage

**Base mechanic:** Enter a traversal stance that projects temporary, owner-limited collision footholds across hazardous but legal terrain.

**Modifier 1: Gravity Walk** — Run on valid walls or ceilings with camera-aware collision and exit correction.

1. **Corner Transfer** — carry footing around a 90-degree wall.
2. **Roof Walk** — maintain traction on a supported ceiling.
3. **Low Gravity Jump** — leap outward without lethal momentum.
4. **Surface Read** — display where footing will fail.
5. **Companion Line** — reveal route for following allies.
6. **Recovery Roll** — return upright on detachment.

**Modifier 2: Null Step** — Step across water, lava-edge gaps and fragile terrain with ephemeral pads that vanish.

1. **Surface Wake** — leave visible ripple pads on water.
2. **Heat Buffer** — temporary protection from pad contact near lava.
3. **Drowned Path** — pads briefly form under water surface.
4. **Silt Grip** — pads stabilize over powdered snow.
5. **Breakaway Trail** — pads collapse after pursuer crosses.
6. **No Trace** — collapse personal pads immediately when released.

**Modifier 3: Ghost Bridge** — Manually draw short temporary solid spans in open space, with server-limited length and lifespan.

1. **Curved Span** — create a gentle arcing bridge.
2. **Join Point** — extend one compatible friendly bridge.
3. **Support Pulse** — project a visual brace beneath heavy traffic.
4. **Drop Hatch** — dismiss one selected segment.
5. **Escort Railing** — add temporary collision guard edges.
6. **Last Step** — extend expiry for current travelers only.

#### 1.5 Worldwalk

**Base mechanic:** Use the Atlas and Between to travel long distances through confirmed, safe anchor routes; a vulnerable channel, not arbitrary teleport-to-coordinate.

**Modifier 1: Atlas Route** — Optimize known safe paths for solo travelers through The Between.

1. **Course Correction** — display safer alternative return anchor.
2. **Landmark Memory** — mark a discovered Between fragment.
3. **Low Drift** — avoid nearby unstable cells where possible.
4. **Second Compass** — show deviation from projected entry line.
5. **Safe Camp** — manifest an ephemeral rest waypoint.
6. **Homeward Thread** — visible trail to last safe entry.

**Modifier 2: Nomad's Call** — Open a party-capable Between expedition with explicit opt-in from each traveler.

1. **Gathering Circle** — show participants before departing.
2. **Companion Manifest** — include consenting tamed companions.
3. **Shared Bearings** — party HUD shows relative direction.
4. **Straggler Line** — delay closure for a nearby late traveler.
5. **Emergency Muster** — return present party to safe entry.
6. **Expedition Record** — log route discoveries in shared Atlas.

**Modifier 3: Wormhole Gamble** — Trade safety and stability for a shorter route via marked unstable corridors.

1. **Risk Forecast** — show instability and range risk before entry.
2. **Shortcut Pulse** — briefly reveal nearby unstable route exits.
3. **Drift Capture** — claim a temporary fallback node.
4. **Anomaly Beacon** — highlight nearby scar events during transit.
5. **Hazard Exchange** — spend charge to avoid one marked hazard.
6. **Lucky Anchor** — convert a successful risky trip into atlas knowledge.

### 2. Veilwalker — Phasing, reconnaissance, misdirection and forbidden extraction.

#### 2.1 Betweenworld

**Base mechanic:** Shift to an intangible phase for a brief period; attacks and ordinary item interactions disabled until safely materialized.

**Modifier 1: Thin Skin** — Defensive evasion through partial, timed phasing rather than unrestricted wall travel.

1. **Graze Window** — narrowly phased hits pass through.
2. **Dissolve Knockback** — suppress the push from a passed hit.
3. **Body Return** — safely materialize beside the last valid ground.
4. **Reveal Pulse** — warn nearby players of imminent rematerialization.
5. **Spell Sheen** — briefly reveal phase state to enemies.
6. **Stability Guard** — reduce instability when ending phase on valid floor.

**Modifier 2: Trespass** — Phase through short unclaimed and permitted nonprotected obstacles with a strict distance budget.

1. **Wall Count** — preview traversable thickness.
2. **Door Ghost** — move through a valid openable obstacle without opening it.
3. **Gap Sense** — detect nearest legal exit beyond a barrier.
4. **Depth Alarm** — warn at maximum phase depth.
5. **Backtrack** — retreat to last validated solid floor.
6. **Boundary Refusal** — show protected claim boundary and deny passage.

**Modifier 3: Hollow Predator** — Leave phase with a telegraphed close-range strike from a legal adjacent spot.

1. **Quiet Emergence** — suppress ordinary footstep sound on return.
2. **Angle Pierce** — next melee attacks along the emergence angle.
3. **Fear Mark** — target briefly turns toward echo departure.
4. **Opening Feint** — create a false emergence afterimage.
5. **Shadow Recoil** — short safe retreat after striking.
6. **Stalker Trace** — reveal the struck target's recent footstep trail.

#### 2.2 Echo Body

**Base mechanic:** Leave your vulnerable body behind and control a temporary nonphysical projection used for observation and limited interactions.

**Modifier 1: Silent Scout** — Trade interaction for long-range stealth reconnaissance.

1. **Wide Hearing** — hear nearby hostile cues through projection.
2. **Thread View** — show a tether back to your body.
3. **Perch** — station the echo at a vantage point.
4. **Survey Stamp** — add one observed landmark to Atlas.
5. **Alarm Whisper** — alert your body if approached.
6. **Recall Snap** — end projection instantly if real body is hit.

**Modifier 2: Decoy Vessel** — Projection becomes visible and targetable as a false player without real health or inventory.

1. **False Footprints** — lure mobs along a short path.
2. **Mock Attack** — animate an attack that deals no damage.
3. **Threat Pulse** — briefly attract eligible hostile AI.
4. **Shatter Flash** — emit a non-damaging flash upon dispel.
5. **Mirror Gesture** — duplicate the real body's last gesture.
6. **Retreat Feint** — retreat toward a chosen legal distraction spot.

**Modifier 3: Echo Rescue** — Projection can help allies discover a permitted safe rescue route, but cannot teleport them through protection.

1. **Safety Mark** — mark a nearby valid landing square.
2. **Guiding Lantern** — render a visible waypoint to allies.
3. **Rally Touch** — signal a downed ally to follow exit route.
4. **Hazard Whisper** — reveal lava and cliff edges.
5. **Last Message** — ping real body with rescue location.
6. **Shared Return** — both players receive route preview to anchor.

#### 2.3 Ghost Passage

**Base mechanic:** Manipulate a small permitted object or short passage by temporarily treating material thickness as transparent; never freely move protected blocks.

**Modifier 1: Sieve** — Create a reversible view/interact window through a legal thin surface.

1. **Thin Wall** — reveal thickness before use.
2. **Arrow Slot** — allow one eligible projectile passage.
3. **Sight Cone** — share a narrow view with a teammate.
4. **Window Edge** — show passage boundary collision.
5. **Soft Seal** — automatically reseal after projectile.
6. **Silent Glass** — no block-breaking sound or actual block mutation.

**Modifier 2: Smuggle** — Pass small allowed items through a legal temporary spatial pocket without copying stacks.

1. **Receipt** — count input and output stacks exactly.
2. **Pair Seal** — only named partner may collect.
3. **Fragile Route** — reject fluid containers or banned items.
4. **Return to Sender** — expired parcel returns to origin.
5. **Tamper Sigil** — warn when route is disrupted.
6. **Weight Limit** — display total transfer budget.

**Modifier 3: Wisp Trail** — Mark a reversible phase-illusion route that guides friendly travelers through legal terrain.

1. **Glowing Breadcrumbs** — light the projected route.
2. **Turn Reminder** — display wrong-turn warnings.
3. **Fading Tail** — clear markers behind travelers.
4. **Veil Mask** — reduce mob curiosity near the path.
5. **Group Mark** — share route with consenting allies.
6. **True Exit** — replace illusion with a visible valid exit marker.

#### 2.4 Veil Snare

**Base mechanic:** Catch a creature's *shadow position* in a small phase anomaly, briefly disrupting movement with boss/PvP immunity rules.

**Modifier 1: Snatch** — Interrupt a hostile mob's dash and relocate it only to a nearby legal position.

1. **Lunge Catch** — trigger on a charging hostile.
2. **Safe Drop** — choose nonlethal but inconvenient landing.
3. **Footlock** — briefly hinder immediate repeat charge.
4. **Wild Swing** — interrupted mob attack misses position.
5. **Unsnare** — release early to recover charge.
6. **Predator Alert** — highlight newly approaching hostiles.

**Modifier 2: Mirror Cell** — Create a deceptive enclosure of apparent exits which only affects AI targeting/path decisions.

1. **False Door** — project tempting escape opening.
2. **Mirror Enemy** — display a harmless false target.
3. **Corner Loop** — AI reevaluates one failed path.
4. **Clear Wall** — allies see through false barrier.
5. **Break Illusion** — damaged creature disperses the cell.
6. **Silent Cell** — affected mob emits reduced alert cues.

**Modifier 3: Pursuit Bind** — Tag a fleeing hostile with a visible tether that punishes repeated evasive moves.

1. **Footfall Mark** — reveal intended direction of travel.
2. **Second Dash** — a repeated enemy dash slows briefly.
3. **Length Gauge** — show current tether range.
4. **Tether Snap** — discharge if target outruns range.
5. **Hunter Ping** — update target last known position.
6. **Clean Cut** — dismiss tether to avoid friendly interference.

#### 2.5 Severance

**Base mechanic:** Ultimate: briefly phase across several marked legal enemy positions, then reappear to execute a bounded, telegraphed multi-angle strike.

**Modifier 1: Lost Blade** — Prefer surgical single-target bursts through selected angles.

1. **Three Cuts** — choose up to three distinct strike lines.
2. **Weak Side** — reveal a target's current shield facing.
3. **Fading Steel** — afterimage persists after strike.
4. **Counterstep** — finish at legal safe flank.
5. **Final Whisper** — low, localized strike SFX on impact.
6. **Mercy Cancel** — abort before final strike without extra damage.

**Modifier 2: Last Witness** — Convert Severance into large-scale distraction and escape rather than maximum damage.

1. **Empty Silhouette** — project multiple false attacker positions.
2. **Panic Break** — hostile AI briefly searches echoes.
3. **Vanishing Line** — exit toward last safe anchor direction.
4. **Smoke Rift** — leave a visible obscuring portal wake.
5. **Companion Veil** — friendly companions briefly de-aggro.
6. **Escape Witness** — reveal pursuers still tracking the player.

**Modifier 3: Rift Harvest** — Use Severance to capture unstable phase energy from marked hostiles without inventory drops.

1. **Resonant Mark** — tagged hostile emits visible phase rings.
2. **Echo Dividend** — recharge a small amount on unique hit.
3. **Instability Vent** — each successful legal mark cools slight instability.
4. **Thread Collection** — multiple unique enemies empower final displacement.
5. **Phase Knot** — leave a transient anomaly at last mark.
6. **No Duplicate** — repeated hits to same entity grant no extra charge.

### 3. Riftwright — Architect, defender, expedition engineer and anchor builder.

#### 3.1 Fold Space

**Base mechanic:** Place two legal temporary portals on visible nearby surfaces; transport approved entities and eligible projectiles with loop safeguards.

**Modifier 1: Twin Aperture** — General traversal portals with manual entrance size and orientation.

1. **Face Match** — preview compatible entry and exit surfaces.
2. **Tall Passage** — fit permitted larger entities without clipping.
3. **One-Way Latch** — enable safe directional travel.
4. **Quick Reorient** — rotate a portal while idle.
5. **Exit Bell** — signal travelers about pending closure.
6. **Paired Recall** — collapse both ends from either side.

**Modifier 2: Wallfold** — Create a folded door through nearby *legal, nonprotected* obstruction without block destruction.

1. **Thickness Map** — show allowed crossing depth.
2. **Doorframe Skin** — illusion projects a frame over the wall.
3. **No-Dig Entry** — deny when destination space is protected.
4. **Emergency Seal** — close portal on enemy intrusion.
5. **Shared Key** — grant named ally a brief pass.
6. **Surface Repair** — restore visual state without terrain changes.

**Modifier 3: Gravity Flue** — Orient portals specifically to route eligible projectiles, falls and momentum.

1. **Arrow Bend** — redirect a permitted arrow between faces.
2. **Soft Funnel** — slow a falling ally at exit.
3. **Water Arc** — show trajectory of entering flowing particles.
4. **Impact Warning** — warn a friend before a heavy object emerges.
5. **Exit Vector** — choose safe projectile departure angle.
6. **Backscatter** — absorb one blocked hostile projectile into FX.

#### 3.2 Spatial Bridge

**Base mechanic:** Project traversable finite-lifetime platforms between legal anchor points; never replace terrain.

**Modifier 1: Span** — Build a safe horizontal walkable bridge over chasms.

1. **Span Preview** — display maximum safe length.
2. **Plank Cadence** — add platforms as traveler advances.
3. **Guard Lip** — temporary edge collision for walkers.
4. **Weight Sense** — alert when too many entities cluster.
5. **Strut Renewal** — extend only occupied segments.
6. **Drop Sequence** — collapse behind departing expedition.

**Modifier 2: Spiral** — Generate short suspended staircases, ramps and turning ascents.

1. **Stair Angle** — rotate ascent direction at cast.
2. **Landing Shelf** — add an intermediate pause pad.
3. **Corner Stitch** — connect two perpendicular flights.
4. **Anti-Fall Rail** — guard outside edge on ascent.
5. **Reverse Ascent** — allow safe downward travel.
6. **Exit Step** — snap final step to valid destination height.

**Modifier 3: Crown** — Form a small suspended tactical platform with fixed lifespan and safe exit.

1. **Lookout Perch** — lift a safe observer platform.
2. **Arrow Parapet** — low ephemeral guard wall.
3. **Beacon Lantern** — illuminate platform for allies.
4. **Tether Ladder** — create safe climb link from below.
5. **Dismantle Signal** — warn occupants before expiration.
6. **Safe Descent** — lower platform before collapsing.

#### 3.3 Reality Anchor

**Base mechanic:** Place an authorized temporary or permanent anchor component with ownership, upkeep, charge storage and stabilization rules.

**Modifier 1: Beacon** — Emphasize recovery, safe return and public exploration.

1. **Safe Landing Ring** — reserve collision-safe return cells.
2. **Beacon Name** — show owner-approved map label.
3. **Lost Traveler Ping** — notify owner of authorized lost visitor.
4. **Compass Thread** — guide user to nearest bound anchor.
5. **Rest Charge** — regenerate charge during peaceful anchoring.
6. **Recall Reserve** — set aside enough energy for emergency return.

**Modifier 2: Bastion** — Turn an anchor into a defensive, destructible strategic objective with claim permissions.

1. **Siege Flare** — signal an ongoing attack on the anchor.
2. **Gate Lock** — prohibit new enemies during vulnerability.
3. **Ally Muster** — send a legal regroup point.
4. **Ward Pulse** — repel weak rift predators nearby.
5. **Break Alarm** — notify owners on structural integrity loss.
6. **Last Light** — keep return route visible during safe shutdown.

**Modifier 3: Stabilizer** — Tune an anchor to suppress scars and control planar risk.

1. **Scar Radar** — reveal nearby anomaly signatures.
2. **Frequency Lock** — hold a successful minigame calibration.
3. **Instability Sink** — bleed charge into local stability.
4. **Predator Repellent** — discourage new rift predator arrivals.
5. **Safe Zone Ring** — reveal suppression radius clearly.
6. **Overheat Vent** — discharge excess safely after sustained use.

#### 3.4 Impossible Citadel

**Base mechanic:** Ultimate: project a temporary traversable citadel-shaped spatial structure in legal terrain, with clear duration and capacity limits.

**Modifier 1: Gatehouse** — Emphasize a guarded entry and controlled withdrawal.

1. **Portcullis Fold** — close a projected entrance temporarily.
2. **Gate Sigil** — identify authorized crossing allies.
3. **Crossbow Window** — provide safe temporary arrow slit.
4. **Fallback Door** — show safe exit route behind gate.
5. **Ram Warning** — react visibly to repeated impacts.
6. **Last Defender** — extend exit grace for remaining occupants.

**Modifier 2: Watchtower** — Emphasize observation, elevated defense and communications.

1. **High Lens** — reveal enemy movement in loaded area.
2. **Signal Lantern** — mark threats to consenting allies.
3. **Sniper Aperture** — safe shooting angle through projected wall.
4. **Perch Ladder** — auto-create short legal ascent.
5. **Ground Survey** — preview safe platform footprint.
6. **Collapse Bell** — warn friendly watchers before dismissal.

**Modifier 3: Sanctuary** — Emphasize temporary shelter and rescue, with strict combat limitations.

1. **Refuge Floor** — provide valid collision space to rescued allies.
2. **Healing Pause** — allow normal regen in safe interior only.
3. **Fog Barrier** — obscure line of sight without invulnerability.
4. **Safe Evacuation** — connect sanctuary to approved exit.
5. **Companion Corner** — reserve space for pets.
6. **Release Ceremony** — discharge projection without trapping occupants.

#### 3.5 World Seam

**Base mechanic:** Create a maintained, permissioned long-distance connection between two researched Planar Anchors for travel and Realmforge infrastructure.

**Modifier 1: Tradebound** — Prioritize authorized low-rate inventory logistics and genuine resource conservation.

1. **Invoice Sigil** — record source/destination stack counts.
2. **Cargo Quota** — set daily transfer limit.
3. **Route Tariff** — charge configured emerald upkeep if allowed.
4. **Sealed Delivery** — enforce destination receiver consent.
5. **Return Manifest** — report rejected cargo.
6. **Market Beacon** — expose permitted route on trade Atlas.

**Modifier 2: Siege Relief** — Create an emergency friendly supply/personnel link only to a destination that obeys siege and claim entry rules.

1. **Relief Muster** — queue eligible allied travelers.
2. **Supply Priority** — move approved ammunition before volunteers.
3. **Blockade Alert** — identify why a route is denied.
4. **Medical Window** — allow a single escorted wounded ally.
5. **Guard Count** — cap authorized troop passage.
6. **Seal on Capture** — disconnect if destination ownership changes.

**Modifier 3: Pilgrim Road** — Create stable civilian/party routes through discovered waypoints.

1. **Travel Marker** — show endpoint and costs before entry.
2. **Public Registry** — advertise opt-in gate with access rules.
3. **Safety Bell** — show exit hazard warnings.
4. **Companion Fare** — reserve one tame animal slot.
5. **Quiet Hours** — auto-limit route during configured siege risk.
6. **Guide Atlas** — provide route to first-time visitors.

### 4. Paradox — Echoes of decisions, causal misdirection and tactical control without true timeline rollback.

#### 4.1 Parallel Self

**Base mechanic:** Spawn a temporary non-item-bearing echo that replays bounded recorded movements/attacks with reduced effects and independent threat rules.

**Modifier 1: Shadow Record** — Echo repeats a brief prior action trace, including aim and legal melee swings.

1. **Motion Archive** — retain last valid five seconds of movement.
2. **Old Footsteps** — replay decoy sounds in sequence.
3. **Recorded Strike** — one past melee produces capped echo damage.
4. **Rewind Preview** — show where echo will finish.
5. **Trace Anchor** — echo starts at last safe ground cell.
6. **No Duplicate Loot** — echo cannot produce loot-credit repeats.

**Modifier 2: Forked Intent** — Echo performs a second, chosen tactical route rather than rigid copying.

1. **Split Path** — draw an alternate short travel curve.
2. **Crossing Guard** — echo draws one hostile attack.
3. **Feint Direction** — switch projected facing during its run.
4. **Join Point** — choose a safe regroup location.
5. **False Pursuit** — echo appears to chase a selected hostile.
6. **Fork Collapse** — recall echo into harmless afterimages.

**Modifier 3: Shared Burden** — Defensive echo intercepts limited projectiles/attention but not arbitrary damage.

1. **Body Double** — intercept one low-tier projectile.
2. **Threat Transfer** — draw bounded mob aggression.
3. **Cover Step** — echo moves between owner and attacker.
4. **Sacrifice Ring** — visibly shatter on intercept.
5. **Recovery Trace** — brief warning before last interception ends.
6. **Companion Mirror** — protect one permitted nearby pet from stray projectile.

#### 4.2 Anchor Point

**Base mechanic:** Record your current legal location and movement vector for a brief return window; it never rewinds health, items, combat state or world blocks.

**Modifier 1: Return to Sender** — Recall to the verified location after a short delay.

1. **Placement Mark** — display translucent return silhouette.
2. **Pursuit Cut** — enemies lose your old trajectory for a beat.
3. **Floor Recheck** — verify exit every return attempt.
4. **Grounded Wake** — leave a harmless marker at origin.
5. **Fast Recall** — reduce cast wind-up after successful mark.
6. **Recall Abort** — refund unused return charge on invalid exit.

**Modifier 2: Slipclock** — Use anchor as a momentum/trajectory rewind tool without changing server time.

1. **Velocity Trace** — preview recorded movement vector.
2. **Fall Reversal** — restore safe earlier downward speed.
3. **Corner Momentum** — preserve turn vector through return.
4. **Dash Echo** — show last dash silhouette.
5. **Soft Clock** — clamp return speed to safe cap.
6. **Vector Exchange** — trade forward momentum for sideways step.

**Modifier 3: Second Breath** — Return to a prior legal position while cleansing a limited movement debuff, never restoring health.

1. **Debuff Ledger** — show removable movement effects.
2. **Pressure Relief** — clear one ordinary slow effect.
3. **Air Pocket** — secure safe breathing space on return.
4. **Brace Return** — shorten immediate knockback window.
5. **No Erasure** — display damage not rewound.
6. **Stagger Echo** — leave a visible marker of previous knockback.

#### 4.3 Spatial Reversal

**Base mechanic:** Swap positions with an eligible, legal target under range and immunity rules; or exchange two valid anchored objects of permitted types.

**Modifier 1: Swap** — Combat positional exchange with a valid hostile, excluding bosses/claim protected targets.

1. **Range Chain** — display max legal swap tether.
2. **Mutual Preview** — both arrival silhouettes visible.
3. **Footing Test** — fail if either safe landing is absent.
4. **Shield Side** — force target to reassess facing.
5. **Team Exception** — require consent for allied player swap.
6. **Breakout** — let a strong hostile interrupt channel.

**Modifier 2: Feint** — Appear to swap but reposition only yourself and place a false afterimage.

1. **Phantom Departure** — show fake target relocation.
2. **Blind Corner** — prefer a safe off-axis landing.
3. **Duel Echo** — animate a delayed counterfeit strike.
4. **Threat Break** — redirect one hostile targeting choice.
5. **Mark Decay** — fake afterimage fades in world time.
6. **Second Look** — reveal whether target fell for feint.

**Modifier 3: Escort** — Consent-based friendly position exchange for rescue, mobility and puzzles.

1. **Partner Consent** — require explicit teammate permission.
2. **Ledge Rescue** — trade with an ally in fall danger.
3. **Queue Beacon** — signal intended landing positions.
4. **Safe Exchange** — auto-cancel if either exit turns unsafe.
5. **Companion Support** — allow permitted tame owner swap route.
6. **Hand-Off Signal** — notify party when both moved.

#### 4.4 Unmade Moment

**Base mechanic:** Temporarily suspend an eligible projectile or attack event in a visible causal pocket, later releasing it safely; never freezes global server time.

**Modifier 1: Suspended Bolt** — Catch and redirect a small number of actual projectiles within a strict budget.

1. **Stasis Orbit** — visibly store one caught arrow.
2. **Aim Release** — redirect held projectile by server raycast.
3. **Friendly Mark** — prevent redirect into a protected ally.
4. **Arrow Age** — preserve original damage/age limits.
5. **Expiry Burst** — discard expired arrow as harmless FX.
6. **Orbit Count** — HUD displays stored projectile capacity.

**Modifier 2: Delayed Blow** — Turn an eligible incoming melee attack into a telegraphed delayed impact instead of full immunity.

1. **Impact Token** — display stored blow direction.
2. **Guard Change** — release from original attack angle.
3. **Clean Dodge** — avoiding release grants small charge.
4. **Pressure Meter** — track one pending attack only.
5. **Timed Exit** — force release before long timeout.
6. **No Stacking** — reject second stored blow before resolution.

**Modifier 3: Counterfactual** — Reveal and temporarily choose one of two visible, bounded attack outcomes by moving correctly.

1. **Two Futures** — project safe/dangerous impact ghosts.
2. **Choice Step** — select path by physical movement.
3. **Fork Flash** — communicate chosen branch to opponent.
4. **Missed Fate** — a successful dodge leaves an echo.
5. **Cause Lock** — freeze a chosen outcome until resolution.
6. **Fair Warning** — enemy sees delayed attack telegraph.

#### 4.5 Convergence

**Base mechanic:** Ultimate: create a short-lived local field where echoes of possible movements and attacks coexist, constrained by damage and entity caps.

**Modifier 1: Manyfold** — Increase tactical parallel selves without creating real new players.

1. **Three Possibilities** — show up to three distinct echo trails.
2. **Distinct Targets** — each echo selects a different nearby hostile.
3. **Crossed Paths** — echoes stagger enemies at intersections.
4. **Collapse Chorus** — simultaneous echoes vanish in staged pulses.
5. **Identity Thread** — owner always recognizable among copies.
6. **Echo Budget** — automatically cull oldest visual clone first.

**Modifier 2: Fixed Point** — Protect an objective with a stability field that restrains movement distortion, not invulnerability.

1. **Anchor Bubble** — exclude foreign teleport into the core.
2. **Pressure Ring** — announce attempted distortion of the field.
3. **Ally Bearing** — reduce friendly forced movement.
4. **Ground Mark** — reveal safe standing cells.
5. **Stability Exchange** — spend charge to hold ring briefly.
6. **Field Break** — show enemy counterplay to disrupt it.

**Modifier 3: Unwritten Hour** — Manipulate resolution order of eligible projectiles and movement inside the field, without rewinding world state.

1. **Deferred Arrow** — queue a permitted projectile briefly.
2. **First Exit** — privilege safe civilian movement over combat impacts.
3. **Afterimage Ledger** — show impending released events.
4. **Cause Line** — connect delayed effect to its origin.
5. **Forced Resolution** — discharge pending events when field closes.
6. **No Double Hit** — enforce once-only event consumption.

### 5. Worldbreaker — Risk/reward gravity, fractures, unstable summons and temporary devastation.

#### 5.1 Gravity Well

**Base mechanic:** Generate a visible short-duration vector field that pulls eligible mobs and loose entities toward a bounded center.

**Modifier 1: Collapse Core** — A precise enemy grouping field with strong central attraction.

1. **Center Weight** — hostiles nearest core pull first.
2. **Tether Lines** — render force direction on affected mobs.
3. **Shell Limit** — exclude protected allies and tame mobs.
4. **Gravity Drag** — slow charges aimed away from core.
5. **Heavy Anchor** — resist displacement of the well itself.
6. **Core Snap** — end with a nonterrain damaging shock pulse.

**Modifier 2: Inversion** — Flip gravity in a narrow upward column, then lower eligible entities safely.

1. **Lift Column** — suspend permitted mobs upward.
2. **Safety Ceiling** — stop upward motion before collision.
3. **Falling Halo** — mark projected landing region.
4. **Feather End** — cap landing velocity.
5. **Projectile Rise** — curve arrows upward through column.
6. **Inverse Warning** — visible countdown before gravity restores.

**Modifier 3: Shear Orbit** — Make approaching projectiles and enemies circulate the core rather than directly fall in.

1. **Orbit Ring** — display active capture radius.
2. **Arrow Spin** — curve eligible hostile arrows tangentially.
3. **Slingshot Exit** — release stored projectile outward once.
4. **Mob Drift** — shove approaching hostiles sideways.
5. **Ally Path** — show safe crossing lane.
6. **Shatter Orbit** — abruptly but safely dismiss vector field.

#### 5.2 Fractured Ground

**Base mechanic:** Project temporary phase-unstable tiles over valid surface; collision and movement effects expire without permanent block replacement.

**Modifier 1: Sinkhole** — Temporarily pull hostiles into shallow virtual depressions without changing terrain.

1. **Edge Warning** — paint unstable tile boundary.
2. **Deep Step** — slow sprinting hostiles in zone.
3. **Rescue Slot** — keep friendly path out of sink.
4. **False Floor** — show illusion before activation.
5. **Phase Grip** — briefly catch eligible falling loot.
6. **Earth Rejoin** — smooth restoration of movement at expiry.

**Modifier 2: Upthrust** — Raise temporary illusion-solid pillars and short hazard platforms under targets.

1. **Pillar Pattern** — select two safe rise points.
2. **Launch Cushion** — clamp upward launch velocity.
3. **Counter Tower** — create anti-projectile raised cover.
4. **Hinge Fall** — pillars lower before disappearing.
5. **Crowd Split** — separate a hostile pack safely.
6. **Climb Marker** — show allies usable platforms.

**Modifier 3: Broken Footing** — Transform a tactical region into shifting collision pads that disrupt hostile pathing.

1. **Uncertain Step** — hostile AI hesitates before weak tile.
2. **Rolling Crack** — effect propagates along limited line.
3. **Firm Island** — leave a safe allied crossing lane.
4. **Dust Echo** — show previous crack path.
5. **Rebuild Beat** — tiles reset on predictable rhythm.
6. **Safe Release** — clear all debuffs as terrain visual ends.

#### 5.3 Spatial Collapse

**Base mechanic:** Compress a cluster of eligible entities' relative positions, then release forces; never relocate into solid blocks or protected zones.

**Modifier 1: Implosion** — Concentrate a crowd around a validated collision-safe point.

1. **Crowd Budget** — cap max eligible enemies.
2. **Core Marker** — display chosen safe compression cell.
3. **Shield Tangle** — grouped hostiles briefly rotate aim.
4. **Collapse Delay** — telegraph before pull occurs.
5. **Packed Impact** — single capped pulse from unique targets.
6. **Safe Scatter** — separate entities after collapse to avoid suffocation.

**Modifier 2: Outburst** — Spend collected compression as a radial knockback field.

1. **Stored Force** — HUD shows force gained from unique targets.
2. **Direction Wheel** — choose half-ring release direction.
3. **Airspace Test** — avoid sending targets into protected space.
4. **Recoil Brace** — caster resists self-knockback.
5. **Burst Ripple** — visible ring traces actual collision.
6. **Slow Fade** — release at safe velocity limit.

**Modifier 3: Rupture Chain** — Create a bounded sequence of mini-collapse events across nearby valid ground.

1. **Three Seams** — place up to three linked legal points.
2. **Chain Timing** — stagger each collapse for counterplay.
3. **Visible Fuse** — telegraph next location with line.
4. **Link Sever** — enemies can disrupt a segment.
5. **Momentum Relay** — displaced foes may enter next seam.
6. **Final Seal** — automatically erase all remaining seams.

#### 5.4 Exile

**Base mechanic:** Isolate an eligible hostile entity in a temporary safe containment pocket or localized spatial cell; no infinite banishment, dupes or unauthorized player/boss displacement.

**Modifier 1: Banish** — Quick non-damaging removal of an ordinary hostile mob for seconds, with safe return.

1. **Exit Silhouette** — show where mob will reappear.
2. **Return Delay** — display exact remaining containment time.
3. **Banish Limit** — fail clearly on immune creatures.
4. **Focus Cost** — charge drains while pocket holds.
5. **Safe Reentry** — validate collision-safe return coordinate.
6. **Premature Release** — owner may end the pocket early.

**Modifier 2: Cage** — Create a visible, breakable local extradimensional prison shell around eligible hostiles.

1. **Windowed Walls** — players can view occupant inside.
2. **Cage Integrity** — enemy attacks damage projection.
3. **Ally Passage** — friendly travelers do not become trapped.
4. **Break Signal** — warn everyone before cage shatters.
5. **Air Exchange** — prevent suffocation or drowning exploits.
6. **No Captive Loot** — caged entity yields no duplicate drops.

**Modifier 3: Exchange** — Replace a single eligible hostile with a controlled Lost Echo decoy for a short interval.

1. **Echo Costume** — clone only permitted visible silhouette.
2. **Aggro Ledger** — preserve original mob's combat target on return.
3. **Decoy Taunt** — false hostile draws nearby enemy attention.
4. **Timer Ring** — show original mob's return time.
5. **No Inventory Copy** — echo never clones equipment inventory.
6. **Clean Return** — consume decoy and restore original exactly once.

#### 5.5 Worldbreak

**Base mechanic:** Ultimate: fracture a bounded, telegraphed battlefield into multiple overlapping hazards; never destroy real terrain or spawn permanent unowned mobs.

**Modifier 1: Rift Storm** — Spawn moving temporary fractures that modify travel and projectile paths.

1. **Storm Front** — show motion direction before hazard arrives.
2. **Rift Fork** — bifurcate one legal projectile route.
3. **Safe Eye** — maintain a brief low-distortion center.
4. **Storm Track** — render predicted moving zone.
5. **Seam Close** — intentionally collapse one fracture to reduce danger.
6. **Afterstorm** — leave temporary cleansable scar event.

**Modifier 2: Planar Invasion** — Call capped temporary extradimensional predators from a controlled breach; summons cannot be farmed for loot.

1. **Breach Horn** — telegraph arrival with distant sound.
2. **Rift Spawn Cap** — enforce per-player entity limit.
3. **Predator Recall** — manually dismiss surviving creatures.
4. **Target Discipline** — summons prefer marked ordinary hostiles.
5. **Ally Exclusion** — summoned AI avoids approved friendlies.
6. **Breach Seal** — close source if claim or siege legality changes.

**Modifier 3: Ruined Horizon** — Transform perspective and spatial movement in a bounded projected field; no global world rewrite.

1. **Bent Line** — straighten projectile path for caster only.
2. **Horizon Lift** — create temporary rising safe platforms.
3. **Parallax Trap** — opponents see misleading nonblocking doubles.
4. **Distance Tax** — hostiles require extra steps to cross zone.
5. **Anchor Fracture** — eligible hostile gates become unstable but not unowned.
6. **Final Realignment** — visibly restore all projected geometry on expiry.


## 6. Animated Web Ledger, UI, HUD and minigames

### 6.1 Visual direction

An **interactive astrolabe / living dimensional atlas** in the existing Web Ledger, not a generic static skills list. The centre is a slowly rotating set of five concentric rings; switching specialization changes the physical ring alignment and reveals constellations of five skill nodes. Clicking a skill expands a three-way branching choice; selecting a modifier opens six tertiary stars connected by animated luminous filaments. The colours/materials must identify all five paths without being unreadable. Animated depth/parallax, responsive hover transitions, particle flecks, close-up rune engraving, smooth camera/zoom/pan and audible mechanical/magical feedback. Include reduced-motion, scaling, keyboard/mouse navigation, accessibility text, clear focus/hitboxes and lore/art descriptions. Everything must fit existing Ledger embedding patterns; no disconnected desktop window or separate web server.

Displays **5/25/75/450 catalog counts** in design verification only, not as meaningless visible counters. UI explicitly shows unlocked vs unselected branch, active modifier, six tertiary descriptions/effects/prerequisites and installed ranks; tooltips cannot claim unimplemented effects. Unlock and respec requests are server validated; the client never grants abilities. Resource bars and status visuals in-game must show Planar Charge, Instability, selected modifier context, cooldown, anchor connection and Between-safe-return state. Integrate the existing Unified Wheel, rather than replacing it. Preserve mouse capture and input bindings.

### 6.2 Five interactive minigames

1. **Planar Alignment:** Rotate layered astronomical rings and adjust phase offset to align reality coordinates. Used to bind anchors, ground instability and open special routes. The server issues a deterministic puzzle seed, computes solution and verifies permitted turn/rotation actions.
2. **Spatial Weaving:** Connect moving nodes into a route with constraints (non-crossing, polarity, limited edges). Used to calibrate and repair waygates. Success yields reliable linkage; failure produces an obvious, bounded disturbance, not permanent world damage.
3. **Reality Reconstruction:** Align multiple projections of a broken structure from different viewpoints. Used to solve ruins and reveal hidden safe routes; validates block/projection transformation operations.
4. **Paradox Echo Trial:** Replay a short series of your own recorded moves as ghost silhouettes; move in a complementary pattern so two possible paths synchronize. Record only bounded inputs/positions, not raw unbounded player data; server verifies collision and completion.
5. **Rift Containment:** Balance three unstable planar frequencies while a meter oscillates and environmental pressures change. Used to stabilize scars and advanced rites, with ramping difficulty and visible consequences.

Minigames must have tutorial and practice mode, informative failure text, deterministic validation, server-side rewards, pausing/resume semantics where appropriate, and anti-spam/rate limits. They may use HTML/CSS/canvas within the existing Ledger if supported; **do not implement as a static picture**. Ensure no game-world progression is client-trusted. When puzzles are inaccessible due to technical constraints, provide a fair non-timed accessible alternative with equivalent rewards rather than a bypass cheat.

## 7. VFX, sound, model and interaction quality bar

- Portals have a visible surface with refracted scene or convincing animated shader-like layering; show true entrance/exit geometry where technically practical. Avoid expensive full-scene rendering per portal; use safe performant fallbacks when shaders or OptiFine-like mods are present.
- Blink casts display collapsing silhouette, afterimage trail, camera-space warping and directional sound; do not use screen-wide nausea effects by default.
- Phasing changes character transparency, footstep SFX, and collision state with clear exit warnings. Echoes must be visually distinct from real players.
- Anchor blocks animate mechanical rings/glyphs, rotate toward linked anchors, pulse with instability and make ambient sounds at distance with falloff/low-pass where the engine permits.
- Worldbreak effects show fractures, floating geometric shards and local attraction lines; avoid huge instant-particle spam or accidental brightness explosions.
- Differentiate warm material Plane (Overworld), scarlet compression (Nether), cold fragmented void (End), and prismatic liminal Between; do not simply recolour the same particles for every specialization.
- Include subtitled SFX and respect client volume settings and user graphic settings. Feature parity in first-person, third-person, multiplayer observer and modded shaders must be tested.
- Add a specific VFX/SFX test checklist for every skill and every base modifier; tertiaries modify the audiovisual feedback when their gameplay effect occurs. Gameplay must still function if expensive visuals are disabled.

## 8. Security, safety, balancing and Realmforge integration

**Absolute invariants:** No bypass of `bannerclaim` claims, protected blocks, offline-owner protections, siege edge/breach/access rules, permission gates, dimension travel progression, world border, combat logout restrictions, PVP policy, or server operator controls. Never grant in-world creative invulnerability, infinite inventory access, flight without safeguards, or permanent terrain edits from projections. Check access both **at cast origin and destination**, and as entities attempt to enter through a portal. If a mechanic conflicts with Siege rules, fail closed with explicit feedback; do not implement a generic exception. Realmforge regiments should never duplicate soldiers, equipment, veterancy or company identity via portals. The virtual/offloaded simulation must continue without physicalizing distant companies or force-loading regions.

**Server authority:** All skill casts, position swaps, portal collisions, exile, gravity physics, inventory movement, research unlocks, minigames and persistence are validated on the logical server. Client sends *intent*, server resolves exact target, geometry and legality, applies resource costs, sends result/FX packets. Validate dimension IDs, distances, line of sight (where required), authorization, portal hop count and safe return. Rate-limit actions; reject malformed and replayed packets. Keep registered game event lifecycle and client/server boundaries NeoForge-compatible. Handle player death, disconnect, respawn, world reload, server restart, chunk unload, dimension change and gate destruction with deterministic cleanup.

**Limits/performance:** Configure max active portals per player, max team anchors, max visible projection entities, max scars per dimension, max tracked echo frames, max temporary structures, max teleport hops, projectile redirects and particle budgets. Use spatial queries over loaded chunks, caps and server tick budgeting. Never permanently ticket whole distant chunk chains. Offthread work may calculate pure plans/snapshots ONLY; all world/entity mutations happen on the server thread. Benchmark 1, 5, 20 Planeswalkers plus nearby regiments; report MSPT, allocations, packet rate, entity count and memory. Degrade cosmetic effects before damaging simulation.

**Interaction examples requiring acceptance:** Anchors in or near protected claims; hostile Waygate frame pointing into a kingdom; siege in progress; a pet and regiment using a route; multiple portal loops; End/Nether locked progression; an underwater phase exit; critical-instability logout/login; exile of a boss, named villager, other player, protected NPC or tameable; parallel clones attacking; shift-clicked logistics stack; portal destroyed during transit; duplicate target packets; all are tested and safe.

**Exile/boss/PVP rules:** Do not remove bosses or players from combat by default. Exile on protected NPCs, players, or bosses requires clear configurable PVP/admin rules, brief maximum duration, safe return and no inventory duplication. No infinite imprisonment. Prefer local instanced temporary containment rather than actual chunk relocation when possible. Disable in protected safe zones.

## 9. Data contracts and implementation architecture

Suggested feature root under `com.bannerclaim.ascendancy.planeswalker` with small focused files/subpackages for catalog, progress, casting, effects, physics, anchor, gate, scars, the Between, research, minigames, networking, persistence, client bridge and rendering. Register into existing Ascendancy startup, ClassCatalog/Progress, choice UX and Unified Wheel according to the *current* source. Do not build a competing global event loop or second progression store. **Define authoritative JSON or Java records** with stable IDs for all nodes. Compile-time or audit validation must assert counts, unique IDs, correct ownership, three modifiers per skill, six tertiaries per modifier, effect handler references, icon/translation references, prerequisites, full packet coverage and no unreachable nodes. Avoid a single god-class with thousands of lines of switch branches.

Recommended identifiers: `planeswalker:<ascendancy>/<skill>/<modifier>/<tertiary>` in design data, mapped to the existing mod's safe storage/registry naming convention. Version stored data; migrate missing or old saves with safe defaults. Persist player choice/skills/active modifiers/tertiaries, resource meters, progression research, anchor permissions, anchor network, permanent discoveries and temporary-event lifecycle; send minimal incremental sync rather than full giant state every tick. Client assets under `assets/bannerclaim`, Ledger pages under existing `web-ledger`, localized strings in `lang`, server-safe validators and tests under existing audit/test conventions.

**Networking:** request_cast(skillId, predictedAim), request_configure_modifier, request_unlock_node, request_start/step/submit_minigame, request_anchor_link, request_travel, request_anchor_acl; response includes server result and minimal state delta. Render FX with small packets containing dimension/position/style/duration and bounded seeds; never let a packet authorize a protected teleport. Support dedicated server with no client classes loaded.

**Config:** data-driven skill costs, cooldowns, durations, max targets, PvP applicability, portal sizes, instability coefficients, entity caps, anchor limits, scar frequency, minigame difficulty, Between ratio, travel requirements and claim integration policy. Provide server defaults and operator overrides, with comments. Do not allow config to nullify safety checks.

## 10. Delivery order, checkpoints and definition of done

**Phase 0 — reconnaissance:** Inspect the actual `main` head and registry patterns. Produce a dependency map and test matrix. Make a new bounded feature branch; don't push experimental changes straight to `main`. Add a dated design/implementation change record. Identify and preserve every touched save key, packet ID and Ledger integration. Compile baseline first; report failures rather than attributing them to new code.

**Phase 1 — vertical slice:** Add Planeswalker class/Ascendancy choice, catalog validator, player persistence, HUD, charge/instability loop and one fully implemented Farstrider Rift Step including *three selectable modifiers and eighteen functioning tertiaries*, plus an anchor and the Alignment minigame. Verify server, client, logout/reload and actual in-game use.

**Phase 2 — world infrastructure:** Complete Anchors/Waygates/Atlas, Between registration, safe travel, Rift Predator, Reality Scars, and all five interactive minigames; integrate kingdom/claim/siege policy. Benchmark early and preserve the original world simulation behavior.

**Phase 3 — skill completion:** Implement all 25 base skills, 75 modifiers and 450 tertiary handlers by one specialization at a time, no placeholders. For each skill, deliver a unit/integration audit, visual/audio coverage, practical player scenario and explicit changed-file record. Verify actual effects under resource/cooldown and save-sync constraints.

**Phase 4 — cinematic polish:** Complete Astrolabe Ledger, branch animation, assets, models, SFX/particles, tutorial UX, accessibility, regression fixes and performance budgets. Resolve visual/control interactions with other Ascensions and the unified wheel.

**Phase 5 — release audit:** Run `python tools/fetch_build_dependencies.py` if needed, then `./gradlew --no-configuration-cache --no-daemon clean build` (or `gradlew.bat` on Windows), existing audit suites, new `auditPlaneswalkerCatalog`, `auditPlaneswalkerSafety`, `auditPlaneswalkerProgression`, `auditPlaneswalkerTravel`, `auditPlaneswalkerMinigames` and targeted manual single-player and dedicated-server/multiplayer checklists. If a tool/runtime cannot run real in-game tests, explicitly label them unverified; don't invent passing results. Include performance comparisons and older-save compatibility. Only call the work finished when actual runtime validation is done. Preserve source-backed JAR provenance and hashes.

**GitHub/reversibility:** One coherent PR per milestone; reference each PR and test result in dated `docs/change-records/` with owner request, code/assets touched, before-after, test evidence, migration implications and rollback method. Merge to `main` only after applicable checks pass and verify landed SHA. Preserve history for future targeted removal. Keep old save compatibility and avoid deleting historical recovery sources. Do **not** represent an unmerged branch, ZIP or externally supplied JAR as merged source.

**Do not stop at a design essay.** After reconnaissance, execute Phase 1 in actual code, run real checks, document evidence, then continue bounded milestones within available context and tools. On each report state (a) what is implemented, (b) exactly what remains, (c) branch/PR/commit, (d) what tests truly ran, and (e) the next independently verifiable step. If blocked, leave the source in a clean recoverable state, never claim the full 450 nodes or minigames are working when only catalog entries/UI placeholders exist.

## 11. Completion matrix (fill with evidence; not promises)

| Gate | Required evidence | Status |
|---|---|---|
| Source parity | Built from current `main`; no regressions of existing Realmforge systems | Not started |
| Content counts | Exactly 5/25/75/450; stable IDs; no blank handlers | Not started |
| Functional skills | 25 real bases; 75 distinct mods; 450 real tertiary effects | Not started |
| World systems | Placeable anchors, safe links, Atlas, Between, anomalies, predators | Not started |
| Progression | Discoverable quest, five studies, rituals, specialization, respec | Not started |
| Ledger | Animated astrolabe; navigable 5/25/75/450 graph; server-validated unlocks | Not started |
| Minigames | Five genuinely playable and validated games | Not started |
| Assets | Models/animations/VFX/SFX/HUD and visual QA | Not started |
| Safety | Claims/sieges/NPCs/PVP/world border/dupe/cleanup | Not started |
| Reliability | Build, audits, old saves, real-world tests, multiplayer tests | Not started |
| Traceability | Branch, PRs, dated records, artifact hash, `main` verification | Not started |
