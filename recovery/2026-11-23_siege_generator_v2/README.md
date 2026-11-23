# Realmforge physical siege generator v2 — source-recovery record
Date: 2026-11-23
Status: **experimental binary patch**, not a clean source build or Minecraft runtime test.

## User goal
Extend the existing **REALMFORGE / CUSTOM BATTLEFIELD TEST** GUI with a
**Battle type: FIELD / Battle type: SIEGE** selection.
- Field battle must retain existing semantics.
- Siege mode: Army A = defenders inside the defensive line; Army B = attackers outside.
- Use the existing army roster selection, spawning, targeting, and commander system.
- Do not change the virtual kingdom siege simulation.

## Exact binary provenance
Base JAR (uploaded user version, then prior rally update):
`realmforge-physical-siege-rally-v1-EXPERIMENTAL.jar`
Output:
`realmforge-physical-siege-generator-v2-EXPERIMENTAL.jar`
Output SHA-256:
`3dacab3fccfed29879a81b35e20ffe5fa76dc111de271e02d91316e8dee4df4d`

4 changed/new .class files, all under `com/bannerclaim/`:
- **Modified:** `RealmforgeSimulatorScreen.class` — adds per-screen boolean `siegeMode`, a toggle next to the spectator/player-side selection, context-sensitive subtitles/team labels, and encoded mode at submit.
- **Modified:** `RealmforgeSimulator.class` — decodes distance for all existing validation, selects siege-specific placement, and after each regiment spawns calls the original BannerAI HOLD behavior for Army A; Army B retains existing offensive behavior.
- **Added:** `SiegeSimulatorMode.class` — pure helper (except existing BannerAI call on deployment). Source retained next to this note.
- **Added:** `SiegeBattleTypePress.class` — straightforward Button.OnPress callback to toggle `screen.toggleSiegeMode()`.

No existing resource, schematic, NBT or other class changed.
The prior `SiegePhysicalDoctrine` rally patch remains present.

## Network/protocol detail
The existing `RealmforgeSimulatorBattlePayload` packet layout is preserved.
The `distance` integer is encoded as **distance+256** in siege mode (normal
valid distance 24..160, siege encoded 280..416). This is decoded before all
existing distance and roster validation on the server. This is a **paired
client-server mod version change**: players must run the same updated JAR as
the server; mixed versions are unsupported.
Do not change the player-side string to carry a mode because
`BF9ArcaneWardRules.side(...)` normalizes it on the packet codec.

## Physical placement
For siege tests, stand at the outer gate/wall and **face outward**:
- Army A spawns 18, 31, or 44 blocks **behind** the player depending on regiment row, with 13-block lateral group spacing.
- Army B spawns at max(32, distance/2) + 0, 13, or 26 blocks **ahead** of the player, with 21-block lateral group spacing.
- Both armies retain the existing 10-slot regiment editor and loading/border validation.
- The original battlefield layout is called unchanged when FIELD is selected.

## What this is *not*
- No new castle/hold is generated.
- No automatic red siege flag, live KOTH meter, chunk-capture progression, protected-wall removal, assault corridor, or restoration is initiated by the simulator. These require a proper, persistent simulation fixture and snapshot/rollback design.
- Army A HOLD behavior is applied to registered BannerAI groups after physical spawn; minecraft runtime behavior has **not** yet been tested.
- The existing normal NPC siege system remains separate.

## Validation completed
- 6,030 pure-Java tests for field/siege distance encoding, positioning, and
  rotated headings passed.
- ASM structural bytecode parsing passed for all four modified/added classes.
- Archive CRC validation passed. 2 old classes changed; 2 classes added;
  all other entries byte-for-byte retained.
- **Not completed:** in-game UI launch, unit spawns, actual combat simulation,
  dedicated server test.

## Recovery into source
GitHub `main` currently does not contain source files for the specific
uploaded version's `RealmforgeSimulator.java` /
`RealmforgeSimulatorScreen.java`.
Therefore only source helper and patch contract are stored in this recovery
directory; **do not** claim full-source parity or blindly replace the existing
older source modules.
To implement in clean recovered source: add the helper to its normal package;
introduce the screen toggle, encoder and headers; add simulator decode,
siege-layout and Army-A HOLD call at the equivalent hooks. Remove the helper
from recovery once the exact source parity has been restored and the clean
NeoForge build passes.

## Next test
In a backed-up test world, with the modified JAR on both client and server:
open the existing Realmforge battlefield simulator; select SIEGE; stand at
an existing castle gate facing outside; configure two kingdoms and army
rosters; start. Confirm A spawns behind the player and holds its approach,
B spawns outside and engages, field mode remains unchanged, and no world
blocks are modified. Clear spawned armies through the existing test controls.
