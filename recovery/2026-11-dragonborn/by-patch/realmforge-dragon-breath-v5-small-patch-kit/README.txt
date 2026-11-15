REALMFORGE 1.6.2 DRAGON BREATH V5 — GOLDEN FLOW + ARRIVAL-SYNCED IMPACT
=========================================================================
INPUT: realmforge-1.6.2-dragonborn.18-firebreath-flow-v4.jar (V4 only)
OUTPUT: realmforge-1.6.2-dragonborn.18-firebreath-impact-v5.jar

HOW TO INSTALL (WINDOWS)
1. Extract this ZIP, then copy the V4 JAR into the extracted folder.
2. Double-click APPLY_PATCH.bat and check that it prints SUCCESS.
3. Backup and remove the V4 JAR from your Minecraft mods directory.
4. Put the newly generated V5 JAR in your mods directory. Do NOT use both.
5. Test dragon fire with shaders on and off, and record FPS and impact timing.

CHANGES
- Keep V4's seven fast-traveling particle lanes, add three dense golden
  bridging streams with independent phase-modulated timings.
- Slightly feather the alpha edges of the three fire sprite textures.
- Delay FIRE-only server raycast-based hits and ground hazard deposits until
  the first particles have had time to reach the surface.
- Gate FIRE-only client ground-burst particles by the same travel-time model.
- Extend FIRE animation/channel by that delay to retain the original number
  of damage pulses (12-tick spacing). This extends the FIRE channel duration
  by 2–18 ticks depending on distance, while keeping damage per hit unchanged.
- Other breath kinds, hazard lifetime, base damage and raycast ranges unchanged.

VERIFY
- The script checks V4 binary class fingerprints, patch file SHA256 values,
  and all eight patched entries after creating the output.
- Headless Java simulation passed for arrival (near/far), FIRE pulse count,
  moving-aim stability, and nonfire invariance.
- JAR compression/entry validation passed here. Live NeoForge runtime, shaders,
  server/client synchronization and full modpack compatibility NOT yet tested.

V5 matches Dragonborn.18 V4 only. It cannot patch later Realmforge versions.
The source helper/ASM patch script is provided for audit and future reintegration.
