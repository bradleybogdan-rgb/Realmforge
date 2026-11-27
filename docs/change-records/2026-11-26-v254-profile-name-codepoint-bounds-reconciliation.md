# 2026-11-26 — Codepoint-safe target-profile recovery reconciled onto current main

**Status:** Draft branch reconciliation only; no production merge.  
**Current main:** `10cf79c135fd0994fdfa96ae10bffc5ee82ff38c`.  
**Previous PR #126 head preserved as second parent:** `8e97fb839099634760443ceb35aa53add8c445ea`.

## Reconciliation

- Reapply the bounded profile-name input change onto the current main tree, retaining the earlier branch head as a second parent for provenance.
- The six original profile recovery files are preserved. The new record is the only added reconciliation file.
- Apply uniquely anchored replacements to the current `V254TargetsClient.java` and `V254TargetsScreen.java`, and append the isolated audit task after current main's target-policy/order-gate audit wiring.
- Exact helper and audit Git blobs are unchanged from the previously validated branch: helper `d71fb52ad2db790a3f6488f64c003c7832a3061a`, audit `589926e2db5ec68ee49c9204cc23cade43e17122`.

## Carried validation evidence

- Exact helper/audit Java 21 compilation and committed audit: **112 assertions**.
- Prior deterministic state-fuzz harness: **300,000 invariant assertions**.
- Direct integration source contract: **16/16** predicates.
- These validations are carried from the unchanged exact helper/audit blobs and prior branch; they were not rerun during this reconciliation.
- **NOT VERIFIED:** full Gradle/NeoForge build, Minecraft GUI rendering/event behavior, or actual profile-config roundtrip. Hosted Actions runner allocation is still blocked before recorded steps; this is not a compile verdict.

## Compatibility

No profile-property keys, rule encoding, packet, protocol, NBT, SavedData, registry, progression or world-save change. Existing names are sanitized in memory and persisted through the existing local save path.

## Rollback

Revert this reconciliation commit or remove the six original profile recovery files/tasks and both change records from the branch. No migration or save cleanup.
