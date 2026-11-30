# 2026-11-30 — Dragonborn Codex cooldown rules source audit

**Status:** Merged in PR #158; merge commit `b68740f7e5f2c3c2c6d506228a58093ef90da526`. This remains a pure test foundation; native Codex runtime/network integration is not included.
**Baseline main:** `3e3e987fa331b777d9a9e47c063c1d07112f1021`.
**Origin:** exact pure rules and audit blobs from preserved native Codex PR #144 head `60160492ff741c8682b226b758f2b9a6a9eb223b`.

## Intent / requested behavior

Recover and independently validate the bounded server request-throttle rules intended for the native Codex request path. The rules reject non-positive cooldowns and clock rewinds, and use an elapsed-tick calculation that rejects signed overflow.

## Before and after

- **Before:** the exact pure cooldown helper and its standalone audit existed only on the draft Codex recovery branch.
- **After:** the helper and exact-source Java 21 audit are on main, with a pinned source contract and dedicated workflow. The helper is not yet connected to the native Codex network path.

## Files and systems touched

- `src/main/java/com/bannerclaim/ascendancy/dragonborn/DragonCodexRequestCooldownRules.java`
- `src/audit/java/com/bannerclaim/ascendancy/dragonborn/DragonCodexRequestCooldownAudit.java`
- `tools/audit_dragon_codex_cooldown_source.py`
- `.github/workflows/dragon-codex-cooldown-audit.yml`
- this record

## Save and network compatibility

Test foundation only. No packet registration, protocol bump, client screen, progression, NBT, SavedData, registry, entity, world-save or runtime integration changes. Native Codex PR #144 remains draft and is not enabled by this change.

## Tests and results

- Exact Git blob identities reproduced for the source helper and audit from PR #144: `fd596a0d3b53b90cd82978e0b1cab5d6a3de5021` and `6a202e7380f59dd3c27bfda7aff44a8cd4b6c2e8`.
- Local OpenJDK 21.0.12.1 exact-source compile and execution: **400,013 assertions passed**, seed `0x434f444558434f4f`.
- Hosted isolated exact-source workflow [46467126459](https://github.com/bradleybogdan-rgb/Realmforge/actions/runs/46467126459) and [46467710695](https://github.com/bradleybogdan-rgb/Realmforge/actions/runs/46467710695): **passed**.
- Full source-build runs [46467126689](https://github.com/bradleybogdan-rgb/Realmforge/actions/runs/46467126689) and [46467710657](https://github.com/bradleybogdan-rgb/Realmforge/actions/runs/46467710657): all preceding source-contract and isolated audits passed; `:compileJava` failed with **31 errors / 21 warnings**.
- Normalized compiler error and warning sets matched baseline [46454381076](https://github.com/bradleybogdan-rgb/Realmforge/actions/runs/46454381076) exactly: **zero PR-only diagnostics**. Existing Holding/Ledger/V94 gaps remain. The added production helper compiled in the isolated Java 21 audit and produced no new diagnostics.
- No source-built JAR, protocol, multiplayer or in-world validation is claimed.

## Artifact provenance

Exact rules/audit source origin: PR #144 head `60160492ff741c8682b226b758f2b9a6a9eb223b`. Git blobs `fd596a0d3b53b90cd82978e0b1cab5d6a3de5021` and `6a202e7380f59dd3c27bfda7aff44a8cd4b6c2e8`. Integration PR #158; merge commit `b68740f7e5f2c3c2c6d506228a58093ef90da526`.

## Rollback / removal

Revert merge commit `b68740f7e5f2c3c2c6d506228a58093ef90da526`. No save cleanup or migration is required.
