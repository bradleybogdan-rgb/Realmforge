# 2026-11-27 — Codex malformed UTF-16 truncation guard

**Scope:** Bounded packet-text sanitation correction on draft PR #119, with a pure extracted-method audit. No progression, save, registry, protocol layout or gameplay change.

## Defect and correction

The prior UTF-16 length cap correctly avoided splitting valid supplementary pairs, but preserved lone high or low surrogate code units. The snapshot writer could then receive malformed Java strings from unexpected internal data.

- Stop truncation at the first unpaired high or low surrogate.
- Continue to preserve valid surrogate pairs and cap output by UTF-16 units.
- Add six deterministic malformed/valid boundary cases to the existing 25,000-case randomized audit.

## Verification

- The audit now includes an independent prefix oracle that rejects malformed surrogate sequences.
- Added explicit orphan-high, orphan-low, pair-at-boundary and ordinary-BMP-after-malformation cases.
- **PASS:** OpenJDK 21 synthetic extracted-method harness, copied from the fetched branch method and independently modeled oracle: **100,088 assertions**, including six malformed/valid surrogate boundary cases and 25,000 deterministic Unicode fuzz inputs.
- The local harness is a reconstructed fixture; the committed Python extractor was not executed from a full checkout, and the compiled method copy was not full-file blob-verified locally.
- Full NeoForge compilation, packet/classloading, GUI rendering, multiplayer negotiation and in-world behavior remain unverified; hosted CI runner allocation remains blocked before recorded steps.

## Compatibility and rollback

Text sanitation only. No packet field, payload ID, protocol version, world save, NBT, registry, progression or migration change. Rollback the method guard, audit cases and this record.
