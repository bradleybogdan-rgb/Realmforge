REALMFORGE DRAGON BREATH V12 — CONTINUITY AND LIGHTS
===================================================

BASED ON: realmforge-1.6.2-dragonborn.18-two-form-breath-v11.jar

CHANGES
* Adds a supplemental, dense, high-speed fire-lance layer originating near the
  mouth to bridge visual gaps during travel (without pre-spawning the entire jet).
* Adds curling transition flames close to the actual block impact point.
* Uses transition artwork more often for slowing flames and consistently uses
  the mushroom bloom sprite for the main impact bursts.
* Expands LambDynamicLights from 2 stream anchors to 5 evenly spaced anchors,
  plus 1 mouth, 1 impact and 2 ground lights (up to 9 per active dragon).
* Continues to use the existing V10/V11 firebolt orientation, flame textures,
  rounded V5 ground flames, V5 damage timing, V7 doubled dragons and V9 lighting.
* No combat damage, targeting, entity boxes or gameplay timing changes.

DYNAMIC LIGHTS
World illumination requires compatible LambDynamicLights enabled on the client.
The lighting mod's compatibility with specific shader packs is not guaranteed;
fullbright flame sprites alone do not illuminate the world.

WINDOWS PATCH INSTALL
1. Extract this patch zip.
2. Copy your exact realmforge-1.6.2-dragonborn.18-two-form-breath-v11.jar into the extracted folder
   next to APPLY_PATCH.bat.
3. Double-click APPLY_PATCH.bat and look for SUCCESS.
4. A NEW JAR will appear: realmforge-1.6.2-dragonborn.18-two-form-breath-v12.jar
5. Remove the previous Realmforge JAR from the Minecraft mods folder.
   Install only the new V12 JAR (client and server versions must match).
6. Back up your world before testing.

REQUIRED INPUT SHA256: 549F16FCF81DA58160D740EE8C1896D5284EAA239DE2B9EA67883785F27A5820
PREBUILT V12 SHA256: 43021290F1B1C98DDB21D20694278CD966AEB1973194E3DE7D4422588C205F81

This installer copies rather than overwrites your original V11 JAR.
It verifies the original and the patch class checksums before modifying,
and validates patched class entries after writing.

VERIFICATION: headless Java and ASM tests + package diff passed.
Minecraft rendering / shader compatibility / FPS are not in-game verified.
