# 2026-11-27 — Raw UTF-16 code-unit fuzzing for Codex boundedText

**Scope:** Test-only audit extension on draft PR #119. No production Java, payload, protocol, save, registry or gameplay changes.

## Change

- Extend `tools/audit_codex_utf16_bounds.py` with 25,000 deterministic raw UTF-16 code-unit sequences, in addition to its 25,000 valid Unicode-codepoint cases.
- Generate code units directly from the full 16-bit range, including arbitrary orphan high/low surrogates and randomly paired surrogates.
- Apply caps 0–256 UTF-16 units and periodic negative-cap cases; compare against the independent prefix oracle and check output equality, bounds, codepoint count and pair integrity.

## Validation

- **PASS:** OpenJDK 21.0.12.1 `javac --release 21` compiled a reconstructed extracted-method fixture using the fetched `boundedText` implementation and independent oracle.
- **PASS:** The fixture executed **200,088 assertions**: 22 fixed cases, 25,000 valid-Unicode inputs and 25,000 raw-UTF16 inputs (four checks per input).
- The fixture is a reconstructed local Java harness; it is not a full Git checkout, and the committed Python extractor was not executed against a full repository checkout. The method was copied from fetched branch source but the reconstructed Java fixture is not claimed to be full-file/blob-verified.
- Full Gradle/NeoForge compilation, payload/classloading, GUI rendering, multiplayer negotiation and in-world behavior remain unverified; hosted runner allocation remains blocked before steps.

## Compatibility and rollback

Audit-only. No save/NBT, packet/protocol, registry or gameplay changes. Rollback removes the raw-code-unit loop/helper and this record; no migration required.
