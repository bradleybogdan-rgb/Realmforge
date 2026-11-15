REALMFORGE DRAGON BREATH FX - SMALL PATCH KIT
===========================================

Why this exists: the full patched 126 MB JAR may fail to download in ChatGPT.
This small kit changes only four compiled class entries in the original JAR.

WHAT YOU NEED
- The original file: realmforge-1.6.2-dragonborn.18.jar
- Windows PowerShell 5.1 or newer (included in Windows)
- No internet required

INSTRUCTIONS
1. Right-click this ZIP and choose Extract All.
2. COPY your original realmforge-1.6.2-dragonborn.18.jar into the extracted folder
   beside APPLY_PATCH.bat and apply_patch.ps1.
3. Double-click APPLY_PATCH.bat. The window will show progress and the result.
4. If successful, a NEW file appears:
   realmforge-1.6.2-dragonborn.18-firebreath-fx-patch.jar
5. Back up the old mod, REMOVE it from your Minecraft mods folder, and put the
   newly generated patched JAR there. Never load both JARs at once.
6. Test dragon breath in-game. Rendering and compatibility were not verified
   by running a Minecraft client in this environment.

The script checks the original JAR SHA256 before changing anything and verifies
all four class hashes in the new JAR. It does not alter or delete the original.
Original JAR SHA256: EDD5FE603A56CF0A76A4057DBE035214C23396B823C25504AB82D2D2B491CA82

Only entries patched:
  com/bannerclaim/ascendancy/dragonborn/DragonBreathEffects$Plume.class
  com/bannerclaim/ascendancy/dragonborn/DragonBreathEffects.class
  com/bannerclaim/ascendancy/dragonborn/DragonBreathEmbers.class
  com/bannerclaim/ascendancy/dragonborn/DragonBreathHazards.class
