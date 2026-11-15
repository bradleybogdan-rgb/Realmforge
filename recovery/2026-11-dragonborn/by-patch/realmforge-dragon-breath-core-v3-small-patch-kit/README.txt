REALMFORGE 1.6.2 DRAGON BREATH V3 - GOLD CORE FX PATCH
=====================================================

This small ZIP updates your dragon-fire visuals to use denser yellow/gold core flame,
less dominant red edge particles, and a more defined expanding cone.
All V2 ember fall/fizzle behavior, ground fire and impacts are preserved.

REQUIREMENTS
- Windows PowerShell 5.1 or newer, included in Windows
- ONE of these Realmforge JAR files copied beside APPLY_PATCH.bat:
    realmforge-1.6.2-dragonborn.18-firebreath-fx-patch-v2.jar
    realmforge-1.6.2-dragonborn.18.jar
- If both are present, the script uses V2 first.

INSTALLATION
1. Extract the ZIP (right-click > Extract All).
2. COPY one of the above compatible JARs into the extracted folder beside APPLY_PATCH.bat.
3. Double-click APPLY_PATCH.bat.
4. The script will create: realmforge-1.6.2-dragonborn.18-firebreath-core-v3.jar
5. Back up your current mod. REMOVE the previous Realmforge JAR from your mods folder.
6. Install the new V3 JAR, using the same version on client and server.
   Never load two versions at once.

The original file is not changed or deleted. The patch checks input SHA-256 and
checks the patched class hashes to ensure the expected binary files were installed.

WHAT CHANGED
- 3 core, 2 middle and 2 outer rendering lanes (from 1 core and 6 ring lanes)
- Directional visual lanes remain conical: tightly packed center, wider orange/red edges
- Core flame is yellow/gold for almost its entire lifetime
- Extra small white-gold particle per primary jet sample; thinner red particles
- Non-fire breaths and server combat logic are not changed

Tests: headless particle balance and beam geometry checks passed; full Minecraft
rendering and mod compatibility have not been tested in this environment.
