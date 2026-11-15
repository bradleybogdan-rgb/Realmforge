REALMFORGE 1.6.2 DRAGONBORN.18 - DOUBLE-SIZE DRAGONS (V7)
========================================================

THIS PATCH REQUIRES THE EXACT V6 JAR. Other versions are rejected by SHA256.

WINDOWS INSTALLATION
1. Extract all contents of this ZIP to a folder.
2. Copy realmforge-1.6.2-dragonborn.18-firebreath-v6.jar into that folder,
   next to APPLY_PATCH.bat and apply_patch.ps1.
3. Double-click APPLY_PATCH.bat and check for the SUCCESS message.
4. The script creates realmforge-1.6.2-dragonborn.18-firebreath-v6-double-size-v7.jar.
5. Back up your world and existing V6 mod JAR. Remove V6 from the Minecraft mods
   folder and install ONLY the new V7 JAR. Do not install multiple Realmforge versions.
6. If this is a multiplayer world, use the same V7 version on server and clients.

CHANGES
* All four DragonCompanion growth-stage dimensions doubled in WIDTH and HEIGHT.
  Stage 0: 0.55 x 0.65 -> 1.10 x 1.30 blocks
  Stage 1: 0.78 x 0.90 -> 1.56 x 1.80 blocks
  Stage 2: 0.91 x 1.10 -> 1.82 x 2.20 blocks
  Stage 3: 1.35 x 1.50 -> 2.70 x 3.00 blocks
* Registered DragonCompanion EntityType dimensions doubled for initial spawn.
* All 3 model/appearance paths scaled uniformly 2x (including hatchling and
  optional Survival Dragon model). Render shadow radius doubled.
* Step height increased from 1 to 2 blocks to suit larger body.
* Minecraft melee reach, melee AI proximity and airborne bites naturally use
  the now doubled entity dimensions / bounding box. No damage boost added.
* Breath mouth uses eye height and bounding-box width automatically; it moves
  forward/up with the larger head. V6 fire visual and V5 impact timing preserved.

LIMITATIONS
* The Minecraft EntityType uses one overall AABB (axis-aligned collision box),
  not animated per-wing/tail/claw multipart colliders. Existing hit/collision
  box is doubled, but there is no new separate wing or claw collision body.
* Larger dragons may be blocked by previously passable spaces. Back up worlds.
* Tests here are headless class inspection + JAR integrity, NOT in-game rendering.

SOURCE V6 SHA256: EFB289AD507E63AD015E454E3BDC0FF1FFFA4753A1C41C7800BECE8419F40367
EXPECTED V7 SHA256 (prebuilt package): C1C95BD19E2051136AF2A1F8537A054E1812E61A538F90677F21ADEA8ED51581
The local PowerShell patcher's JAR ZIP layout may differ but classes are
validated independently against these SHA256 checksums.
