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

Hosted PR validation run #46358980707:

- Reversible-source-record gate passed.
- TargetProfileNameInput foundation source contract: 20 checks passed.
- New UI integration source contract: 24 checks passed; the extracted actual renamed/charTyped/keyPressed blocks compiled under Java 21 and its harness passed 22 assertions.
- TargetProfileNameInput isolated audit: 300,112 assertions passed.
- Holding footprint contract: 20 predicates; 8,802 footprint checks passed for 264 catalogue configurations.
- V80a terrain math source contract: 9 assertions; audit passed 2,173,290 assertions.
- V19 source contract: 21 predicates; ground-audio contract 13/13; isolated audit 300,109 assertions.
- V18 fallback source contract 13/13; simulation passed 921,084 assertions.
- Pinned dependency fetch passed.

Full Gradle build failed at compileJava with 33 diagnostics. Normalized compiler diagnostics were compared against current-main baseline run #46349969603: all 33 match exactly; no PR-only diagnostics. The existing missing Holding/V94 symbols prevent the full JAR build. No source-built JAR was produced.

Full NeoForge Screen API compile/rendering, actual Properties round-trip and in-world UI remain unverified.

## Rollback / removal

Revert this increment: the two client/screen edits, foundation-contract update, integration-contract script, workflow step and this record. No world-save cleanup or migration is required.
