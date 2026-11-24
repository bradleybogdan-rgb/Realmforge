# Dragonwing standalone source recovery — 2026-11-24

## Provenance
Copied the exact standalone Java blobs from the November 23 recovery stack (#89 through #96), including the explicit grip-entry safety refinements in #92–#95. The blob hashes were verified locally against the fetched GitHub content: physics \`dee8e00bb56d384d5c59d48141b0cdf371e46e31\`; audit \`d0b084e196e98628a68d9c0556720a6a6ec2eb28\`.

## Scope
- \`src/main/java/com/bannerclaim/ascendancy/ability/DragonWingPhysics.java\`
- \`src/audit/java/com/bannerclaim/DragonWingPhysicsAudit.java\`
- \`recovery/dragonwing-standalone-source-2026-11-24/verify.sh\`

This isolated PR recovers only dependency-free movement rules and their audit. It does not connect them to DragonbornRuntime, player input, packets, saved state, registries, or fall-damage hooks. The caller must still maintain independent pre-grip safety evidence; no such production caller is included. No save/network migration.

## Validation
Executed manually from a temporary checkout-equivalent directory on OpenJDK 21.0.12.1:
- \`javac --release 21\` on both exact source blobs
- \`DragonWingPhysicsAudit\`: 950 assertions passed
- Git blob hashes matched the fetched sources

The repeatable script is \`bash recovery/dragonwing-standalone-source-2026-11-24/verify.sh\`. GitHub Actions run #117 failed before recorded steps, so the repository Gradle build remains unverified. No NeoForge compile or in-world fall/landing test was performed.

## Compatibility and rollback
The recovered class is standalone and unreferenced by runtime code in this change. It adds no save, registry, or packet data. Revert this PR's three files only; no migration. Do not merge the stacked #89–#96 ancestry wholesale.
