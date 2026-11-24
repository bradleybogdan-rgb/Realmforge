# v25.4 target-order authorization gate foundation

**Status:** Dependency-free authorization helper and standalone audits; runtime integration remains unverified.  
**Date (UTC):** 2026-11-24  
**Base main:** `2458c76dc9f3d442cdacb4b9846bf0ceae6000b1`  
**Source origin:** Draft PR #59, branch `recovery/v254-live-regiment-targeting-rebased-20261115`.

## Scope

Recover the pure server-side gate used by the v25.4 target-policy command integration into an isolated source foundation. The gate checks requester/owner equality, surviving regiment count, valid target mode, custom-mode requirement for rules, compact rule validity, registry presence, miscellaneous-type exclusion and a 2,048-entry override cap with existing-rule replacement allowed at the cap.

## Files

- `src/main/java/com/bannerclaim/RegimentTargetOrderGate.java`
- `src/audit/java/com/bannerclaim/RegimentTargetOrderGateAudit.java`
- `recovery/v254-target-order-gate-2026-11-24/verify.sh`
- This change record

The existing `RegimentTargetPolicy` and its 49-assertion audit are reused unchanged. The standalone verifier compiles those two files with the new gate/audit and runs both audits.

## Validation

- **PASS:** OpenJDK 21 `javac --release 21` and exact gate audit: 45 assertions.
- **PASS:** Existing target-policy audit: 49 assertions.
- **PASS:** Standalone verifier script executed from a simulated repository root.
- **PASS:** Exact Git blob SHA checks against the recovered gate and audit sources.
- **NOT VERIFIED:** Full Gradle/NeoForge compilation, payload validation, server callsites, registry resolution, SavedData mutation, multiplayer authorization or live combat.

## Compatibility / rollback

No callsite, NBT, save schema, registry, packet or gameplay behavior is changed. This gate is not active until a separately reviewed caller validates entity registry IDs and invokes it before mutation. Remove the two Java files, verifier and record to roll back; no save migration is required.

PR #59 contains this gate within a larger targeting integration and must be rebased and deduplicated before runtime integration is promoted.
