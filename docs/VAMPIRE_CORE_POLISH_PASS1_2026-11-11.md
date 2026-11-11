# Vampire core polish — Pass 1 (November 11, 2026)

Scope: **Bat Form, Graveguard, Blood Scent** only. The other twelve shared core powers and all fifteen Ascendancy-only skills are out of scope. This branch is not a verified binary release.

## Changes

- **Bat Form:** removes the spawned vanilla bat avatar and its Levitation / Slow Falling movement hack. A server-controlled flight state uses sanitized WASD, Jump and Sneak input and no-gravity motion, synced to the client for prediction. The player remains the real hurtbox. The client renders fourteen billboards from a four-frame 2D bat atlas, hides the transformed player and first-person hands, and updates nearby observers from a server heartbeat. Recast to end; Sneak into the ground for the Night Dive modifier. Echo Locator scans nearby hostile mobs through walls while flying.
- **Graveguard:** while braced on the ground and close to the cast origin, the damage-pre event reduces hostile health damage to 60% of its ordinary value. Moving or leaving the ground cancels the benefit. Countercharge/Groundbreaker remain reactive; visuals persist while holding the guard.
- **Blood Scent:** the pulse senses wounded hostiles through walls (health below 90%, not just any nearby hostile), reveals them, and refuses to spend blood or start a cooldown without a qualifying target.

## Regression checks

`./gradlew auditBatFlightPhysicsTest auditVampireCorePolishTest` — pure Java, no Minecraft needed. Both tasks are dependencies of `check` (and therefore `build`).

## In-game verification still required

1. Build Java 21 / NeoForge 1.21.1 from this branch with `./gradlew clean build`. Keep only one Realmforge jar in the mods folder and back up a test world.
2. Unlock Bat Form. Check first- and third-person rendering, equipment/hand concealment, 14 independent animated bats, multiplayer observer visibility, movement in all directions, up/down, ceiling collision, wall collision, Sneak landing, recast, expiry, logout and dimension change. Confirm real player hurtbox can still take damage, and previous no-gravity / flight permissions are restored.
3. Test Night Dive on a hostile group at touchdown with its modifier selected. Test Echo Locator with hostiles behind solid walls, and Decoy Flock with enemies targeting the vampire.
4. Unlock Graveguard. Compare identical hostile hits while braced vs moving, airborne, after expiry, and from allied/non-hostile entities. Confirm moving immediately cancels mitigation and Groundbreaker needs an actual blocked hit.
5. Unlock Blood Scent. Cast with no enemies, with only full-health enemies, with one 95%-health enemy, and one 50%-health enemy hidden behind terrain. The first three must not spend blood; the fourth must glow and start cooldown.
6. Check a normal game session with Iris, Sodium/Embeddium, player equipment, multiple transformed vampires, and other movement mods. Verify no fly-kick or rubber-banding and no leaked sprites after relog.

## Known limitations

- Static source review and standalone math tests do not prove Minecraft rendering and flight behavior. The full NeoForge build and integrated gameplay tests are pending.
- This is the first movement/visual polish pass; dedicated sound design, animation ease curves, camera motion, accessibility options and comprehensive GameTests remain later work.
