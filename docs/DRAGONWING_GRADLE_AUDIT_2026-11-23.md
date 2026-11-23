# Dragonwing Gradle audit restoration — 2026-11-23

## Provenance
Stacked on recovery/dragonwing-lowlevel-stabilization-2026-11-23 (draft PR #95), transitively #94/#93/#92/#89. Earlier November 15 recovery history recorded Java 21 wing assertions and a check task, but build.gradle on current main and the #95 branch omitted that task. This branch restores only the audit wiring, not runtime integration.

## Exact changes
- build.gradle: add compileDragonWingPhysicsAudit and auditDragonWingPhysics using the two dependency-free Java sources and Java 21; register the audit with Gradle check.
- This is a source/build verification change only. No save schema, network protocol, registry, worldgen, or runtime behavior is changed.
- The audit exercises deployment, nonfinite input, glide, dive, grip safety and multi-frame braking. It is not proof of in-world fall-damage integration.

## Validation and limits
The source files were inspected from the #95 branch and have no external imports beyond java.lang; the audit imports only DragonWingPhysics. GitHub writes and comparison must be verified. The Gradle task and exact-source Java 21 audit have NOT been executed in this run. GitHub Actions source-build run 44988811162 failed before steps were recorded; that is an infrastructure failure, not a compile result. No merge until executable audit, full NeoForge build, production caller review, and in-world fall-damage tests.

## Rollback
Revert the isolated build.gradle registration commit and this document, or discard the branch. Preserve all newer main branch gameplay and recovery changes; do not merge the historical stacked chain wholesale.
