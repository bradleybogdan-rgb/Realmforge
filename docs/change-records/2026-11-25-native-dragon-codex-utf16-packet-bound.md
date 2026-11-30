# Dragonborn Codex UTF-16 packet string bound — November 25, 2026

## Finding

The recovered boundedText helper capped strings by Unicode codepoint count. Minecraft 1.21.1 FriendlyByteBuf.writeUtf(value, maxLength) and readUtf(maxLength) use the length limit in addition to the encoded-byte ceiling; Java supplementary characters occupy two UTF-16 code units. A string of 64 supplementary characters therefore passes a 64-codepoint cap but has String.length() == 128, exceeding a writeUtf(..., 64) / readUtf(64) limit and risking a packet encoding/decoding failure.

## Correction

- The snapshot helper now walks codepoints and bounds the resulting UTF-16 length to max, stopping before a supplementary pair would overflow the limit.
- It preserves whole valid surrogate pairs and ordinary BMP text.
- Negative/zero limits return an empty string.
- No payload fields, packet IDs, protocol version, progression rules or world-save data changed.

## Validation

- **Regression reproduced:** the previous helper fails the supplementary-string UTF-16 length case (64 emoji -> 128 UTF-16 units with a 64-unit cap).
- **PASS (local fixture):** extracted-method Java 21 harness: 64 assertions over null, BMP/exact/truncated strings, supplementary and mixed strings, 64/256 limits, odd pair boundaries, and zero/negative caps. The harness was run against a local fixture copied from the reviewed method, not the branch checkout.
- **PASS:** Independent exact-fetched-source port of the updated 40 source-contract predicates: 40/40. The committed Python audit itself was not executed from a full checkout.
- **NOT VERIFIED:** this environment could not clone the GitHub branch because DNS/network access is unavailable; the 64-assertion harness was run against a local source fixture. The committed extraction harness is wired into the PR workflow but has not run against the branch checkout in hosted CI. NeoForge build, packet codec roundtrip and multiplayer remain unverified.

## Compatibility and rollback

Only snapshot text normalization changes; wire fields and protocol 12 are unchanged. Extremely long supplementary-heavy strings may be shortened sooner to fit the actual UTF-16 packet length cap. Rollback reverts the helper, audit, workflow step and this record. No save migration.
