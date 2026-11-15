REALMFORGE DRAGON BREATH V6 - HIGH-DENSITY GOLD CORE / FLOW / ALPHA UPDATE

THIS KIT REQUIRES V5. IT WILL NOT PATCH V4, V3 OR ORIGINAL DRAGONBORN.18.

Windows installation:
1. Right-click the ZIP and choose Extract All.
2. Copy realmforge-1.6.2-dragonborn.18-firebreath-impact-v5.jar into the extracted
   folder beside APPLY_PATCH.bat.
3. Double-click APPLY_PATCH.bat. It verifies the V5 JAR and patch file hashes.
4. It creates realmforge-1.6.2-dragonborn.18-firebreath-v6.jar in the same folder.
5. Back up and remove the previous Realmforge JAR from mods and install ONLY V6.
6. Test in NeoForge Minecraft 1.21.1. Keep a backup of your known-working V5.

Changes:
* Bright, predominantly golden core (roughly 63% of emitted main-stream particles)
  with amber middle and thinner red outer turbulence.
* 3 existing flame sprites converted to neutral-luminance RGB with shape-aware alpha:
  dense opaque burning centers, translucent feathered silhouette edges.
* Core launches near 3.6-3.9 blocks/tick, outer lanes slower, age-dependent drag.
* New particle flow inherits a small amount of dragon motion for subtle curved tails.
* Multiple asynchronous stream emission phases remain; dense particles retained.
* Fullbright light highlights at muzzle and along arrived stream. This is visual
  glow, NOT true dynamic world or block lighting; no blocks are placed for lighting.
* V5 damage timing, delayed impact splash, ground-fire patches and ember fall are
  preserved. No changes to damage values, duration, world block effects, or frost.

Headless Java tests & JAR entry checks passed. Minecraft runtime and shader tests
were not possible here. V6 differs from V5 by exactly seven ZIP entries.
