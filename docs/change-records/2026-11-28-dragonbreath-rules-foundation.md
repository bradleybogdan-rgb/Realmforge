# 2026-11-28 — DragonBreathRules pure-source recovery

**Status:** Draft source foundation; no Dragonborn class/runtime, client or packet activation. Java 21 helper and audit compile/execute locally, but the full Gradle/NeoForge build remains unverified.

## Provenance
- Source: `feature/dragonborn-wyrmheart-v01`, preserved by recovery PR #53.
- Exact source and original audit blobs: `84891dfb30eb3abb96ed2c4c5d0fc979abd9c82f` and `c734ce4249f56ca0a5c88b4537eebed063cdc884`; both fetched from the recovery and original branch and verified byte-for-byte.
- The archived helper is pure deterministic math: 12–65-tick valid release, 65-tick charge cap, 100-tick cooldown, four charge stages, bounded reach/damage and aim threshold.

## Scope
- Import only `DragonBreathRules.java` and its original standalone audit, plus a new deterministic independent-oracle fuzz audit.
- Register isolated Java 21 compile/execution tasks in Gradle `check`.
- Do not touch `ClassCatalog`, `Progress`, `AscendancyCommands`, ability runtime, packets, registries, resources or world data.

## Validation
- Exact original helper + audit blobs: `javac --release 21`; original audit passed **23 assertions**.
- New deterministic boundary-weighted audit: **800,240 assertions**; seed `0x5246445245415448`. It exercises raw long tick values, clamps, release validity, stage boundaries, pressure/reach/damage monotonicity and saturation, aim-threshold step and cooldown semantics.
- This local isolated compile is not a NeoForge compile and does not verify gameplay integration.

## Compatibility / rollback
- No runtime, save/NBT, protocol, packet, registry or progression change; this adds dormant pure rules and test tasks only.
- Revert the two original source files, new fuzz audit, Gradle task wiring and this record. No save migration or cleanup.

## Remaining
The breath rules are not wired to DragonbornRuntime. Input registration, server authority, breath execution, v19-v21 effects/audio, client Codex and real multiplayer/in-world validation remain outstanding. This is not playable v25.4 parity.
