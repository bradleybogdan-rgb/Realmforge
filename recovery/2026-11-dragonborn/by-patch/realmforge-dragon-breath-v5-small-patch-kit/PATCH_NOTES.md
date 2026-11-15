# Dragon breath V5 – implementation and limitations

Source binary: user-provided Realmforge 1.6.2 Dragonborn.18, with V4 flight-emission patch applied.
The private GitHub main branch does not include matching Dragonborn.18 full source;
this is a targeted compiled-JAR patch and does not update GitHub.

**Confirmed previous mismatch:** `DragonCompanionCombat.channel` applied server raycast hits
and deposited `DragonBreathHazards` patches on the first channel frame, while
V4 client-side `DragonBreathFlowV4.emit` launched particles near the mouth at
3.2–3.85 blocks/tick. The old client `DragonBreathEffects.spill` also appeared
immediately when a ray intersected terrain.

**V5:** Client `DragonBreathFlowV5.emit` calls V4's emitter, then adds 3 irregular
golden fill lanes, roughly 8 extra particles/tick. Fire sprites use softened
alpha fringes; **this is not a true additive render pass**. On the server,
`DragonBreathV5Timing.extendEnd` estimates travel from mouth to first raycast
surface (approximately 3.2 blocks/tick plus one tick buffer), freezes the
calculated delay per dragon cast in a weak map, and extends the FIRE channel
duration by 2–18 ticks so the existing 12-tick damage-pulse count is maintained.
`DragonBreathV5Timing.pulseAge` shifts only FIRE channel ticks; all other
breath kinds preserve cadence. On the client, `DragonBreathV5Impact.spillOnArrival`
skips ground burst until `visualBreathTicks` reaches its travel-delay threshold.

**Limitations:** Approximate synchronization, because the server raycast remains
hit-scan at each delayed pulse rather than a simulated moving collision volume.
For targets moving rapidly, for steep/irregular terrain, or with network lag,
the visual contact and damage can differ by a few ticks. Stronger synchronization
would require authoritative breath-projectile positions/payloads with collision
sweeps and impact timestamp networking. The extra delay also lengthens visual
breath channel duration; original per-pulse damage and number of pulses preserved.

**Verification:** Class method descriptors, headless travel/pulse tests, JAR
CRC/integrity, and exact replacement entry SHA256 hashes. No live Minecraft
runtime test has been performed.
