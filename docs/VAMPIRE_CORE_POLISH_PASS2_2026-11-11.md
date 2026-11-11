# Vampire core polish — pass 2

**Branch:** `feature/vampire-core-polish-pass1-2026-11-11` / draft PR #41. Main remains unchanged.

## Visual direction

The 15 original core Vampire skills retain five discipline identities rather than turning into
generic red potion buffs. All sprites are translucent 64px pixel art with gothic silhouette
and layered glyph highlights. Sprite atlas: `assets/bannerclaim/textures/entity/vampire_vfx_atlas.png`
(8 cells, 512×64). Bat sprites: `vampire_bat_swarm.png` (4 cells, 256×64).
The existing 14-bat billboard renderer now uses the colored 64px wing poses.

- **Predation:** fang/diamond brands, scarlet impact spirals, a visible quarry crown.
- **Domination:** violet/gold eye, hypnotic rings, pale face mask, puppet iris/tether.
- **Bloodcraft:** red-gold sigils following enemies, physical blood ribbons, rupturing heart.
- **Monstrosity:** smoky cinders, kinetic slam rings, thrown-entity impact bursts.
- **Shadow:** violet anchored seal, six soft moving fog billboards, gray smoke trail.

The server only emits validated short-lived particle geometries and effect ids; the client
renders one shared atlas, not tracked effect entities. Sprites refresh in bounded pulses and
expire on disconnect or timeout. Particle density and network tracking must be reviewed in
large multiplayer battles.

## Behavior work

1. Predator's Leap now has a visible launch and landing shock cue; landing damage remains
   validated hostile-only and Ricochet still requires a hit.
2. Hunter's Brand now keeps a visible crown over marked prey during its lifetime.
3. Mesmerize refuses non-hostile animals and actually stops target navigation/aggro briefly.
4. Borrowed Face keeps its break-on-hit, mob memory suppression and ghost mask effect;
   **not a cloned NPC skin**.
5. Body Possession retains vulnerable real body/camera steering and shows a mind tether.
6. Blood Drain restricts tether start to enemies and draws actual pulse/continuous vein FX.
7. Blood Sigils maintains a live target-attached rune and slows nearby hostiles that
   enter its short vicinity, not just its original cast particles.
8. Heart Rupture displays a red shock emblem and imposes 30 ticks of recovery
   slowness/weakness on the caster.
9. Monstrous Strength has lift/hold/toss/impact FX; carry mechanics remain unchanged.
10. Bloodrush has an animated cinder/smoke wake in addition to steerable momentum.
11. Mist Form becomes a 6-layer visible fog cluster instead of just invisibility
    on the player's model; movement speed, resistance, weakness and finite life remain.
12. Shadow Anchor has a persistent rune and a return effect. **Uninvited** and
    **Misdirection** affect enemies at the actual departure point; Echo Guard affects
    enemies around arrival.

## Validation

- New pure Java/asset audit: `./gradlew auditVampireVisualAuditTest`.
- Complete NeoForge build/in-game multiplayer tests have **not** been run by the assistant.
- For Windows PowerShell after checking out this feature branch:
  `./gradlew.bat clean build`.
- In game, verify camera restoration after possession/damage/logout, mist duration/armor
  concealment and first-person hands, enemy targeting vs allies, sigil expiry after death,
  shadow anchor collision/range, Bloodrush collisions, and all textures with Iris enabled.
- Do not merge without a clean full build and a client/server regression session.
