# 2026-11-15 — Audited v25.4 command wheel and targeting foundations to main

**Status:** Source-only recovery; all 100 pure Java 21 assertions executed and passed. Not the active v25.4 GUI, packet, combat AI or target-profile editor.
**Date:** November 15, 2026 America/Edmonton / November 16 UTC.
**Base main SHA:** `e0eff543690626056632e63dffeba8a80286acd3`.

## Intent / requested behavior

Continue source-first, reversible recovery of the latest Realmforge v25.4 mod into the authoritative GitHub `main` without overwriting existing gameplay or waiting for the unavailable Actions runners to validate isolated, unreferenced pure Java rules. Promote three independently validated command/target-profile foundations that previously lived only in draft recovery PRs #48–50.

## Before and after

Before: `main` lacked active source copies of the v25.4 five-sector wheel layout, mob target policy math, and the local reusable profile data format; they appeared only in draft recovery branches and archive source. After: the exact six original source and audit blobs are included under the ordinary mod source/test directories and registered in Gradle `check`. Their existing decision math remains unchanged. No new screen opens, no battle behavior changes, and no server packet or NBT migration occurs until separate runtime integration PRs pass a full NeoForge build.

The recovered layout encodes five 72-degree main sectors and eight 45-degree submenu sectors. The target policy classifies neutral/hostile/peaceful registered types and applies opt-in modes, explicitly requiring diplomacy and pet/player checks **from the future caller**. The profile store validates custom names and rules with 24-profile and 2048-rules-per-profile limits and stable UTF-8 encoding. None grants permission to attack allied players, pets or kingdom entities on its own; server entrypoints still require security validation.

## Files and systems touched

- `src/main/java/com/bannerclaim/V251WheelLayout.java` and `src/audit/java/com/bannerclaim/V251WheelLayoutAudit.java`, from draft PR #48, original blobs `0d4976bc68a4fabf64ec171a39650d12b325f217` and `cc1edb518c11b3c69279ea9c087621e2b6c60961`.
- `src/main/java/com/bannerclaim/RegimentTargetPolicy.java` and `src/audit/java/com/bannerclaim/RegimentTargetPolicyAudit.java`, from draft PR #49, blobs `cc21817dff518095fe72c4e4303f61ada36bde80` and `d3efa83ca7e3a6bcb365e52cb698eb1fd8d1f658`.
- `src/main/java/com/bannerclaim/TargetProfileStore.java` and `src/audit/java/com/bannerclaim/TargetProfileStoreAudit.java`, from draft PR #50, blobs `7d6082b0ccd015adc4b2d318255e58dcb374d7ea` and `1f2e2e2324ecd9f4c86054f995d5bed1124aaab3`.
- `build.gradle` — adds three Java 21 independent `compileV254*Audit` / `auditV254*` tasks as `check` prerequisites; does not modify the existing Gradle plug-in, version, or tasks.
- This source change record. When integrating the larger PRs #48–53 later, remove duplicate source/audit registrations; GitHub will retain the old PRs as provenance.

## Save and network compatibility

No persistent save data, existing world NBT, network packet, codec, UI, sound, schematic, entity registry, NPC AI, combat permission, client-side profile file, or player choices are changed by this source-only patch. The Java modules remain unreferenced by active runtime entrypoints. World backups and multiplayer compatibility tests are still necessary before activating the server handlers from PRs #49–52.

## Tests and results

- **PASS:** exact `V251WheelLayout` files compiled locally using `javac --release 21`, and `V251WheelLayoutAudit` passed **23/23 assertions**; both original GitHub blob SHAs exactly match `git hash-object` of locally executed files.
- **PASS:** exact `RegimentTargetPolicy` files compiled locally using `javac --release 21`, and `RegimentTargetPolicyAudit` passed **49/49 assertions** with matching `git hash-object` for source and audit.
- **PASS:** exact `TargetProfileStore` files compiled locally using `javac --release 21`, and `TargetProfileStoreAudit` passed **28/28 assertions** (Unicode and property round-trip, corrupt files, mode rules, bounds) with source and audit hashes matching their GitHub blobs.
- **100/100 total** standalone assertions passed on the *byte-exact* Java sources being merged here.
- **PENDING:** Full Java 21 NeoForge 1.21.1 Gradle `clean build`, registration, UI rendering, owner-security, client/server target packets, in-game behavior. GitHub Actions failed before runner assignment with zero steps and zero billed time on recent jobs; this is an infrastructure blocker, not a gameplay compile verdict.

## Artifact provenance

Source from `recovery/v254-wheel-marker-source-20261115`, `recovery/v254-regiment-target-policy-20261115`, and `recovery/v254-custom-target-profiles-20261115`, exact blob SHAs above, verified locally. Main parent `e0eff543690626056632e63dffeba8a80286acd3`. Latest external v25.4 Riverstone JAR reference SHA-256 `57dd2e2a1ea3c53b31f9ca330f9dff3f482b3cd7f81847620b9dbf2dbe59f82a`. No new gameplay or test JAR produced.

## Rollback / removal

Revert the self-contained pure Java and Gradle integration commit (six Java files, one Gradle change). No save migration or world impact. Preserve this dated record when convenient to keep source provenance. If future editor/AI/UnifiedWheel recovery is removed, these independent audited helpers can be removed separately without altering unrelated main systems.
