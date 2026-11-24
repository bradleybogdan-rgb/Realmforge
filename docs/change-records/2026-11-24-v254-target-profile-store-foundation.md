# 2026-11-24 — v25.4 local target-profile store foundation

**Status:** Standalone pure-Java source recovery; merged after Java 21 local audit. No gameplay activation.
**Provenance:** Extracted from stacked PR #50 (custom target-profile editor), which depends on unmerged PR #49. Source blob `7d6082b0ccd015adc4b2d318255e58dcb374d7ea`; audit blob `1f2e2e2324ecd9f4c86054f995d5bed1124aaab3`. This new extraction was rebased conceptually on main and deliberately excludes PR #50's client UI and integration changes.
**Result:** No JAR/release.

## Scope and behavior

Added pure-Java client-local profile serialization using compatible Properties keys, URL-safe base64 entity-rule keys, UUID selection indices and the recovered 24-profile / 2,048-rule / 30-codepoint bounds. Valid entity IDs and rule codes are checked before serialization or import. Invalid or corrupt profile entries are ignored or clamped.

The name-length clamp was made codepoint-aware to avoid truncating an emoji or other supplementary character into an unpaired UTF-16 surrogate.

## Files

- `src/main/java/com/bannerclaim/TargetProfileStore.java`
- `src/audit/java/com/bannerclaim/TargetProfileStoreAudit.java`
- `recovery/v254-target-profile-store-2026-11-24/verify.sh`
- `recovery/v254-target-profile-store-2026-11-24/README.md`

## Verification

OpenJDK 21.0.12.1 / `javac --release 21`, standalone compile plus execution: **30 assertions passed**. Covered profile name normalization, supplementary Unicode boundary, entity-ID validation, Properties round-trip, rule/selection persistence, invalid counts/indices, corrupt rule values, 24-profile limit and 2,048-rule limit.

NeoForge compilation, UI behavior, packet application, actual config path, client integration and multiplayer are not covered. The recovery intentionally has no caller and does not activate target profiles.

## Save/network compatibility

Only client-local profile serialization primitives. No world NBT, SavedData, registry IDs, packets, save migrations or gameplay behavior changed. It is safe to remove independently. Future integration must still use the server-authoritative owner checks and avoid blindly replaying profile changes.

## Rollback

Remove the two Java files and the recovery verification/docs files from the commit. No world-save or network cleanup is needed.
