# Dragon Wing Physics fuzz audit — 2026-11-27

## Scope and provenance
- Incremental test-only update on the controlled-descent recovery branch, based on current main `10cf79c135fd0994fdfa96ae10bffc5ee82ff38c`.
- The production `DragonWingPhysics.java` helper remains unchanged in this increment; its exact main Git blob is `dee8e00bb56d384d5c59d48141b0cdf371e46e31`.
- Adds `DragonWingPhysicsFuzzAudit` to the existing pure-Java Dragonborn audit compilation and execution group.

## Files
- `src/audit/java/com/bannerclaim/DragonWingPhysicsFuzzAudit.java`: deterministic edge/fuzz audit.
- `build.gradle`: includes the audit source and JavaExec entry in the existing Dragonborn pure-rule audit group.
- This record.

## Validation
- **PASS:** OpenJDK 21 compile and run of the exact helper plus exact committed `DragonWingPhysicsAudit`: 950 assertions.
- **PASS:** OpenJDK 21 compile and run of the new fuzz audit: 227,576 assertions, fixed seed `0x5246445241474f4e`.
- Covers deployment bounds/monotonicity, all 128 deploy-gate combinations, NaN/infinity sanitization, grip proof gate, descending/non-ascent outputs, and 100,000 deterministic randomized states.
- **PASS:** Deterministic zero-horizontal-look probe documents the existing momentum-damping branch; it is not a claim that this branch enforces the normal horizontal cap.
- Exact new audit blob will be checked back from GitHub against the locally compiled source.

## Compatibility / limits
- Test-only. No production gameplay, NBT/SavedData, packet/protocol, registry, progression, world-save or migration changes.
- This audit exercises the pure movement helper, not the NeoForge player tick, collision/fall damage, client prediction, latency or in-world runtime.
- Hosted GitHub Actions runner allocation remains blocked before recorded steps; Gradle task wiring and the full NeoForge build are not verified in this run.

## Rollback
Remove the fuzz audit from the shared compile/audit list, delete its source and this record. No save cleanup.
