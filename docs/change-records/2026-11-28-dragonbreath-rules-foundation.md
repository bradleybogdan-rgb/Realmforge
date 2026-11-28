# 2026-11-28 — DragonBreathRules deterministic fuzz audit

**Status:** Draft test-only increment. Main already contains the original pure rules helper and audit; this PR adds fuzz coverage, isolated Gradle check wiring and this record. No Dragonborn runtime, class selection or progression activation.

## Provenance
- Current main already contains `DragonBreathRules.java` and the original `DragonBreathRulesAudit.java`.
- Exact helper and original audit blobs: `84891dfb30eb3abb96ed2c4c5d0fc979abd9c82f` and `c734ce4249f56ca0a5c88b4537eebed063cdc884`; both match `feature/dragonborn-wyrmheart-v01` byte-for-byte.
- The preserved original foundation PR #53 is stacked and unmerged; this PR does not merge it or replace its class/progression/runtime code.

## Scope
- Add `DragonBreathRulesFuzzAudit.java`, an independent boundary-weighted oracle over the already-present helper.
- Wire compile, original audit and fuzz audit tasks into Gradle `check`.
- Only three PR paths: new fuzz audit, `build.gradle` audit wiring and this record.
- Do not touch `ClassCatalog`, `Progress`, `AscendancyCommands`, ability runtime, packets, registries, resources or world data.

## Validation
- Exact helper and original audit copied from main, verified with Git object hashes: `javac --release 21`; original audit passed **23 assertions**.
- New deterministic boundary-weighted audit: **800,240 assertions**; seed `0x5246445245415448`. It exercises full-range raw long tick values, clamps, release/stage boundaries, pressure/reach/damage monotonicity and saturation, aim-threshold step and cooldown semantics.
- This local compile is isolated Java 21, not Gradle or NeoForge compilation.

## Compatibility / rollback
- No runtime, save/NBT, protocol, packet, registry, progression or client change; test-only.
- Revert the fuzz audit, Gradle wiring and this record. No save migration or cleanup.

## Remaining
DragonbornRuntime, input registration, server authority, breath execution, v19-v21 effects/audio, client Codex and real multiplayer/in-world validation remain outstanding. This test is not playable v25.4 parity.
