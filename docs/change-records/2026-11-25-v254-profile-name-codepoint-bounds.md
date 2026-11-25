# 2026-11-25 — Codepoint-safe v25.4 target-profile names

**Status:** Bounded client-only input correction on draft branch. Offline Java 21 helper audit passed; full NeoForge build and in-world UI verification remain blocked.
**Base main SHA:** `7de51e2e0a073f23601d73dec61147abe87dec72`.
**Branch:** `recovery/v254-profile-name-codepoint-bounds-2026-11-25`.

## Scope and correction

The recovered v25.4 local profile editor limited names with UTF-16 `String.length()/substring()`, and backspace deleted one UTF-16 unit. A supplementary Unicode character could be split, rejected mid-pair at the length limit, or leave an orphan surrogate in the config.

- A pure Java input buffer counts codepoints, truncates/reset values only at codepoint boundaries, holds a high surrogate until its low surrogate arrives, rejects orphan low surrogates, and backspaces a complete codepoint.
- Enter/commit discards incomplete pairs. Reset sanitizes malformed persisted UTF-16 and caps names at 30 codepoints.
- Screen wiring uses the new buffer for append, backspace, rename and new/copy profile flows.
- Config loading uses the bounded buffer to sanitize/truncate existing profile names before constructing the local profile.

## Files

- `src/main/java/com/bannerclaim/TargetProfileNameInput.java`
- `src/audit/java/com/bannerclaim/TargetProfileNameInputAudit.java`
- `src/main/java/com/bannerclaim/V254TargetsScreen.java`
- `src/main/java/com/bannerclaim/V254TargetsClient.java`
- `build.gradle`
- This record.

## Compatibility

No config property keys, profile/rule encoding, applied server target policy, packet, world save, NBT, registry or progression format changes. Existing target-profile properties files remain readable. The load path sanitizes malformed names in memory; the file is rewritten only through existing save/rename paths. Rollback: revert this PR; no migration.

## Validation

- **PASS:** OpenJDK 21 `javac --release 21` compile of the dependency-free input buffer and audit.
- **PASS:** 45 offline assertions for codepoint count, UTF-16 pairing, max length, truncation, orphan-surrogate rejection, append/backspace/commit and sanitizing reset.
- **NOT VERIFIED:** Full Realmforge Gradle/NeoForge build, actual GUI event integration, Minecraft rendering, and config-file migration/roundtrip in-game. GitHub Actions continues to fail before runner assignment; that is not a compilation verdict.

## Rollback

Revert the PR's source, audit, Gradle task and record. No world-save or server migration.
