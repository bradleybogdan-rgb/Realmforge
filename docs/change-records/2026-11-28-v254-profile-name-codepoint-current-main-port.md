# 2026-11-28 — Codepoint-safe v25.4 profile names, current-main port

Status: Draft recovery; not merged.  
Current main: 4530b803ed66440a90489b4c4fcb3fa0dbd41607  
Preserved source: PR #132 head 699b9b42a0aa48e0c921b45fe7785c7a73d92ea0; earlier #126 source remains preserved.  
Branch: recovery/v254-profile-name-codepoint-current-main-2026-11-28-r3

## Intent / requested behavior

Port the bounded Unicode correction for local v25.4 custom target-profile names onto current main. The 30-codepoint buffer holds incomplete surrogate pairs, rejects malformed/control input, backspaces supplementary characters as one codepoint and sanitizes legacy names on load. Existing client profile save/apply flow remains unchanged.



## Before and after

- **Before:** profile-name input and legacy config load were bounded by UTF-16 code units, so supplementary characters could be truncated or backspaced as halves and loaded control/surrogate input could survive the old path.
- **After:** the buffer caps at 30 Unicode codepoints, holds an incomplete high surrogate only in transient input state, rejects controls/orphan low surrogates, backspaces supplementary characters as one codepoint, and sanitizes loaded profile names. The existing local save/apply flow and profile keys remain unchanged.

## Files and systems touched

- src/main/java/com/bannerclaim/TargetProfileNameInput.java — pure Java name buffer.
- src/audit/java/com/bannerclaim/TargetProfileNameInputAudit.java — deterministic UTF-16/codepoint invariant audit.
- src/main/java/com/bannerclaim/V254TargetsClient.java — sanitized loaded-name handling.
- src/main/java/com/bannerclaim/V254TargetsScreen.java — codepoint-aware append/backspace/commit.
- build.gradle — standalone Java 21 audit wired to check.
- This record.

## Artifact provenance

The helper and audit source are fetched byte-for-byte from preserved PR #132, with exact blob IDs d71fb52ad2db790a3f6488f64c003c7832a3061a and f4a0d469571e1616c28b9d99e07eba30f0ab2d0d. Current-main UI/client edits use uniquely anchored replacements, not stale whole-file overwrites.

## Tests and results

- PASS: Exact helper/audit blobs independently reproduced and verified against the fetched Git blob SHA-1.
- PASS: OpenJDK 21.0.12.1 javac --release 21 compile and execution: 300,112 assertions, including 75,000 seeded UTF-16 append/backspace/commit/reset steps with four invariants.
- PASS: 36/36 source-contract predicates against the proposed current-main files, including old truncation-path removal, load sanitation, all screen edit paths, normalized-name bounds and isolated Java 21 task wiring.
- NOT VERIFIED: Full Gradle/NeoForge compile, Minecraft Screen API compilation, GUI rendering/input events, client Properties round-trip and in-world behavior. Hosted run 46256699962 was runner-assigned but stopped at the source-change-record gate because the required section headings were absent; no compilation or Gradle steps ran. This record correction is being pushed to trigger one new validation run.

## Save and network compatibility

No profile property keys, rule encoding, packet/protocol, NBT, SavedData, registry, progression, server targeting policy or world-save changes. Existing local profile names may be sanitized/truncated on load and saved only via the existing client path. No migration.

## Rollback / removal

Revert these six files. No world-save cleanup or migration.


## 2026-11-29 current-main rebase checkpoint

- Rebased this six-file draft onto current main `4530b803ed66440a90489b4c4fcb3fa0dbd41607`, preserving the main branch's DragonBreathRules fuzz audit wiring in `build.gradle` and adding only this profile-name audit task block.
- Pre-rebase head `d304af1e0a2b1b0706412c9aa0c30d8196698182` is preserved at `recovery/archive/v254-profile-name-codepoint-head-d304af1-2026-11-29`.
- The exact helper and audit blobs remain `d71fb52ad2db790a3f6488f64c003c7832a3061a` and `f4a0d469571e1616c28b9d99e07eba30f0ab2d0d`; OpenJDK 21.0.12.1 isolated compile/execution passed **300,112 assertions**.
- Hosted run 46188886654 ended before runner assignment (job `steps:null`, no logs). This is not a compile verdict. NeoForge/Screen API, client Properties round-trip, GUI and in-world tests remain unverified.
