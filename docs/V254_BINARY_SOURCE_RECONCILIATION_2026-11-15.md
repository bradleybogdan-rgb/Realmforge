# Realmforge v25.4 binary/source reconciliation — 2026-11-15

This is the historical comparison against commit `216a60f`, before the v25.4 source import. For the active baseline and current results, see [the v25.4 source change record](change-records/2026-11-15-v254-source-baseline.md).

## Inputs
- Supplied binary: Realmforge-v25.4-Riverstone-Holds-L1-L4-Castle-Surface-TEST(1).jar (137,399,786 bytes)
- SHA-256: 57dd2e2a1ea3c53b31f9ca330f9dff3f482b3cd7f81847620b9dbf2dbe59f82a
- Binary mod metadata: 1.6.2-dragonborn.18
- GitHub main at audit: 216a60f677d6bc57da60c686cb0a7afb5118e786
- Source gradle.properties: 1.6.2-lich.5
- Prior Riverstone source port explicitly does NOT reconstruct all v25.4 binary Java changes; see docs/RIVERSTONE_HOLD_SCHEMATICS_2026-11-15.md

## Confirmed binary parity: four hold structures

All eight culture-specific resources in the JAR are byte-identical for each tier. The four universal Riverstone NBT files in GitHub are themselves byte-identical to the equivalent compressed NBT bytes in the JAR.

| Tier | Binary resource suffix | Source resource suffix | Matching Git blob SHA-1 |
| --- | --- | --- | --- |
| 1 | demon_tier1_outpost.nbt | riverstone_tier1_outpost.nbt | bbe6fb99c0855864bd3e430c20cf8c0b8a8c375f |
| 2 | demon_tier2_fort.nbt | riverstone_tier2_fort.nbt | 5f68b982521f26b07335383edf4341e7094625e5 |
| 3 | demon_tier3_castle.nbt | riverstone_tier3_keep.nbt | 86148804c69a0d202468222d7c291a12b57f2d23 |
| 4 | demon_tier4_citadel.nbt | riverstone_tier4_castle.nbt | def288c77f81e0d5cff84cf199c77e6017e13325 |

Identical structure assets do not imply identical placement code. The v25.4 class selects culture-specific names, while GitHub main now selects universal Riverstone names. Keep a protected copy of your world before testing upgrades or migration.

## Confirmed missing Java source

The JAR contains 885 compiled .class entries, including 428 top-level com/bannerclaim classes. At least **77** identifiable top-level classes in the binary lack matching Java source on GitHub main:

- **Command wheel and map (21):** WheelV22Quick, WheelV22Visual, UnifiedLedgerRequest, UnifiedWheelNet, UnifiedWheelInventory, UnifiedWheelScreen, UnifiedWheelActions, UnifiedWheelQuick, UnifiedWheelServer, V24MapFix, V24MapInput, V24MapMenu, V24Quiet, V24SingleSelect, V25RouteModes, V25WheelText, V251WheelLayout, V254PatrolMarker, V254TargetRules, V254TargetsClient, V254TargetsScreen.
- **Entire Dragonborn module (43):** CompanionBreath, DragonBreathHazards, DragonCodex, DragonGameTests, DragonJoint, DragonLosses, DragonMesh, DragonOrderWheel, DragonPackets, DragonPowers, DragonResearch, DragonSounds, DragonSurvivalBridge, DragonSurvivalCompanionScreens, DragonVisuals, DragonWarOrders, Dragonborn, HatchlingPose, HatchlingRenderer, SurvivalCompanion, SurvivalDragonModel, DragonBreathEmbers, DragonBreathLayers, DragonBreathFlowV4, DragonBreathFlowV5, DragonBreathV5Impact, DragonBreathLdlInitializer, DragonBreathV12Continuity, DragonCompanion, DragonBreathLightBridge, DragonEntities, DragonBreathEffects, DragonBreathV5Timing, DragonCompanionCombat, DragonBreathElementalV15, DragonBreathV10Sprites, DragonBreathLdlLighting, DragonBreathLightningV16, DragonBreathStormV16, DragonLightningV19Visual, DragonStormGroundAudioV19, ElectricBreathVisual, DragonGameplayV21. GitHub main has **zero** Java paths under com/bannerclaim/ascendancy/dragonborn; this is not merely an incomplete effect patch.
- **Mixins (13):** DragonSurvivalCompanionAbilityMixin, DragonSurvivalEditorMixin, DragonSurvivalPlayerMixin, DragonSurvivalTrainingMixin, DragonSurvivalTrainingRankMixin, DragonSurvivalWorldgenMixin, HywCommandInputMixin, HywCommandKeysMixin, HywCommandPacketsMixin, HywCommandStaffMixin, HywFreecamBindingsMixin, HywFreecamKeysMixin, HywFreecamMixin.

