# Dragonborn V21 gameplay policy contract audit — November 24, 2026

## Scope
Adds a dependency-free Python source-contract audit for the recovered V21 companion interaction, order, target policy, defensive targeting, stay/guard/hunt, follow, and audio paths. No production code, save data, registry, packet, or gameplay behavior changes.

## Exact source provenance
Audited the current main blobs:
- \`DragonGameplayV21.java\`: \`e02596f785669918001aa1c9ccb67d2c09b90a7a\`
- \`DragonCompanion.java\`: \`56e9a2d90336ee03e0abb41b48abb22c7cf4f2b2\`
- \`DragonWarOrders.java\`: \`6f81dedac2bd9e09227d6db1e2c6002d54c0ea09\`
- \`Dragonborn.java\`: \`bc63257f7613893ba0ad836691f1e6621293babb\`

## Validation
- **PASS:** 46 connected exact-source assertions against the four fetched source blobs. Checks cover ownership, stage-3/saddle/ground mount gates, order range/alive validation, neutral-target policy, owner/owned-entity/kingdom ally filtering, aggression/diplomacy gates, defensive targeting, bounded stay/guard/hunt/follow movement and breath/idle/wing audio integration.
- **PASS:** Five additional connected regex assertions for the exact player and owned-target gates, kingdom identity/hostility checks and defensive ally filtering.
- **PASS:** Python 3.13 syntax compilation and parser self-test; all 49 audit regexes compiled. The committed audit also requires both V21 target-policy callsites (`canAttack` and `eligible`) to be present.
- **NOT YET EXECUTED:** The committed script against a full repository checkout, real Java compilation, dedicated-server startup, or in-world behavior. The Actions runner failure remains before recorded steps.

## Compatibility and rollback
Test-only source and a standalone Python workflow. No save or network compatibility change. Rollback by removing this audit, its workflow, and this change record.
