# Dragonwing low-level grip stabilization guard — 2026-11-23

## Provenance and dependency
Based on commit 22898e7cd60df4f02d939d7116531b272538b119 (draft PR #94), transitively stacked on #93, #92 and #89, originating in historical Dragonborn wing foundation. The authoritative main branch is separate and already includes DragonBreathRules PR #88. Do not merge overlapping stacked ancestry blindly.

## Change and regression
- src/main/java/com/bannerclaim/ascendancy/ability/DragonWingPhysics.java: low-level advance() still brakes vertical motion for gripping, but returns stabilized=false because a stateless low-level call cannot certify prior controlled descent.
- src/audit/java/com/bannerclaim/DragonWingPhysicsAudit.java: assert low-level gripping cannot directly authorize landing protection.
- The higher-level advanceDeployed() explicit evidence overload remains unchanged. Its safety still depends on caller-maintained, pre-braking descent history.

## Compatibility and validation limits
No persistent save schema, packet, registry or network changes. This changes the low-level Result.stabilized contract for grip only; callers relying on the old true value may lose fall-damage immunity until explicit safe tracking is integrated. Source-level change is deliberately conservative. No full NeoForge build or in-world fall-damage test was performed for this commit; GitHub Actions runner failure with zero steps is not a compile verdict. Keep draft pending exact-source Java 21 audit, production call-site inspection, build, and playtest.

## Rollback
Revert this branch's Java source and audit commits and this document, or discard the isolated branch. Do not revert unrelated later main fixes or promote historical branches wholesale.
