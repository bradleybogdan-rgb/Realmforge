# 2026-11-29 — HoldingFootprintPolicy source recovery onto current main

**Status:** Bounded source recovery; exact archive sources and isolated Java 21 audit passed. Full NeoForge compilation remains blocked by unrelated missing dependencies. This PR does not claim a playable build.
**Base main:** \`289d35a072f4ff13b9db64cada33a20e9e72d454\`.

## Intent / requested behavior

Restore the exact pure-Java \`HoldingFootprintPolicy\` API already referenced by current-main player-holding and claim code, and preserve the archived buffered/legacy footprint policy.

## Before and after

Before: current-main callsites reference \`HoldingFootprintPolicy\`, but the helper source is absent. After: the exact archived helper, isolated audit, and 264-configuration dimensions index are source-backed on this branch. No other save-sensitive Holding/Ledger/V94 integration is transplanted.

## Files and systems touched

- \`src/main/java/com/bannerclaim/HoldingFootprintPolicy.java\`
- \`src/audit/java/com/bannerclaim/HoldingFootprintPolicyAudit.java\`
- \`docs/architecture-lab-v80a-catalogue.csv\` — 264 configurations, dimensions only
- \`build.gradle\` — isolated Java 21 audit and \`check\` wiring
- \`tools/audit_holding_footprint_policy_source_contract.py\`
- \`.github/workflows/source-build-and-traceability.yml\` — contract and isolated audit before full compilation
- this record

## Save and network compatibility

The policy is pure static calculation code and introduces no NBT/SavedData keys, registry, packet/protocol, entity, world write or migration. It restores a source API already referenced by current main. Actual world/save behavior remains unverified.

## Tests and results

**Local:** OpenJDK 21.0.12.1 (\`javac --release 21\`) compiled the exact archived policy and audit; execution passed **8,802 assertions** across 264 catalogue configurations, including buffered/legacy tiers, fortification gates, price/growth/rounding, footprint margins, and offsets. The pinned source-contract script passed **20 predicates** locally.

**Hosted PR run #46331444547:**
- Reversible source record gate — passed.
- Target-profile source contract — 19 checks passed; target-profile audit — **300,112 assertions passed**.
- Holding-footprint source contract — **20 predicates passed**.
- Holding-footprint isolated Gradle audit — **8,802 assertions passed** across 264 catalogue configurations.
- V18 lightning fallback contract — 13 checks passed.
- V18 fallback simulation — **921,084 assertions passed**.
- Pinned dependency fetch — passed.
- Full \`clean build\` — failed on unrelated missing Holding/Ledger/V94 source dependencies. Diagnostics include \`HoldingCatalogue\`, \`legacyFootprint\`, \`bufferedFootprint\`, \`NpcHoldTower.canReplace\`, \`NpcHoldTower.revisionFor\`, \`FeudalIndependenceV94\`, \`PlayerWarFatigueV94\`, \`ArchitectureLab\`, \`HoldingTerrain\`, and \`ArchitectureLabPlan\`. The recovered policy/helper/audit are not among the compile-error symbols.

This is an isolated pure-Java audit, not a full NeoForge compilation, source-built JAR, save round-trip, or in-world placement/restoration test.

## Artifact provenance

- \`Realmforge-V80a-Terrain-Fix-Full-Source.zip\` SHA-256: \`6d182653d9faa75bd5d91cf1398efe027e4ed4b11546c93b3b9d0c313f60d0d5\`.
- Verified overlay archive SHA-256: \`1d730bd0a45f3fbfa782da295a3c923d641d648bddd9f35c8320b1d8f50ab5e8\`.
- Policy source SHA-256: \`3701dce10f4b6b3021e7971b5d1a0870029f02e64d4323b3a7bdd3763ef4eb14\`; Git blob \`f79e76fe89d104bf28bac4f9912e50c9f54fd54f\`.
- Audit source SHA-256: \`27c8306be7f71a6c6681f121e49517d467e9b8b4a3258949b043ba0e3e611780\`; Git blob \`1be93963ae36364eba5fa53e7f8b718f1615c0df\`.
- Catalogue index SHA-256: \`9b1e63b82336e1e0d0640b73df90c247a98f2bd100c93757af9a75a6180a1cf2\`; Git blob \`3d42545ef2a0975634c27f6d4efd2e0a1018cd2c\`.

## Rollback / removal

Remove the policy source, audit, CSV index, Gradle audit wiring, workflow steps, source-contract script and this record. No save cleanup is required.
