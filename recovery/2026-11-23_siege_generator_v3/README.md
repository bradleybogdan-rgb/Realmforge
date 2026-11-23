# Physical Siege Generator v3 — cultural hold selection (experimental, 2026-11-23)

## Goal and output

Extend the existing Custom Battlefield Test GUI introduced in siege generator v2 with two controls: Hold Culture (all 22 current cultures) and Hold Level (1–4). Army A remains the defensive side; Army B remains attacking. Use the **real bundled holding catalogue** and NpcHoldTower builder to materialize a temporary fortified battle arena rather than using a generic castle.

Output test JAR: `realmforge-physical-siege-cultural-holds-v3-EXPERIMENTAL.jar`
SHA-256: `e44087fbabb29485c41ce1d548bb443da65fdd55a864869da9464f1ab3ae9b9d`
Source and binary patch bundle: `realmforge-siege-cultural-holds-v3-SOURCE.zip` (provided as ChatGPT conversation attachment).

This is a **binary patch applied to the exact current user-uploaded Realmforge release**, not a claim of a clean compiled GitHub jar. The current source tree lacks matching Simulator.java/SimulatorScreen.java from the uploaded binary. Retain this recovery contract until the uploaded version is fully reconstructed.

## Implementation

The bundled CSV contains 264 validated .rfhold fixtures: 22 cultures x 4 levels x 3 variants. Level 4 designs can exceed 200 blocks in one axis. The GUI's new selectors transmit the culture index and level via a bounded integer marker in the existing simulator battle payload's distance VarInt, preserving the packet schema. The distance is decoded and validated before the usual battle-plan validation. Field battles retain original packet and layout semantics. Client and server MUST run the same new JAR.

During siege battle startup the server uses HoldingCatalogue.choose/get(culture, tier), creates a temporary Territory with a large enough footprint, and invokes NpcHoldTower.build. The existing builder refuses unloaded/unsafe footprints and existing protected block entities. The generated hold faces south and is located north of the player. Army A stages inside its southern entrance; Army B stages outside. Clearing test armies invokes NpcHoldTower.remove and attempts to restore the builder's original block states. A second generated hold is refused until the first one is explicitly cleared.

## Safety and feature boundary — important

- **Use only a backed-up, disposable test world**. The temporary arena changes actual blocks. Its recovery data is held in memory, so a crash or restart may strand the structure.
- The original NpcHoldTower restoration snapshot **does not guarantee lossless block-entity inventory/NBT restoration** or rollback of subsequent combat edits. Do not present it as full siege terrain rollback. Cleanup may refuse if containers are not empty.
- This adds a physical holding fixture. It does not create KOTH capture flags, ownership transfer, automatic assault corridors, destructive-artillery cover targeting or battlefield-damage journaling.
- In-game NeoForge client/server testing has NOT been performed. Larger holds require enough loaded chunks and may have significant placement cost. No runtime performance assurances are made.
- The first physical siege rally patch and v2 FIELD/SIEGE mode remain included in the JAR.

## Validation

- 422,239 pure Java selection, army staging, and mock lifecycle assertions passed.
- 264/264 bundled fixture files and their declared SHA-256 digests verified; 88 culture+level combinations covered.
- ASM BasicVerifier stack and control-flow analysis passed on 163 methods across six key classes.
- Output ZIP CRC validation passed: exactly 3 previously existing classes modified, 5 new classes added; other archive entries byte-for-byte retained.

## Change inventory

Existing classes patched: RealmforgeSimulatorScreen, RealmforgeSimulator, SiegeSimulatorMode.
New classes: SiegeHoldSelection, SiegeHoldArena, SiegeArenaGeometry, SiegeCulturePress, SiegeTierPress.

The three Java helpers are preserved in this recovery folder. The complete bytecode injection script, test stubs, fixtures verification procedure and executable tests are in the attached source bundle.

## In-game smoke test

Use NeoForge 1.21.1 with matching server/client mods, and load a disposable flat world with a large clear area. Open the existing Custom Battlefield Test screen, select SIEGE, cycle culture and level, configure Army A and B, and start. Observe the selected culture's hold to the north, A defending inside and B attacking outside. Clear test armies and verify that the original landscape is restored. For Level 3–4 check all arena chunks are loaded. Report any build, validation or cleanup message and latest.log.

## Follow-up needed before release

Restore exact simulator source from the uploaded build, compile a clean NeoForge release, add durable snapshot/rollback and server-restart recovery, integrate siege KOTH progression, and add in-game audit automation.
