# Realmforge V13 — Full-body Inferno

Input: `realmforge-1.6.2-dragonborn.18-two-form-breath-v12.jar`
Output: `realmforge-1.6.2-dragonborn.18-two-form-breath-v13.jar`

## Changes
- `DragonBreathV12Continuity.class`: V5 rounded flame body travels under
  directional firebolts; denser pre-impact transition
- `DragonBreathV10Sprites.class`: visual-only `life=33` marker selects the old
  rounded V5 flame sprites for fast core body particles
- `DragonBreathLdlLighting$PointLight.class`: slight range extension for existing
  9 dynamic light anchors, helping illuminate terrain beneath the stream

No damage or dragon-size classes, textures, optional lighting initialization,
NeoForge mod metadata, or impact timing classes were changed.

## Limitations
- Not a Photon2 build, still uses Minecraft's particle renderer.
- Real shader and runtime light behavior must be verified in Minecraft.
