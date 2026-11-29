# 2026-11-28 — native read-only Dragonborn Codex, current-main port

**Status:** Draft recovery; not merged. Full NeoForge build, actual payload registration, client rendering, multiplayer and in-world testing remain unverified.
**Baseline:** `main 6ea5e07ca70f8e39ea532861b239ce0f7f493968`.
**Provenance:** Native Codex source from PR #119; network blob `0d50f374283e0b87b4b78f74ce7898324321586e` and screen blob `7aeba28431240a37ac620ab9a7d2598636b694f0` were fetched from PR #119 and reproduced unchanged. This port applies only Codex-specific changes to three current-main files, without importing the stale stack.

## Change
- Add a bounded, server-authoritative read-only snapshot/request pair and a native Codex chapter screen.
- Server request checks require Dragonborn, alive and non-spectator; snapshots are sourced from current `Dragonborn.view`, arrays/text are bounded and copied, and refresh is throttled for 10 ticks.
- Register the two payloads at protocol 12; clients/server protocol 11 compatibility is not asserted.
- Use the native screen only when the established Ledger Codex UI cannot open, including `/ascendancy codex` and the anchored desk interaction.
- Add source-contract and extracted UTF-16 bounds audits, both wired to a dedicated workflow.

## Files
- `src/main/java/com/bannerclaim/ascendancy/dragonborn/DragonCodexNetwork.java`
- `src/main/java/com/bannerclaim/ascendancy/dragonborn/DragonCodexScreen.java`
- `src/main/java/com/bannerclaim/ascendancy/command/AscendancyCommands.java`
- `src/main/java/com/bannerclaim/ascendancy/dragonborn/Dragonborn.java`
- `src/main/java/com/bannerclaim/ascendancy/network/ProgressSync.java`
- `tools/audit_native_dragon_codex.py`
- `tools/audit_codex_utf16_bounds.py`
- `.github/workflows/native-dragon-codex-source-contract.yml`
- this record

## Validation
- **42/42** independent source-contract predicates passed against fetched branch files after writes.
- OpenJDK 21.0.12.1: the extracted `boundedText` method compiled and ran against a UTF-16/codepoint oracle with **150,066 assertions**, 25,000 valid-Unicode fuzz cases and 25,000 raw UTF-16 fuzz cases. This standalone run does not exercise the production packet codec.
- Full NeoForge compilation, payload codec/classloading, rendering, multiplayer and in-world behavior remain unverified. Hosted Actions have repeatedly failed before runner assignment; no retry was initiated.

## Compatibility / rollback
No NBT/world-save or registry changes. The network protocol advances from 11 to 12, requiring compatible clients/server; rollback removes the two new classes and audits/workflow, restores the prior protocol registration and fallback behavior. No save migration is needed.


## November 29 — clock-rewind-safe request cooldown

- Extract the 10-tick request cooldown into `DragonCodexRequestCooldownRules` and use it from the server request path.
- If a server/dimension game clock moves backward, reset the throttle instead of treating the negative elapsed value as an indefinitely long cooldown. Overflowed signed-long elapsed values do not incorrectly count as a short interval.
- Added a deterministic Java 21 audit and workflow verifier: 13 fixed cases, 100,000 full-range signed-long random cases, and 50,000 boundary sweeps (six points each), using a `BigInteger` elapsed-time oracle.
- **Offline evidence:** exact pure-Java helper/audit compiled with OpenJDK 21.0.12.1; **400,013 assertions passed** (seed `0x434f444558434f4f`). Python 3.13 `py_compile` passed. The full network source, payload registration/codec, Gradle/NeoForge build and in-world behavior remain unverified.
- Compatibility: no NBT, registry, payload schema or protocol change. Rollback removes the helper/audit/verifier and restores the original cooldown conditional.
