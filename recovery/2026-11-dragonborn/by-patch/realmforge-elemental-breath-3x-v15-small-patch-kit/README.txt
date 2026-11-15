REALMFORGE V15 – WATER, POISON GAS, AND 3x DRAGON SCALE
======================================================

EXACT SOURCE FILE REQUIRED:
realmforge-1.6.2-dragonborn.18-eight-chunk-target-detection-v14.jar
SHA256: BF1177318D6ED3BCCA02E23AA3EB9DF4EE47F17C707202B6F8DDF54895945AF7

INSTALLATION (Windows)
1. Extract the ZIP completely.
2. Copy the V14 JAR above into the extracted folder.
3. Double-click APPLY_PATCH.bat and inspect the SUCCESS message.
4. It creates realmforge-1.6.2-dragonborn.18-elemental-breath-3x-v15.jar.
5. Back up your world. Remove V14 from your mods folder; install only V15.
6. For multiplayer use matching V15 on both server and client.

EFFECTS
- Forest dragon: 40-ish high-speed cyan/blue WATER particles per tick,
  water-spray edges, splash at contact and lower-intensity stream lighting.
- Sea dragon: 44-ish green POISON GAS particles per tick, wide turbulent
  clouds, ground-hugging impact mist and low-intensity dynamic lighting.
- Both effects emit at the mouth; collision effects wait until the visual front
  is near the surface. Travel-timed damage pulses are enabled for both breath
  kinds as they already were for FIRE.
- IMPORTANT: combat/damage TYPES remain unchanged. In the original V14 code,
  forest dragons use POISON gameplay and sea dragons use STORM gameplay.
  This release intentionally changes their visuals to match the user request;
  it does not swap poison and storm damage/status effects.
- All dragon growth stages scale to 3x original size rather than 2x.
  Adult collision width 4.05 blocks, height 4.50 blocks.
- Existing 8-chunk (128-block) hunting detection remains unchanged.
- Fire dragon particles, damage, textures and existing custom lighting preserved.

DYNAMIC LIGHTS
The optional LambDynamicLights hook still requires the compatible client mod.
Nine reusable light positions illuminate the nozzle, stream, impact and ground.
Water and gas use lower source luminance than fire. Shader support may vary.

LIMITATIONS
- Headless Java and bytecode/ZIP validation passed; actual Minecraft loading,
  animation, dynamic-light integration and combat require an in-game test.
- Physics uses Minecraft particles, not Photon2 connected geometry.
- One Minecraft entity axis-aligned collision box scales with body size; no
  new articulated wing/tail/claw collision volumes were added.
