# 2026-11-28 — Clean current-main reconciliation of V18 sea-lightning fallback

**Status:** Merged to main via PR #110 at `bc3c89c9e529b84c3ccb8d1e85c8c14a91c3ca87`.
**Base main SHA:** `43372f93af8ae8a771da5d0c5d47defe6c91d65e`
**Merge commit:** `bc3c89c9e529b84c3ccb8d1e85c8c14a91c3ca87`
**Original PR head preserved as second parent:** `2abf680322c4782a7553ab340428ddf196296862`
**PR:** #110 — Recover V18 immediate sea-lightning fallback trunk.

## Scope and reconciliation
- Rebase the V18 recovery proposal onto current main, retaining the original PR head as parent 2 for provenance and rollback.
- Isolate the diff to the visual fallback production source, its two audit/simulation scripts, the source-build workflow and this record. Remove unrelated stacked build.gradle, wing-input contract and change-record files from the PR diff.
- Restore the archived V18 `pulseVisibleTrunk` method and archived `TrunkSpark` class. The current emitter already invokes the fallback; its implementation was empty on main.
- The V19 connected mesh renderer, ground arcs, sound, damage, collision, and server behavior are unchanged.

## Exact-source evidence
- Main production file blob before recovery: `7cfa46a0f82ffdf2f7305ad7164a47d3482451f3`.
- Original recovered-branch production file blob: `3e25bc480303b56ac64948548488d944b8be41e0` (method candidate).
- Clean reconciliation production file blob: `50293e0c3ed01f9430fdb114244ea0f8f7453a73` (current-main source with the exact archived fallback method and class).
- Archived source file blob: `443d14f207f8adb086485f8363b36df1dab4d578`.
- Fresh contract comparison: **20/20 assertions passed** (emitter, empty method, archived method identity, length/basis/endpoints, bounded segment count, sprites, particle path, lifetime/fullbright/fade, and no damage path).

## Validation (fresh rerun before merge)
- **PASS:** OpenJDK 21 `javac --release 21` independently reconstructed harness with the exact method copied from fetched production blob `50293e0c3ed01f9430fdb114244ea0f8f7453a73`.
- **PASS:** **921,084 assertions** — six fixed geometry cases plus 2,000 seeded endpoint cases, covering particle counts/layers, endpoint inclusion, finite coordinates, bounded lateral displacement and deterministic repeat geometry.
- This harness is independent of the committed checkout-based script; the script itself was not executed from a full checkout.
- Full NeoForge compile, particle/render lifecycle, shader interaction, GPU performance, repeated channel particle load and in-world behavior remain **unverified**.

## Compatibility
Client-side visual fallback only. No NBT, SavedData, entity, registry, packet, protocol, damage, collision or save/network migration.

## Rollback
Revert the clean reconciliation commit or remove the fallback method/class, both audit scripts, workflow steps and this record. The previous PR head remains the second parent.


## Merge and remaining verification

- PR #110 was marked ready and merged after the bounded offline simulation and clean five-file compare.
- The merge commit is `bc3c89c9e529b84c3ccb8d1e85c8c14a91c3ca87`.
- Hosted CI run `46182729839` failed before runner assignment (`steps:null`); no compile verdict.
- Full NeoForge build, particle/render lifecycle, GPU/shader interaction, repeated-channel performance and in-world checks remain unverified.
