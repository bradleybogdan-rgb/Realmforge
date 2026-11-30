# 2026-11-29 — HoldingFootprintPolicy source recovery onto current main

**Status:** Source recovery; exact archive sources and isolated Java 21 audit passed. Full NeoForge compilation remains blocked by unrelated missing dependencies. This PR is a bounded API recovery, not a playable-build claim.
**Base main:** \`289d35a072f4ff13b9db64cada33a20e9e72d454\`.

## Provenance

- \`Realmforge-V80a-Terrain-Fix-Full-Source.zip\` SHA-256: \`6d182653d9faa75bd5d91cf1398efe027e4ed4b11546c93b3b9d0c313f60d0d5\`.
- Verified overlay archive SHA-256: \`1d730bd0a45f3fbfa782da295a3c923d641d648bddd9f35c8320b1d8f50ab5e8\`.
- Policy source SHA-256: \`3701dce10f4b6b3021e7971b5d1a0870029f02e64d4323b3a7bdd3763ef4eb14\`; Git blob \`f79e76fe89d104bf28bac4f9912e50c9f54fd54f\`.
- Audit source SHA-256: \`27c8306be7f71a6c6681f121e49517d467e9b8b4a3258949b043ba0e3e611780\`; Git blob \`1be93963ae36364eba5fa53e7f8b718f1615c0df\`.
- Catalogue index SHA-256: \`9b1e63b82336e1e0d0640b73df90c247a98f2bd100c93757af9a75a6180a1cf2\`; Git blob \`3d42545ef2a0975634c27f6d4efd2e0a1018cd2c\`.

## Scope

- Restore the exact pure-Java \`HoldingFootprintPolicy\` API already referenced by current-main player-holding and claim source.
- Add its isolated audit and 264-configuration dimensions index.
- Wire the audit into \`check\` and the source-build workflow before full Gradle compilation.
- No unrelated Holding/Ledger/V94 source or save-sensitive integration is transplanted.

## Validation

OpenJDK 21.0.12.1 (\`javac --release 21\`) compiled the exact archived policy and audit; execution passed **8,802 assertions** across 264 catalogue configurations. The test includes buffered/legacy tiers, fortification gates, price/growth/rounding, footprint margins, and offsets.

The pinned source-contract script was locally syntax-checked and executed: **20 predicates passed**, including exact Git blob/SHA-256 checks and 264-row tier/ID/dimension validation. Hosted source contract and isolated Gradle task remain pending.

This is an isolated pure-Java audit, not a full NeoForge compilation, source-built JAR, save round-trip, or in-world placement/restoration test.

## Compatibility / rollback

The policy is pure static calculation code and introduces no NBT/SavedData keys, registry, packet/protocol, entity, world write or migration. It restores a source API already called by current main; broader behavior remains unverified while compilation is blocked by unrelated missing Holding/Ledger/V94 dependencies.

Rollback: remove the policy source, audit, CSV index, Gradle audit wiring, workflow steps, source-contract script and this record. No save cleanup is required.
