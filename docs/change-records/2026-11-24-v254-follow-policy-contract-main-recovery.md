# 2026-11-24 — Recover v25.4 owner-follow policy contract

**Status:** Dependency-free policy source and audit added to main through an isolated recovery PR. Runtime follow behavior remains unintegrated and unverified.
**Provenance:** Exact helper and audit recovered from PR #113, originally stacked on PR #52 / `recovery/v254-continuous-follow-source20261115`. Original helper blob `7fbfa0845dd4ee8501e26e91b4468c0be4d79963`; original audit blob `d53d542b24327fa0310fd4da99fd168042fd916f`. PR #113's corrected standalone source blobs: helper `63f5e605ada85a1ad38e5a06df92b44adf5f1cd3`; audit `316cc8d5f2896c3a97c2420c600dacd1c1be68b7`.
**Base main:** `4f3db1435a2d1281db7bb97ab7e8e92777584131`.

## Scope
Only the pure decision contract, standalone audit and verifier were recovered:
- `src/main/java/com/bannerclaim/RegimentFollowRules.java`
- `src/audit/java/com/bannerclaim/RegimentFollowRulesAudit.java`
- `recovery/v254-follow-policy-audit-2026-11-24/verify.sh`

The original PR's Gradle wiring is deliberately excluded because it has not been validated in the complete project build. No production callsites, PatrolManager changes, saved-data fields, packet changes or movement behavior are included.

## Policy covered
- Stop within 16 blocks and suspend beyond 256 blocks.
- Start only beyond 24 blocks when not already marching.
- Retarget at 12-block owner displacement while marching.
- Stop if owner is absent, destination invalid or separation nonfinite.
- Retarget on nonfinite or negative target-drift-squared values rather than retaining a stale path.

## Validation
- **PASS:** Fresh OpenJDK 21 `javac --release 21` + audit: **40 assertions**.
- **PASS:** Git blob hashes reproduced locally for the fetched sources: helper `63f5e605ada85a1ad38e5a06df92b44adf5f1cd3`, audit `316cc8d5f2896c3a97c2420c600dacd1c1be68b7`.
- **PASS:** Negative-drift probe reproduces the original stale-path `KEEP` defect and passes after correction (`RETARGET`).
- **PENDING:** Gradle task wiring, complete NeoForge source build and Actions runner execution.

This is a dependency-free decision simulation, not an integration test of BannerAI/PatrolManager. The helper does not authorize movement by itself; the server caller must validate owner identity, dimension, world-border destination, active battlefield and manual-order cancellation. Runtime integration remains separately staged.

## Compatibility / rollback
No save, packet, registry or runtime behavior changes. Revert these three source/audit files. No migration.
