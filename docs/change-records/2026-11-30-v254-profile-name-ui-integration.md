# 2026-11-30 — v25.4 codepoint-safe target-profile name UI integration

**Status:** Clean current-main port; client-local configuration only.  
**Baseline main:** 42247e2fb525624c86c4676c1da9eca9fa01423d.  
**Branch:** recovery/v254-profile-name-ui-current-main-2026-11-30.  
**Preserved source:** PR #136's current-main port, reconciled against current main after PR #145 merged the exact helper/audit foundation.

## Intent / requested behavior

Complete the local v25.4 custom target-profile name editor integration: sanitize loaded names through the codepoint-safe buffer, handle supplementary Unicode input as one codepoint, backspace correctly, and discard an incomplete surrogate on commit/escape.

## Before and after

- Before: profile names loaded by the client were bounded in UTF-16 units; the screen appended and deleted individual UTF-16 units and did not use the already-recovered buffer.
- After: loaded names are sanitized through TargetProfileNameInput; screen input, backspace, Enter and Escape use the helper; the existing profile-normalization and client-save paths remain unchanged.

## Files and systems touched

- src/main/java/com/bannerclaim/V254TargetsClient.java — sanitize profile names loaded from the existing Properties key.
- src/main/java/com/bannerclaim/V254TargetsScreen.java — codepoint-safe rename/input/backspace/commit.
- tools/audit_target_profile_name_input_source_contract.py — updated foundation contract to assert the now-integrated client callsites.
- tools/audit_target_profile_name_ui_integration.py — exact-source predicates and Java 21 method harness.
- .github/workflows/source-build-and-traceability.yml — pre-build integration audit.
- this record.

## Artifact provenance

- Helper TargetProfileNameInput.java and audit were already merged on main by PR #145; exact blobs remain d71fb52ad2db790a3f6488f64c003c7832a3061a and f4a0d469571e1616c28b9d99e07eba30f0ab2d0d.
- This port reuses those exact files and TargetProfileStore.normalizedName; it does not copy stale source or change server targeting.

## Save and network compatibility

Only local realmforge_target_profiles.properties name handling is affected. Existing keys, profile rule encoding, Apply/send behavior, protocol, NBT, SavedData, registries, entities and world saves are unchanged. Invalid legacy name strings may be sanitized/truncated to 30 Unicode codepoints when loaded and written through the existing client save path on a subsequent edit/save. No migration.

## Tests and results

- The existing exact helper/audit is wired into Gradle check and the hosted workflow; main run #46349969603 completed the isolated profile-name audit successfully (300,112 assertions) before its unrelated compileJava failure.
- This increment adds an exact-source contract that compiles the actual charTyped, keyPressed and renamed blocks against a small stub screen, then tests supplementary-character append/backspace, control rejection, Enter commit and Escape discard.
- Full NeoForge/Screen API compile, rendering, actual Properties round-trip and in-world UI remain unverified. The current full source-build baseline is blocked by unrelated Holding/V94 recovery dependency gaps; compare diagnostics before merge.

## Rollback / removal

Revert this increment: the two client/screen edits, contract script, workflow step and this record. No world-save cleanup or migration is required.
