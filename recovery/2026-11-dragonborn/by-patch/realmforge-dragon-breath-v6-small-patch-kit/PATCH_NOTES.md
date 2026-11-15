# Realmforge Dragon Breath V6 — Change and verification notes

Base: user-tested realmforge-1.6.2-dragonborn.18-firebreath-impact-v5.jar.
Changed entries: 1 original emitter class (only one invokestatic target replaced),
1 existing Plume particle class, 2 new V6 flow implementation classes,
3 shape-alpha + neutral RGB fire textures. No original V5 timing, impact, combat,
particle registration or hazard classes are changed. This is a binary update;
`DragonBreathEffects.java` in developer_source is a build-only skeleton, not
full production source. Test stubs are for headless verification only.

Golden core and time curves: around 63% gold, 25% amber and 13% red across a
headless 80-tick sample (count, not pixel coverage); no red values in pure-gold
palette. The flame atlas is neutral-luminance with alpha transparency derived
from existing shape detail rather than a uniform global transparency.

Curvature: particle velocities inherit a *small* clamped displacement and
heading-memory component from the dragon's previous client tick. Already emitted
particles remain ballistic; the shifting muzzle creates a natural sweeping trail.

Drag: core starts near 0.992 friction, then steps toward 0.968 as it ages;
amber/outer flames slow more quickly. V5 timing remains an approximation, so
first-hit visuals and damage may vary by 1-3 ticks during extreme turns.

Lighting: existing custom flames are fullbright. New local extra highlight
particles are fullbright visual proxies at mouth / reached stream positions.
This is not a block-light or deferred shader point-light implementation.
Environment lighting requires a compatible dynamic-light mod or render bridge.

Verification: Java 21 headless density/color, nonfire isolation, speed decay,
curvature checks, targeted ASM injection count, full JAR integrity, source/target
hashes and comparison of all unrelated original ZIP entry CRCs. No live NeoForge
client or shader test. Back up V5 before testing.
