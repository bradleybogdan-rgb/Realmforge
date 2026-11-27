# 2026-11-27 — Deterministic Unicode fuzzing for Codex boundedText

**Scope:** Test-only audit enhancement on draft PR #119. No production Java, payload, protocol, save, registry or gameplay changes.

## Change
- Extend `tools/audit_codex_utf16_bounds.py` with 25,000 deterministic valid-Unicode input/cap combinations.
- Exercise caps from 0 through 256 UTF-16 units, with periodic negative-cap cases, and input lengths up to 699 code points.
- Compare against a prefix oracle and assert exact output, UTF-16 cap, codepoint cap, and well-formed surrogate pairs.
- Preserve the existing 16 edge cases (64 assertions). The randomized run adds 100,000 checks.

## Validation
- **PASS:** OpenJDK 21 `javac --release 21` and runtime execution of a locally reconstructed checkout-shaped fixture using the extracted method body copied from the branch source; **100,064 assertions**, including 25,000 deterministic fuzz cases.
- The locally reconstructed fixture is not a full Git checkout. The committed Python extractor was not executed against a complete repository checkout during this run.
- Full NeoForge compilation, payload/classloading, GUI rendering, multiplayer negotiation and in-world behavior remain unverified. Hosted Actions runner allocation remains blocked before steps.

## Compatibility and rollback
Audit-only. No world-save/NBT, payload protocol, registry or gameplay changes. Rollback removes the randomized loop and this record; no migration required.
