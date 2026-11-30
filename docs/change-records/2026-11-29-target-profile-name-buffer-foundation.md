# 2026-11-29 — Codepoint-safe v25.4 profile-name input foundation

Status: Draft test-only source recovery; not merged.  
Base main: `4530b803ed66440a90489b4c4fcb3fa0dbd41607`.  
Branch: `recovery/v254-profile-name-buffer-foundation-main-2026-11-29`.

## Intent / requested behavior

Recover the pure Java 30-codepoint input-buffer foundation from the preserved v25.4 profile-name correction. The buffer holds incomplete high-surrogate input transiently, rejects control/orphan-low input, sanitizes loaded strings, truncates on codepoint boundaries, and backspaces supplementary characters as one codepoint.

## Before and after

- **Before:** the bounded helper and its isolated regression audit were not on authoritative main.
- **After:** the helper and audit are added as an inactive foundation with a deterministic Java 21 audit and source-identity contract. The target-profile UI/client callsites are intentionally not wired in this increment.

## Files and systems touched

- `src/main/java/com/bannerclaim/TargetProfileNameInput.java` — pure Java input buffer.
- `src/audit/java/com/bannerclaim/TargetProfileNameInputAudit.java` — deterministic UTF-16/codepoint regression.
- `tools/audit_target_profile_name_input_source_contract.py` — exact-source identity and integration-boundary contract.
- `build.gradle` — isolated Java 21 audit task and check dependency.
- `.github/workflows/source-build-and-traceability.yml` — source contract and standalone audit before the full build.
- This record.

## Save and network compatibility

No UI callsite, profile property key, command, targeting rule, packet/protocol, registry, progression, NBT, SavedData, entity, world-save or migration change. The helper is not yet used by `V254TargetsClient` or `V254TargetsScreen`; this increment is test-only and inert.

## Tests and results

- PASS: local OpenJDK 21 compile/execution: **300,112 assertions**. Both local helper and audit blobs were reproduced exactly.
- PASS: hosted run [46326002720](https://github.com/bradleybogdan-rgb/Realmforge/actions/runs/46326002720), exact-source contract **19 checks** and Java 21 audit **300,112 assertions** against the pinned helper/audit blobs.
- PASS: the same run's V18 source contract, isolated simulation and pinned dependency fetch completed successfully.
- FAIL: full `clean build` stopped at `compileJava` on the two existing main errors: `DragonCompanion.java:60` cannot resolve `DragonWarOrders`, and `DragonBreathLightningV16.java:347` duplicates `TrunkSpark`. Neither file is changed by this PR; the isolated helper/audit completed before the full compile. No JAR artifact was produced.
- NOT VERIFIED: full NeoForge/Screen API integration, GUI rendering/input, client Properties round-trip and in-world behavior. This test-only increment does not repair the unrelated Dragonborn compile blockers.

## Artifact provenance

- Preserved current-main port PR #136: `8fd1cb405d4eb0354fd903a97d6a8ff20caa6a50`.
- Exact helper blob: `d71fb52ad2db790a3f6488f64c003c7832a3061a`.
- Exact audit blob: `f4a0d469571e1616c28b9d99e07eba30f0ab2d0d`.
- Original profile-name source remains preserved on PR #132 and the current-main integration PR #136. This branch does not alter those branches.

## Rollback / removal

Revert this foundation commit/PR: remove the helper, audit, source-contract script, Gradle task/check wiring, workflow step and this dated record. No world-save cleanup or migration is required.
