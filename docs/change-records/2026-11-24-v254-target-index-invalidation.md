# 2026-11-24 — invalidate the target index on roster mutations

**Status:** Draft-branch source correction; not a NeoForge-compiled integration.  
**Branch:** `recovery/v254-live-regiment-targeting-rebased-20261115` (PR #59)  
**Main at this iteration:** `7de51e2e0a073f23601d73dec61147abe87dec72`

## Scope

The live-targeting draft caches the saved regiment roster by server tick, list identity and list size. An add/remove sequence occurring between target lookups can restore the prior list size within the same tick. The cache could then retain a same-tick stale UUID mapping. This correction invalidates the transient index immediately after each direct `patrols.add/remove` mutation in `PatrolManager`.

## Files

- `src/main/java/com/bannerclaim/PatrolManager.java`: 13 roster mutations now immediately call the owning State's `targetIndex.invalidate()`.
- `recovery/v254-target-index-invalidation-2026-11-24/audit.py`: source-contract audit.
- This record.

## Verification

- **PASS:** Source-contract check against the exact fetched draft source found 13 direct roster mutation sites and verified a matching `targetIndex.invalidate()` immediately after each.
- **PASS:** The committed audit script passed a 13-site synthetic fixture and failed when one invalidation was removed.
- **PASS:** The draft's dependency-free `RegimentTargetIndexAudit` compiled/executed under OpenJDK 21; 1,017 assertions. Exact source Git blob hashes reproduced for the draft helper and audit: `333c2b4207043ca4633fdf7fe7d190033e3e1e73`, `3ad743be9f707a603d479730353cd8e2000fb34b`.
- **NOT VERIFIED:** full NeoForge build, actual server-tick behavior, world/save tests or multiplayer.

## Compatibility / rollback

The index is transient and not saved. This correction changes cache invalidation only: no NBT, network, registry, entity or save schema. Rollback removes the invalidation calls, audit and this record.

## Rebase warning

PR #59 is based on an older main. The newer `RegimentTargetIndex` foundation on current main includes defensive null-entry handling and a larger audit; deduplicate/reuse that current source instead of replacing it with the older helper/audit in the draft branch.
