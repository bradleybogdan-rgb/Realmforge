# Vampire modifier revision — Predator's Leap and Bat Form

Scope: NeoForge 1.21.1, five requested modifiers only. No new ability nodes, no world-block damage, no PvP or friendly knockback. Code is on the Vampire polish feature branch pending an in-game build.

## Predator's Leap

- **Wall Latch:** While airborne and touching a wall, keep Sneak pressed to hang indefinitely. Release Sneak to drop normally; this no longer launches a free wall-jump. The cooldown for Predator's Leap continues while latched, so recast Leap once it has recovered. Casting Leap releases the grip and briefly suppresses grabbing the same wall again. Requires owning Wall Latch; does not consume blood while holding.
- **Rebound Predator:** A successful physical contact hit during a leap immediately resets the leap cooldown. It does **not** add an upward bounce, steering boost, or additional leap. The next Leap cast still pays normal blood.
- **Target Pounce:** No homing/auto-aim. An actual direct leap collision that damages a hostile pins it in place for 20 ticks. Control tiers increase the pin by 2 ticks per rank (up to 28). Anchoring is server-owned; mob navigation stops during the hold.
- The Duration tertiary increases the allowable leap impact/contact window by 10% per rank rather than extending a grip that is now indefinite.
- The base hostile-only landing impact remains, but a mob already hit in the air cannot receive duplicate damage from the same leap's landing event.

## Bat Form

- **Night Dive:** With the modifier purchased, press Sneak midair after the opening transformation frames to commit to a fast downward dive. Releasing Sneak cannot cancel it. Downward speed starts at 1.45 blocks/tick and is bounded at 2.15. On confirmed ground/vertical impact the form ends and sends a server-authorized visual burst packet.
- **Landing visual:** A 20-bat, 25-tick scatter of the same hand-painted vampire sprites, three crimson shockwave rings, an explosion of 105 particles using the block directly beneath the impact, and dust/poof particles. Terrain remains unchanged. Nearby clients receive the same scatter event.
- **Shockwave:** Hostile living entities within 5.5 horizontal blocks and 3 vertical blocks, and visible to the player, are knocked strongly away (1.9 base horizontal impulse near center). The Force tertiary increases push by 5% per rank. No PvP, allied or pet knockback.
- **Decoy Flock:** Transforming into Bat Form with this modifier makes mobs drop existing targets. For 20 ticks, target-change events reject newly acquiring the caster. Control tiers add 2 ticks per rank (up to 28). This is targeting immunity, not damage invulnerability.

## Verification

The Gradle `check` task now includes `auditVampireMovementModifiersTest` and `auditVampireModifierIntegrationAudit`. Pure-Java rules also passed 31 local assertions; source wiring was inspected separately. Full NeoForge compile and in-game behavior still require local validation.

**Manual acceptance tests:**
1. Leap onto a vertical wall, hold Sneak beyond 60 seconds and verify no sliding or blood drain. Release Sneak and confirm there is no automatic jump. Wait for Leap cooldown, then cast it directly from the wall.
2. With Rebound Predator, collide airborne with one hostile. Confirm the next leap can be cast immediately, but still pays blood. Confirm landing without contact does not reset it.
3. With Target Pounce, leap past a target without collision and verify no auto steering. Hit it directly and verify 1.0 second pin, then 1.4 seconds at Control rank 4. Confirm it works on a real multiplayer server.
4. With Night Dive, trigger Sneak from several blocks above the ground. Confirm rapid acceleration, bat scatter, matching ground-block debris, a large radial knockback pulse, and no blocks destroyed.
5. With Decoy Flock, transform near mobs actively targeting you. Confirm their targets clear and cannot reacquire for 1.0 second (1.4 seconds with Control rank 4), then normal AI resumes. Verify other players still see the bat-swarm visuals.
6. Repeat tests with Iris shaders enabled to inspect transparency and particle visibility, and test in a dedicated server to rule out client-only dependency leaks.
