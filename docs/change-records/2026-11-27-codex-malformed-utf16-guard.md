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
- Full-checkout audit execution and exact-source Java 21 extracted-method compile remain to be run locally against a synthetic checkout fixture; hosted CI/full NeoForge compile remain unavailable.

## Compatibility and rollback

Text sanitation only. No packet field, payload ID, protocol version, world save, NBT, registry, progression or migration change. Rollback the method guard, audit cases and this record.