Selected older patch kits in the file library preserve some developer-source Java fragments for earlier dragon effects, but not a complete v25.4 Dragonborn source tree. This is a named minimum. Matching class names can also conceal changed behavior, so a complete method-level review remains necessary. The uploaded JAR includes NO Java source files.

## Web Ledger resource drift (Git blob SHA-1)

| Path under assets/bannerclaim/ | GitHub main | Uploaded binary |
| --- | --- | --- |
| web-ledger/ledger.js | c7f31e783a9c795388727026d8cd24667fe470f0 | 69b8e29fcf1c4333452dcfd686c190965b995aff |
| web-ledger/ledger-experience.js | 4dc95e8c5b0e352bc05d71cb60919fbda94f58fb | 8624a29f40c9a08f43db37287ccc24af0eb6ca2b |
| web-ledger/atlas-effects.js | ede23d020d5c7b7d6aea472bb5274bca524a1d32 | 5cbd7ecfb89bae7fc00a797115b7702adb3c1cff |
| web-ledger/index.html | d4b86a1a7ddd4b567ad002c2f0e156275e0c2952 | 20640539267193dde2b1387611b9d4cc2cbb6b6a |
| web-ledger/lich-ledger.js | 55b37a8c060a0fbdc3dbfebcb18d74851719a2d7 | 37798657bfa79bb98b3a0ea17d120d0682d778b7 |
| faction-editor/app.js | b9adf24bcabc2864f64321cc16e3143175795e29 | c53cb947c5b35a5a99f603d8b3a0b57ea29357ce |

The Heraldry Studio JS is byte-identical (blob b41c55f98b4bf29861491939ad074332d315aa3a).
A differing hash proves changed contents, not which revision is newer or correct.

## Repeatable audit

From the Realmforge GitHub source root, with the *actual* v25.4 JAR available:

    python tools/audit_v254_source_reconciliation.py "C:\path\Realmforge-v25.4-Riverstone-Holds-L1-L4-Castle-Surface-TEST(1).jar" . --json parity.json --strict

The script inventories missing Java source paths, version drift, all four NBT resources, and the eight aliases. The --strict gate fails when they differ. The script does NOT establish behavioral parity or run Minecraft.

## Safe integration path

1. Preserve v25.4 intact as the binary reference and maintain backed-up saves.
2. Recover the source project that produced the binary, if available. Otherwise reconstruct the missing Java classes from bytecode with tests. Do not use opaque .class overlays as an alleged source-code port.
3. Compare and port changed methods in existing Java sources, including registration and mixin configurations; preserve existing save IDs and soldier roster rules.
4. Compare the divergent Web Ledger and Faction Workshop UI files with their server-side APIs and port them together.
5. Pass the inventory script; run Java 21 / NeoForge 1.21.1 Gradle build and all repo audits; test dragon, command wheel, Xaero targeting, settlement placement, and save migration in game.
6. Only then stamp the reconciled version and source commit into a new reproducible build and make it authoritative.

**Scope of this branch:** source recovery gate and verified provenance ONLY. No gameplay Java rewrite, no save-data mutation, no claim of successful recompilation. Never merge this audit as proof that v25.4 code recovery is finished.
