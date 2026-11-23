# Dragonwing explicit grip safety evidence — 2026-11-23

## Provenance
Stacked on `recovery/dragonwing-multitick-regression-2026-11-22` (commit `55b5840a4e9d186d2e7899c8f0bcf27e37e2dbde`), itself based on draft PRs #93 → #92 → #89 and historical `feature/dragonborn-wyrmheart-v01`. This is source-only recovery, not proof of v25.4 runtime parity.

## Change and safety contract
- `src/main/java/com/bannerclaim/ascendancy/ability/DragonWingPhysics.java`: legacy stateless `advanceDeployed` conservatively denies landing stabilization while gripping. New boolean overload `safeGripEntry` can grant protection only after full deployment and controlled incoming vertical velocity. Grip braking still applies immediately.
- `src/audit/java/com/bannerclaim/DragonWingPhysicsAudit.java`: retains two-frame dangerous-fall regression and tests default denial, explicit controlled evidence, fast-fall denial, and incomplete deployment denial.
- This does **not** implement production cross-frame history. A caller must maintain independent pre-grip descent evidence and invalidate it on re-grip, deployment loss, teleportation, or unsafe fall. Passing true based on already-braked velocity is unsafe. No production caller is connected in this branch.

## Validation / limitations
Source edits were committed through GitHub. No exact-source Java 21 audit, full Gradle/NeoForge build, packet compatibility test, or in-world fall-damage test has run for this branch. GitHub Actions run 44988811162 failed with zero recorded steps and is not a compile verdict. **Keep draft and do not merge** until full source compilation, multi-tick test execution, production caller review, and world testing. The standalone class has no save-format, packet, or network changes; future runtime wiring must be separately reviewed.

## Rollback
Revert the two source/audit commits and this document in reverse order, or discard this isolated branch. Do not merge the stacked ancestry into main without reconciling the already merged DragonBreathRules PR #88 and later main fixes.
