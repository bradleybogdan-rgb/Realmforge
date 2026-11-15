# Realmforge Dragon Breath V16

Compiled on top of the V15 exact JAR, preserving 3x dragon models/hitboxes and the 128-block hunt radius.

- Forest: corrects POISON visual assignment, raises gas particle opacity and sprite-alpha masks.
- Sea: replaces storm gas jet with one custom-rendered connected lightning bolt. The custom mesh renders with the existing translucent particle atlas, no hard Photon2 dependency.
- Sea beam appears at full length immediately and increases in brightness, width, branching, and damage with channel time.
- Lightning impact and surface electrical decal use one reusable ground effect per dragon.
- Existing storm hazard system still applies shocks and slows for its normal 200-tick duration.
- Real dynamic-light integration retained, with nine moving anchors active at full beam length on the first tick.
- Fire visuals and other combat are unchanged.

## Limitations

- Real Minecraft/NeoForge rendering, shader behavior, and on-server gameplay have not been directly executed here.
- Beam is a custom connected mesh, not the Photon2 backend.
