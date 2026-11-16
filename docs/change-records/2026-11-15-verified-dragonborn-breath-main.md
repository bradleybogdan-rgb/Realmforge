# 2026-11-15 — Verified Dragonborn breath mathematics on main

**Status:** Validated pure Java 21 source-contract integration for the authoritative main branch. This does NOT enable Dragonborn gameplay, damage, visuals or network packets.

## Intent / requested behavior

Continue full v25.4 Realmforge source recovery and begin incorporating independently verified components into GitHub main, so source and regression audits are available even if a later binary, chat or local computer is lost.

## Before and after

Before: main contained archived Dragonborn feature-branch sources but did not compile the original deterministic Breathcraft rules from the production source tree. After: the exact original DragonBreathRules Java class is in the main `src/main` tree with its matching 23-case audit under the ordinary Gradle `check` task. It defines MIN/MAX charge, stage transitions, normalized pressure, reach, damage, aim cone and cooldown. It is not referenced by a runtime entrypoint and does not grant or activate any ability.

## Files and systems touched

- `src/main/java/com/bannerclaim/ascendancy/ability/DragonBreathRules.java` — original Java blob SHA `84891dfb30eb3abb96ed2c4c5d0fc979abd9c82f`.
- `src/audit/java/com/bannerclaim/DragonBreathRulesAudit.java` — original Java blob SHA `c734ce4249f56ca0a5c88b4537eebed063cdc884`.
- `build.gradle` — dependency-free Java 21 compile/execute `auditDragonBreathRecovery` wired to `check`, no change to NeoForge implementation or existing test tasks.
- This dated, independently reversible record. Historical provenance: `feature/dragonborn-wyrmheart-v01`; intended follow-on source: draft PR #53, which contains these same identical source blobs as part of a larger unverified Dragonborn recovery.

## Save and network compatibility

No changes to saves, world-generation, registries, persistent state, network payloads, client screens, class-selection rules, sound, textures or active entity AI. No packet version change. This patch adds only unreferenced pure Java rules and an audit; the unfinished Dragonborn class remains in its previous state on main.

## Tests and results

- **PASS: 23/23 actual executed Java 21 audit assertions**. Validation command: `javac --release 21 -d /tmp/rf-main-breath-validation/classes /tmp/rf-main-breath-validation/src/com/bannerclaim/ascendancy/ability/DragonBreathRules.java /tmp/rf-main-breath-validation/src/com/bannerclaim/DragonBreathRulesAudit.java && java -cp /tmp/rf-main-breath-validation/classes com.bannerclaim.DragonBreathRulesAudit`.
- **PASS: exact authored-content identity.** `git hash-object` of both locally compiled files matched the archived GitHub blob SHAs above, so tests ran on byte-exact production candidates.
- **PENDING: full Gradle/NeoForge 1.21.1 source compilation and complete mod/gameplay test**. GitHub Actions jobs still fail before the runner starts (run 43778249121: 0 billed milliseconds, zero steps and no runner). This is NOT evidence of Java compile failure or passing NeoForge build. No compiled new JAR and no gameplay or save tests.
- No 3D flight, battle damage, Dragonborn physics or companion wheel behavior is claimed by this limited update.

## Artifact provenance

Main parent `6528a6880c0d217f8eb1bb592c3030abfc0fc2cf`. Original rules+audit committed on `feature/dragonborn-wyrmheart-v01` and preserved in GitHub; same pure-source files also present in recovery PR #53. External v25.4 reference binary SHA-256 `57dd2e2a1ea3c53b31f9ca330f9dff3f482b3cd7f81847620b9dbf2dbe59f82a`; no new source-built JAR produced.

## Rollback / removal

Revert the single integration commit adding the two Java classes, the Gradle test task and this record (retain archival recovery evidence). It is independent of all stacked draft recovery PRs and removes no saved data. When merging PR #53 later, avoid duplicating the already-integrated audit registration.
