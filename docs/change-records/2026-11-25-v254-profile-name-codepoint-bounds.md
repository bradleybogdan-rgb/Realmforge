# 2026-11-25 — Codepoint-safe v25.4 target-profile names

**Status:** Bounded client/config correction on draft branch. Offline Java 21 helper audit passed; full NeoForge build and in-world UI verification remain blocked.
**Base main SHA:** `7de51e2e0a073f23601d73dec61147abe87dec72`.
**Branch:** `recovery/v254-profile-name-codepoint-bounds-2026-11-25`.

## Scope and correction

The recovered v25.4 local profile editor limited names with UTF-16 `length()/substring()`, and backspace deleted one UTF-16 unit. A supplementary Unicode character could be split, rejected mid-pair at the length limit, or leave an orphan surrogate in the config. The buffer also rejected only ASCII controls while loaded names could retain embedded C1/other ISO control characters.

- A pure Java input buffer bounds names by 30 Unicode codepoints, holds a high surrogate until its low surrogate arrives, rejects orphan low surrogates, backspaces whole codepoints, and discards incomplete pairs on commit.
- Append now rejects all ISO control characters (`Character.isISOControl`), not just ASCII controls and DEL.
- Loading/reset sanitizes malformed UTF-16 and removes embedded ISO control characters before truncating to 30 codepoints.
- Screen wiring uses the buffer for append, backspace, rename and new/copy profile flows; profile loading uses the same sanitizer.
- The local config file/property format remains unchanged.

## Files

- `src/main/java/com/bannerclaim/TargetProfileNameInput.java`
- `src/audit/java/com/bannerclaim/TargetProfileNameInputAudit.java`
- `src/main/java/com/bannerclaim/V254TargetsScreen.java`
- `src/main/java/com/bannerclaim/V254TargetsClient.java`
- `build.gradle`
- This record.

## Compatibility

No config property keys, profile/rule encoding, applied server target policy, packet, world save, NBT, registry or progression format changes. Existing target-profile properties files remain readable. Loaded names are sanitized in memory and written only through existing save paths. Rollback: revert this PR; no migration.

## Validation

- **PASS:** OpenJDK 21 `javac --release 21` compile of the fetched helper and audit fixture.
- **PASS:** 112 assertions cover codepoint count/truncation, UTF-16 pairing, pending/commit/backspace, malformed surrogates, the complete ISO-control ranges in append, and loaded-name control sanitation.
- **NOT VERIFIED:** Full Realmforge Gradle/NeoForge build, actual GUI event integration, Minecraft rendering, config roundtrip in-world. Hosted Actions failure has no runner steps; that is not a compile verdict.
- The offline test used the source text retrieved from the branch via GitHub API and copied into a synthetic standalone compilation directory; it was not executed from a full repository checkout.

## Rollback

Revert the PR's source, audit, Gradle task and record. No world-save or server migration.
