# Source recovery and traceable development practice

**Status:** Source preservation committed; exact v25.4 binary-to-source parity still blocked.  
**Date (UTC):** 2026-11-15  
**Request:** Restore recoverable Realmforge source to GitHub; make future "add to main" changes source-backed and reversible.  
**Resulting artifact:** No new playable JAR created by this archival/CI-only change.

## Intent / requested behavior

Preserve original source and compiled history so that future development can inspect, compare and remove individual features without relying on local storage or chat files. Require changes to be made to actual `main` mod code.

## Before and after

Before: Source `main` was pinned to a partial November 12 baseline, with newer playable features only in patched JARs, old ZIPs or unmerged branches. After: Original recovered sources and patches are visible under `recovery/`, a complete self-authored class reference archive is preserved, and a GitHub CI and change-record workflow is defined. This does **not** activate v25.4 commands or Dragonborn code in `src/main`.

## Files and systems touched

New `recovery/2026-11-*` archival paths, `README.md`, `docs/REALMFORGE_SOURCE_OF_TRUTH.md`, `docs/RECOVERY_ARCHIVES_2026-11-15.md`, `docs/change-records/`, `.github/pull_request_template.md`, `.github/workflows/source-build-and-traceability.yml` and `tools/verify_source_change_record.py`. No production `src/main` files, registries, Ledger handlers or gameplay methods were edited.

## Save and network compatibility

None directly: archival files and CI workflow do not load as game code. Older saved worlds remain unmodified. Later recovery integration PRs must separately audit command packet IDs, target-policy NBT, patrol SavedData, Dragonborn entity registrations and mixins.

## Tests and results

Checked exact Git blobs of recovered archives against expected SHA-1. Audit source packages extracted without editing original bytes. Static script tests pass locally for documentation-only, missing-change-record and valid-change-record cases. **No NeoForge build or Minecraft gameplay validation claimed**; missing classes remain missing from `src/main`.

## Artifact provenance

Source recovery base `main` commit `d17f306881b8ffc1acfa7d075e0d00213bc7f1fb`. See archived SHA-256 values and source-kit lineages in `docs/RECOVERY_ARCHIVES_2026-11-15.md`, and earlier v25.4 binary details in `docs/V254_BINARY_SOURCE_RECONCILIATION_2026-11-15.md`.

## Rollback / removal

Revert the recovery-and-traceability PR if all archival/CI additions must be undone; otherwise remove specific CI/document paths in a targeted PR. **Do not remove preserved original archives** when reverting gameplay: use Git history to identify the actual source changes instead. Game saves are unaffected.
