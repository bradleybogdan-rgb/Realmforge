# 2026-11-27 — Reconcile V18 sea-lightning fallback onto latest main

**Status:** Draft source recovery, reconciled only; no production integration into main.
**Main parent:** `10cf79c135fd0994fdfa96ae10bffc5ee82ff38c`.
**Provenance parent 2:** PR #110 previous head `399770062a2e25736f0682a37a52d0aa882ae3af`.
**PR:** #110 — Recover V18 immediate sea-lightning fallback trunk.

## Reconciliation
- Main advanced from `98e7da42db2e3927da7cddbb7df87aa57e14ffb0` through merged verification/audit PRs #129 and #127. Those merges do not modify the V18 fallback's production source or the source-build workflow file.
- Reconstructed the branch tree atop current main while retaining the previous PR head as the second commit parent.
- Five original V18 recovery paths were retained: the visual-only production method, source-contract and synthetic Java 21 simulation scripts, source-build workflow steps, and the dated recovery record.
- The old PR head remains reachable as a parent for rollback and provenance.

## Validation evidence carried forward (not rerun in this reconciliation)
- Exact archived V18 `pulseVisibleTrunk` method transplant previously verified byte-for-byte.
- Synthetic Java 21 geometry harness: **2,197 assertions** across six representative paths.
- Source contract: 13 predicates (prior evidence).
- This reconciliation did not rerun those audits or the full checkout.

## November 27 — randomized geometry audit increment

- Added **2,000 deterministic random endpoint cases** (seed 0x5631384c49474854) across translated origins, random unit directions and lengths from 0.201 to 250 blocks. Each case checks expected segment count, total/halo/white particle count, the 112-segment/170-particle ceiling, exact endpoints, finite coordinates, lateral jitter bounds and repeatable geometry.
- OpenJDK 21 synthetic compile and execution of the exact fetched pulseVisibleTrunk method: **923,090 assertions** across the six fixed path cases plus the 2,000 random cases.
- Method blob used: 3e25bc480303b56ac64937548488d944b8be41e0. This is an isolated stub/API geometry simulation, not a full Minecraft/NeoForge build or render/performance test.
- The committed simulation script now includes the randomized sweep; hosted CI/full checkout execution remains unverified.

## Compatibility and limitations
- Visual-only fallback particles. No damage, collision, world mutation, NBT, SavedData, entity, registry, packet or protocol change.
- Full Gradle/NeoForge build, real renderer/particle lifecycle, shader interaction, performance and in-world breath test remain unverified.
- Hosted CI runner allocation continues to fail before recorded steps; this is not a compile verdict.

## Rollback
Revert the reconciliation commit or remove the V18 method, its audit scripts/workflow steps and records. No world-save or network migration.
