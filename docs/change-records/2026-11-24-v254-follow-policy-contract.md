# 2026-11-24 — Recover v25.4 owner-follow policy contract

**Status:** Pure-Java policy and audit isolated on a main-based branch. Runtime follow behavior remains unintegrated and unverified.
**Provenance:** Exact helper and audit recovered from the stacked PR #52 branch `recovery/v254-continuous-follow-source20261115`; original helper blob `7fbfa0845dd4ee8501e26e91b4468c0be4d79963`, original audit blob `d53d542b24327fa0310fd4da99fd168042fd916f`.
**Base main:** `ac93b6f1a9b41559bbb973c7c01f6b41a1c00e55`.

## Scope

Only the dependency-free decision contract and standalone audit were recovered:
- `src/main/java/com/bannerclaim/RegimentFollowRules.java`
- `src/audit/java/com/bannerclaim/RegimentFollowRulesAudit.java`
- `recovery/v254-follow-policy-audit-2026-11-24/verify.sh`
- Gradle audit wiring
- No production callsites, PatrolManager changes, saved-data fields, packet changes or movement behavior.

## Policy covered

- Stop within 16 blocks and suspend beyond 256 blocks.
- Start only beyond 24 blocks when not already marching.
- Retarget at 12-block owner displacement while marching.
- Stop if owner is absent, destination invalid or separation nonfinite.
- Retarget on nonfinite or negative target-drift-squared values rather than retaining a stale path.

## Validation — this run

- **PASS:** Fresh local OpenJDK 21.0.12.1 `javac --release 21` + `java com.bannerclaim.RegimentFollowRulesAudit`: 40 assertions.
- **PASS:** Exact source hash check against fetched branch files: helper `63f5e605ada85a1ad38e5a06df92b44adf5f1cd3`, audit `316cc8d5f2896c3a97c2420c600dacd1c1be68b7`.
- **PASS:** Negative-drift probe reproduced the original defect (invalid `targetDriftSq=-1` returned `KEEP`) and passed after the fix (returns `RETARGET`).
- **PENDING:** Gradle task wiring, full NeoForge source build and Actions runner execution.

This is a dependency-free decision simulation, not an integration test of BannerAI/PatrolManager. The helper does not authorize movement by itself; the server caller must validate owner identity, dimension, world-border destination, active battlefield and manual-order cancellation. Runtime integration remains in the stacked recovery PR and is deliberately excluded here.

## Compatibility / rollback

No save, packet, registry or runtime behavior changes. Revert the four source/test/documentation changes and Gradle task wiring. No migration.
