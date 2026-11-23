# Physical Siege AI — rally priority v1 (experimental)
Date: 2026-11-23

## Scope of this patch
The existing NPC physical-siege integration was steering each participating BannerAI company to the exact red flag coordinates. This update gives each physical NPC regiment a stable rally anchor **within** the existing KOTH area, slightly back from the flag, so troops can hold ground and contest without rushing into castle walls.

- The existing ClaimEvents flag-control meter and defender/attacker allegiance counting are unchanged.
- Melee-heavy regiments stage about 13 blocks behind the flag.
- Ranged-heavy regiments stage about 19 blocks back, and terrain-destructive artillery about 22 blocks back.
- Positions are deterministic per regiment and clamped to within 23 blocks of the flag on each horizontal axis.
- Siege damage, pathfinding, individual combat AI and simulated/virtual sieges are **not** changed.
- The positioning policy is pure Java and can be tested without launching Minecraft.

## Uploaded JAR provenance
Derived from user-uploaded `realmforge-1.6.2-dragonborn.18-holdcatalogue.2-bf11.8-locomotion-hardening(1).jar`.
The downloadable patch is named `realmforge-physical-siege-rally-v1-EXPERIMENTAL.jar`.
The supplied JAR contains code that is not yet fully represented by GitHub main. The repository source edits preserve this one feature; they **do not** prove complete source parity with the uploaded JAR.

## Validation
Pure geometry harness passed several hundred direction/role cases (null safety, KOTH bounds, deterministic anchors, and ranged staging behind infantry).
Modified JAR archive CRC check passed. Bytecode inspection confirmed the existing NPC physical siege caller invokes `SiegePhysicalDoctrine.staging`.
**Not tested:** Minecraft client/server launch, physical siege gameplay, release JAR rebuild from GitHub.

## Not yet implemented
1. Dynamic inward next-chunk selection based on real KOTH wins (instead of virtual progress projection).
2. Non-destructive assault corridor construction through walls/moats.
3. Durable before-siege rollback, preserving full block states, block entities, inventories, fluids, and preventing duplicated drops.
4. Siege-specific destructive-artillery enemy detection through cover, while preserving normal ballista/arrow LOS.
5. Defender tactical holding, shieldscreen priorities and siege-specific formation behavior.
6. Integrated RegimentLab siege tests, restart/crash recovery and runtime profiling.

Do not enable terrain editing until the exact restoration and anti-duplication path has passed runtime tests. Never ship this patch as a complete siege AI system.
