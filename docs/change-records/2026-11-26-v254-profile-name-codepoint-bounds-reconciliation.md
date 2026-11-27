# 2026-11-26 — Codepoint-safe target-profile recovery reconciled onto current main

**Status:** Draft branch reconciliation only; no production merge.  
**Current main:** `10cf79c135fd0994fdfa96ae10bffc5ee82ff38c`.  
**Previous PR #126 head preserved as second parent:** `8e97fb839099634760443ceb35aa53add8c445ea`.

## Reconciliation

- Reapply the bounded profile-name input change onto the current main tree, retaining the earlier branch head as a second parent for provenance.
- The six original profile recovery files are preserved. The new record is the only added reconciliation file.
- Apply uniquely anchored replacements to the current `V254TargetsClient.java` and `V254TargetsScreen.java`, and append the isolated audit task after current main's target-policy/order-gate audit wiring.
- Exact helper Git blob remains `d71fb52ad2db790a3f6488f64c003c7832a3061a`. The original audit blob `589926e2db5ec68ee49c9204cc23cade43e17122` was validated with 112 assertions before its extension.

## Validation

- **PASS:** Exact helper and original audit compiled with OpenJDK 21.0.12.1 using `javac --release 21`; the original audit ran: **112 assertions**. The two locally reproduced source Git blob IDs matched GitHub exactly.
- **PASS:** Extended committed audit adds 75,000 deterministic randomized operations and four invariant checks after each operation (UTF-16 well-formedness, codepoint cap, count agreement, and control-character sanitation): **300,112 assertions total**.
- **PASS:** Exact extended audit blob was committed as `f4a0d469571e1616c28b9d99e07eba30f0ab2d0d`; its full source was locally compiled and executed with Java 21 in an isolated temporary directory.
- **Carried:** Direct integration source contract remains 16/16 from prior exact-source verification.
- **NOT VERIFIED:** Full Gradle/NeoForge build, Minecraft GUI rendering/event behavior, or actual profile-config roundtrip. Hosted Actions runner allocation is still blocked before recorded steps; this is not a compile verdict.

## Compatibility

No profile-property keys, rule encoding, packet, protocol, NBT, SavedData, registry, progression or world-save change. Existing names are sanitized in memory and persisted through the existing local save path.

## Rollback

Revert this reconciliation commit or remove the six original profile recovery files/tasks and both change records from the branch. No migration or save cleanup.

## 2026-11-27 — reproducible invariant-fuzz extension

- Modified only `src/audit/java/com/bannerclaim/TargetProfileNameInputAudit.java` and this record on the recovery branch.
- The fuzz uses fixed seed `0x52464E414D455F31`, exercises append/backspace/commit/reset with arbitrary UTF-16 code units (including surrogate and ISO-control ranges), and checks the four invariants on every step.
- No production code was changed. This test is an audit extension, not evidence of a full GUI integration.
