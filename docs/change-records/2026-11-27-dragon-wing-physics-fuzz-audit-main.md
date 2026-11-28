# 2026-11-27 — Dragon Wing physics deterministic fuzz audit

**Status:** Draft verification-only increment. Production movement code is unchanged.
**Base main:** `10cf79c135fd0994fdfa96ae10bffc5ee82ff38c`
**Branch:** `recovery/dragonwing-physics-fuzz-audit-main-2026-11-27`

## Scope and provenance

Adds deterministic edge/randomized coverage for the already-present pure Java `DragonWingPhysics` helper. This is a standalone test-only transplant from the audited source in PR #128; it does not include or depend on PR #128's controlled-glide runtime integration.

- Helper source blob on main: `dee8e00bb56d384d5c59d48141b0cdf371e46e31`.
- Fuzz audit source blob from preserved PR #128: `926d8a85b0a377448be78225c518e7b9c9420bb6`.
- Seed: `0x5246445241474f4e`.

## Files

- `src/audit/java/com/bannerclaim/DragonWingPhysicsFuzzAudit.java`: new standalone deterministic fuzz/edge audit.
- `build.gradle`: isolated Java 21 compile/run tasks and `check` dependency.
- This record.

## Validation

- **PASS:** Exact helper source was recreated locally and Git blob SHA-1 matched `dee8e00bb56d384d5c59d48141b0cdf371e46e31`.
- **PASS:** Exact fuzz-audit source was recreated locally and Git blob SHA-1 matched `926d8a85b0a377448be78225c518e7b9c9420bb6`.
- **PASS:** OpenJDK 21.0.12.1 `javac --release 21` compilation and execution — **227,576 assertions**, fixed seed.
- **PASS:** Audit source and build.gradle wiring were fetched back from the recovery branch and matched the writes.
- **NOT VERIFIED:** Gradle task execution, complete NeoForge build, CI runner execution or any in-world behavior. Gradle is not installed in the local validation environment and hosted CI has repeatedly failed before runner assignment (`steps:null`).

The fuzz audit checks deployment bounds/monotonicity, all 128 deployment eligibility combinations, non-finite input sanitization, zero-horizontal-look momentum damping, and 100,000 reproducible randomized states. It is not a physics/fall-damage or Minecraft runtime simulation.

The separate landing-sweep model from PR #128 was deliberately excluded: its simplified assumptions are not Minecraft collision or fall-damage evidence.

## Compatibility

Verification-only. No production gameplay, NBT/SavedData, save migration, registry, packet/protocol, client/server behavior or progression changes.

## Rollback

Remove the fuzz-audit Java source, its isolated Gradle tasks/check dependency and this change record. No save cleanup or migration.
