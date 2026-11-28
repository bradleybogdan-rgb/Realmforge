# 2026-11-28 — Codepoint-safe v25.4 target-profile names reconciled to current main

**Status:** Draft recovery; not merged.  
**Current main:** `43372f93af8ae8a771da5d0c5d47defe6c91d65e`  
**Preserved source PR head:** #126 `8cdd46f55548824834b567ef16b43a6821c79f43` (its branch and earlier reconciliation commits remain intact).  
**New branch:** `recovery/v254-profile-name-codepoint-bounds-main-2026-11-28`

## Scope

Port the bounded Unicode correction for local v25.4 custom target-profile names onto current main, instead of carrying the stale #126 base. This corrects the 30-character UTF-16 limit to a 30-codepoint limit, avoids malformed surrogate pairs, rejects ISO controls, and backspaces whole supplementary characters. Existing config names are sanitized when loaded; edits remain local until the existing save/apply path.

## Files

- `src/main/java/com/bannerclaim/TargetProfileNameInput.java` — pure Java input buffer.
- `src/audit/java/com/bannerclaim/TargetProfileNameInputAudit.java` — deterministic UTF-16/codepoint invariant audit.
- `src/main/java/com/bannerclaim/V254TargetsClient.java` — sanitize/truncate loaded profile names through the buffer.
- `src/main/java/com/bannerclaim/V254TargetsScreen.java` — use codepoint-aware append/backspace/commit and existing normalized-name storage helper.
- `build.gradle` — standalone Java 21 compile/run audit, wired to `check`.
- This record.

## Provenance

- Original #126 helper blob: `d71fb52ad2db790a3f6488f64c003c7832a3061a`.
- Original #126 extended audit blob: `f4a0d469571e1616c28b9d99e07eba30f0ab2d0d`.
- The original #126 branch and source commits remain preserved; this current-main port uses uniquely anchored edits against the current main client/screen files rather than overwriting stale branch files.

## Validation

- **PASS:** Exact helper and audit source compiled locally with OpenJDK 21.0.12.1 `javac --release 21` and executed: **300,112 assertions**, including 75,000 seeded random UTF-16 append/backspace/commit/reset operations with four invariants per operation. Exact local Git blob IDs match the recorded GitHub blobs.
- **PASS:** Fresh current-main integration contract: **33/33** checks covering the old truncation paths, normalized-name store, all screen input/edit paths, helper surrogate/control/codepoint handling, deterministic audit and Java 21 Gradle task/check wiring.
- **NOT VERIFIED:** Full Gradle/NeoForge compilation, the Minecraft Screen/client API compilation, GUI event/render behavior, real Properties round-trip or in-world interaction. Hosted Actions runner allocation has repeatedly failed before recorded steps (`steps:null`); no retry.
- The isolated helper/audit compile is not a complete mod build.

## Compatibility

No profile property keys, rule encoding, packet/protocol, NBT, SavedData, registry, progression, server targeting policy or world-save change. Existing local profile names may be sanitized/truncated when the client loads them and will be persisted only through the existing client save path. No migration.

## Rollback

Revert this PR's six files. Remove the standalone task/check wiring and local helper/editor edits; no world-save cleanup or migration.
