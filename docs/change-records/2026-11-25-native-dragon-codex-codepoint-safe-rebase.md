# 2026-11-25 — Current-main reconciliation for the native Dragonborn Codex draft

- Original branch base: `7de51e2e0a073f23601d73dec61147abe87dec72`.
- Current main merged into this recovery branch: `98e7da42db2e3927da7cddbb7df87aa57e14ffb0`.
- Branch-only two-parent merge preserves the PR history; main itself is unchanged.
- Main's six changed paths since the original base were compared to the Codex PR's changed-file list; the intersection is empty.
- Source-contract, geometry and UTF-16 harness results remain the earlier evidence. Full checkout, NeoForge compilation, classloading, multiplayer negotiation and in-world rendering remain unverified.

---

# 2026-11-25 — Rebase native Dragonborn Codex and preserve UTF-16 boundaries

**Original base / merge-base:** `7de51e2e0a073f23601d73dec61147abe87dec72`  
**Superseded draft:** PR #112, original head `97d06ab76b8ec5860184290ba6f0de7e3f69d403`, merge-base `ac93b6f1a9b41559bbb973c7c01f6b41a1c00e55`.

## Rebase and bounded correction

- Reconcile the read-only native Codex recovery with current main without carrying the old base's unrelated changes.
- Keep the request/snapshot payloads, server calling/alive/spectator gate, 10-tick refresh throttle, read-only screen and protocol 12 registration.
- Change snapshot string truncation to count Unicode code points and cut only at code-point boundaries, preventing a high/low surrogate from being split at the 256-character prophecy or other bounded text fields.
- Increase the source-contract audit from 32 to 33 predicates for the code-point-safe bound.\n- Correct the old audit's chapter-selection predicate: the screen bounds the initial selection with `Math.clamp`, not the stale `Math.min` source anchor. The rebase audit now checks the actual expression.

## Validation

- **PASS:** OpenJDK 21 synthetic bounded-text audit: 8 assertions (null/empty, ASCII, BMP, exact 256 and 257 supplementary-codepoint boundaries, well-formed UTF-16).
- **PASS:** The rebase is limited to the 10 files from the stale PR plus this correction record; the three modified production files had no conflicting changes between the stale merge-base and current main.
- **PENDING:** Exact checkout execution of the committed Python audit, NeoForge compile, actual payload codec/client classloading, screen rendering, server/client negotiation and multiplayer tests.

## Compatibility and rollback

No world-save/NBT, registry, progression or gameplay mutation. The Codex adds two required payload IDs; client and server must use the same protocol-12 source. Rollback removes the new screen/network fallback, protocol registration, audit/workflow and this record; no save migration.

The original PR #112 and its commits remain preserved as source provenance.