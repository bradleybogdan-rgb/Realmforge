REALMFORGE V14 — DRAGON 8-CHUNK TARGET DETECTION
==================================================

This patch increases automated dragon HUNT target-acquisition range from
72 blocks to 128 blocks (8 chunks). The hunt anchor leash is updated from
126 blocks to 128 blocks for consistent target handling. Target searching
continues every 10 ticks and uses only entities currently loaded on the server.

NOT CHANGED: explicit attack orders, eligibility/alliance rules, hunt-mode
preferences, breath or melee attack range, damage, attack cadence, dragon size,
collision boxes, fire particle artwork, dynamic lighting and all other gameplay.

INSTALLATION (Windows)
1. Extract the zip into a folder.
2. Copy this file into the extracted folder:
   realmforge-1.6.2-dragonborn.18-two-form-breath-v13.jar
3. Double-click APPLY_PATCH.bat.
4. It creates realmforge-1.6.2-dragonborn.18-eight-chunk-target-detection-v14.jar.
5. Back up your installation and install only the generated V14 JAR in mods.
6. In multiplayer, use matching Realmforge versions on server and client.

The patcher will reject any source JAR that is not the exact V13 version.
Expected input SHA256: 785824EEEAA8E273C8CF3BA5CE3D12394C18DBDCF5B38CDAF0AF2C4CF7004687

NOTE: The larger detection box may increase entity scanning cost when many
simultaneous dragons are actively hunting. It does not force chunk loading.

VERIFICATION: Static bytecode checks and JAR integrity/diff passed. Not tested
in Minecraft. Check target acquisition at 100–128 blocks in a loaded area.
