# v25.4 regiment target index source foundation

**Status:** Draft; locally audited, not NeoForge/runtime verified  
**Date (UTC):** 2026-11-24  
**Issue / PR / source commit:** PR #115; source origin PR #59, recovery branch `recovery/v254-live-regiment-targeting-rebased-20261115`  
**Resulting artifact:** Not built

## Intent / requested behavior

Recover the transient per-tick UUID lookup used by the v25.4 live-target integration into a clean, current-main source branch so the combat-hot-path index can be independently compiled and regression-tested before the larger target-policy runtime is considered.

## Before and after

Before: the performance-index foundation remained only in draft runtime PR #59 and was not part of main. After: a pure-Java helper and its standalone audit are proposed as a separate source foundation. The helper caches UUID lookups for a roster by server tick, list identity and size, and allows explicit same-tick invalidation for mutations.

The recovered helper was hardened to skip null roster entries, and the audit now covers null entries and same-tick list replacement. The runtime target-policy callsite remains unintegrated.

## Files and systems touched

- `src/main/java/com/bannerclaim/RegimentTargetIndex.java`
- `src/audit/java/com/bannerclaim/RegimentTargetIndexAudit.java`
- `build.gradle` — isolated Java 21 audit task, included in `check`
- This dated change record

No PatrolManager, MobUnitBridge, packet, GUI or gameplay callsite is changed.

## Save and network compatibility

No NBT, save schema, registry, packet or network protocol change. The index is transient and is not persisted. Callers must explicitly invalidate after same-tick roster mutation that does not change list identity or size; this contract is exercised by the audit. Duplicate UUIDs retain the first roster entry.

## Tests and results

- PASS: local OpenJDK 21 `javac --release 21` compile and execution of the exact proposed helper and audit: **1,019 assertions**.
- PASS: 1,000-item same-tick lookup workload builds one index and performs subsequent lookups without re-extracting UUIDs.
- PASS: tick change, list-size change, same-tick explicit invalidation, same-tick list-identity change, duplicate IDs, null IDs, null roster entries and empty rosters.
- NOT VERIFIED: complete NeoForge/Gradle build, actual server-tick wiring, live performance/TPS, production mutation lifecycle and in-world target-policy behavior. Hosted CI remains runnerless.

## Artifact provenance

Recovered from PR #59 source blobs: original helper `333c2b4207043ca4633fdf7fe7d190033e3e1e73`, original audit `3ad743be9f707a603d479730353cd8e2000fb34b`. Proposed hardened source blobs: helper `f9fcebf8c40b2a1e2cf3e111157505db072d55b3`, audit `378d40e19c2c9db4c3dc2bb2f7be1d0a7f1d2f9e`. Base main: `5fb3d071291778b90f596a0d2264300a4918f4b7`. Java 21; no JAR built.

PR #59 still includes the original index and audit within its larger runtime integration. This standalone proposal overlaps those two files; before any later runtime integration is promoted, that draft must be rebased and trimmed or otherwise reconciled to avoid double-merging the foundation.

## Rollback / removal

Revert the isolated helper/audit/build-task/record commits. No save migration or rollback of world data is required.
