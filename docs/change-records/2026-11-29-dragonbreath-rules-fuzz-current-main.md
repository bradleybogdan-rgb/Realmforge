# 2026-11-29 — DragonBreathRules deterministic fuzz audit, clean current-main port

**Status:** Draft test-only recovery. The pure helper and original 23-assertion audit already exist on current main; this increment adds independent boundary-weighted fuzzing and wires it into the existing Dragonborn foundation audit task. No runtime activation or progression changes.

## Provenance
- Base main: `6ea5e07ca70f8e39ea532861b239ce0f7f493968`.
- Current-main helper blob: `84891dfb30eb3abb96ed2c4c5d0fc979abd9c82f`.
- Current-main original audit blob: `c734ce4249f56ca0a5c88b4537eebed063cdc884`.
- New fuzz audit source blob: `ab823c8061ce04c4b7bad40023f11757afbf3fd4`, fetched from preserved recovery PR #133 and independently reproduced byte-for-byte.
- This is a clean three-file port; no stale Gradle stack, source helper or Dragonborn runtime was transplanted.

## Scope
- Add `DragonBreathRulesFuzzAudit.java`.
- Add the source to the existing `compileDragonbornFoundationRulesAudits` task.
- Register it through the existing JavaExec audit-class loop and include it in Gradle `check`.
- Preserve the original graph, breath and wing audits; the fuzz test uses the existing helper and does not change combat.

## Validation
- OpenJDK 21.0.12.1, `javac --release 21`: exact fetched helper, original audit and new fuzz audit compiled successfully.
- Original audit: **23 assertions passed**.
- Fuzz audit: **800,240 assertions passed**, fixed seed `0x5246445245415448`.
- Tests cover full-range long values, bounded charge, release/stage rules, pressure/reach/damage saturation and monotonicity, aim threshold and cooldown semantics.
- This is isolated Java execution, not Gradle or full NeoForge compilation. Hosted CI remains unavailable before runner assignment.

## Compatibility / rollback
No runtime, save/NBT, packet/protocol, registry, progression, client or world changes. Revert this fuzz source and three Gradle insertions; remove this record. No save migration.

## Remaining
Dragonborn runtime integration, breath input/dispatch, V19–V21 lightning/audio, Codex/GUI, and real multiplayer/in-world validation remain outstanding. This audit does not establish v25.4 gameplay parity.
