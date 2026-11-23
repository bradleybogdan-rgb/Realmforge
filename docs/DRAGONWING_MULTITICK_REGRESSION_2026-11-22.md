# Dragonborn wing gripping multi-tick regression — 2026-11-22

Provenance: isolated branch from PR #93 head `e8e239cb78d30ffbc7e6dc67572a53d02025eb0c` (stacked on #92 and #89). This is source-only audit work, not a runtime fix or v25.4 parity claim.

## Changed files
- `src/audit/java/com/bannerclaim/DragonWingPhysicsAudit.java`: two-frame gripping scenario; first tick at openTicks=7 with vy=-0.7, second at openTicks=8 with prior output velocity. Expects both frames to deny landing stabilization.
- `docs/DRAGONWING_MULTITICK_REGRESSION_2026-11-22.md`: this record.

## Known failing behavior and limitations
At the first tick, `advanceDeployed()` returns GRIPPING with vy=-0.105 and stabilized=false. At the second tick, the input vy=-0.105 and openTicks=8 satisfy the current `openTicks>=8 && vy>=-0.22` gate, incorrectly yielding stabilized=true despite the original fast descent. The new assertion is intentionally expected to fail on the current source; it has NOT been executed as an exact-source Java 21 test in this run. This is a red regression, not a validated repair. No merge until fixed and Java 21 audit, NeoForge build, fall-damage call sites, and in-world landing tests pass. The public `advance()` still reports gripping stabilization immediately and requires separate consumer review.

## Compatibility and rollback
Only audit and documentation files changed. No save format, packet, registry, world, economy, combat, or other class behavior changes. Rollback by reverting this branch's commits; no migration. Preserve stacked ancestry and avoid double-merging #89/#92/#93. The GitHub Actions source-build runner-assignment failure is not a compiler verdict.
