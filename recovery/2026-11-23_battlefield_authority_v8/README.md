# Realmforge v8 — Battlefield Authority and NPC Movement

Date: 2026-11-23. Target: Minecraft 1.21.1 / NeoForge.

**Binary update to the user's exact uploaded v7 JAR**, not a clean Gradle release from the current GitHub source tree. The repository still does not have source parity with the uploaded experimental v7 binary.

Baseline: `realmforge-v7-xaero-command-parity-EXPERIMENTAL.jar` (SHA-256 `ad45930661c1aa21de43b29ff05965168411930f1a0de586c6936e5fda37a78a`).

Output: `realmforge-v8-battlefield-authority-EXPERIMENTAL.jar` (SHA-256 `5958ea11ef7d2c0b7b8fbb4badd6e5d33d02b29eddbabce5215587a1c8eace4f`).

Full patch scripts, ABI test stubs, verification, and changed binary class files are in the conversation attachment `realmforge-v8-battlefield-authority-SOURCE-AND-PATCH.zip`.

## Exact change inventory

Existing class files modified:
- `BF8NativeCommander.class`: production default changed from property opt-in to enabled unless explicitly disabled by `-Drealmforge.battlefieldCommander=false`; in-game toggle remains available.
- `NpcKingdomManager.class`: update actual physical soldier coordinates even while engaged outside central field controller; do not let `engaged` alone suppress that regiment's ordinary physical march; retain HOLD, siege objective, and normal battlefield precedence. Visible neutral NPC regiment entries now qualify for Commander View within server's 256-block roster range; mark relation neutral (3), with commandable=false; prefer generated heraldry identity with existing fallback.
- `RegimentLabClient.class`: ordinary and shader-safe banner ranges both 256 blocks (instead of 128).

Added `CommanderDefaultsV8.class`, `NpcBannerVisualV8.class`. Sources are in this recovery folder.

The existing `SiegeSpatialPolicy.haltNpc` virtual claim guard explicitly checks `p.deployed` and returns false for physical regiments. It is preserved, not removed.

## Verification

- 9 default-on/off configuration unit assertions.
- 6 heraldry fallback/neutral classification assertions.
- 7 ASM source-contract checks.
- 647 methods passed ASM BasicVerifier in five changed/added classes.
- Full output archive CRC passed.
- Exactly three old files changed and two new files added; all remaining **2,868** JAR entries retain identical decompressed contents.
- Independent rebuild from the source ZIP reproduced all 2,873 output JAR entry contents exactly.

**Minecraft client/server launch, real combat, shader rendering, physical navigation, and multiplayer visibility were not runtime tested.**

## Design boundary / unimplemented

This is a targeted fix of the immediate commander and combat handoff defects. It does not yet add persistent universal virtual NPC battalions, automatic field-to-siege conversion, or new per-regiment idle diagnostics. An overlapping field battle should only become siege-linked when a qualifying hostile army has a real assault objective, avoiding duplicate field/siege controllers and unnecessary sieges during neutral, allied, relief or retreat operations.

For testing, back up the world and replace v7 with v8 (same mod on client and server). Use `/bannerclaimpatrol fieldorders`, `/bannerclaimpatrol battlezones`, `/bannerai status` and confirm actual hostile diplomatic relations. Test both world-claim access by physical units and NPC flags/heraldry in Commander View. Report latest.log if anything remains idle.
