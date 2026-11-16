# Simbiote — The Living Laboratory foundation

**Status:** Source implemented on feature branch; compilation and in-game verification pending
**Date (UTC):** 2026-11-16
**Issue / PR / source commit:** feature/simbiote-living-laboratory-2026-11-16; see GitHub PR and history
**Resulting artifact:** No JAR or SHA-256 produced at writing

## Intent / requested behavior
Simbiote is one consciousness: host and parasite as a mutable body. Not an empire builder, pet class, or Vampire heart tree. Create a distinct anatomical Ledger page and usable physical foundation.

## Before and after
Previously Simbiote was only a stale Calling preview with no runtime. Now players can awaken, toggle carapace and talons, aim a tendon pull at nearby blocks, spread local sensory creep, retract and digest food to recover biomass. The Living Laboratory shows persistent biomass and strain, animated form previews, live actions, five evolutionary directions with twenty-five planned signature skills, and six research concepts explicitly marked unimplemented. No permanent creep edits, hive colony, infection conversion or detached host possession are implemented.

## Files and systems touched
New src/main/java/com/bannerclaim/ascendancy/simbiote/Simbiote.java and SimbioteDesign.java. Modified Ascendancy.java, ClassCatalog.java, progression/Progress.java, command/AscendancyCommands.java, client/WheelModel.java and UnifiedWheelClient.java, LedgerWebBridge.java. New web-ledger/simbiote-ledger.js and .css. Updated web-ledger/index.html, ledger.js and callings.js. No changes to NPC kingdom AI or soldier rosters.

## Save and network compatibility
Optional persistent player NBT RealmforgeSimbiote with safe defaults; existing ascendancy_data.primary uses simbiote, retains bannerclaim namespace. Copy saved data on clone, clear temporary form and creep on respawn, logout and dimension change. No new registries, packets, mixins, permanent blocks or chunk tickets. Web actions resolve the authenticated server player and execute on the server thread. Future paths are non-purchasable to avoid phantom progress.

## Tests and results
JavaScript syntax checked at source-authoring time. Required: Java 21, python tools/fetch_build_dependencies.py, ./gradlew --no-configuration-cache --no-daemon clean build, audits and focused NeoForge 1.21.1 in-world tests for Calling choice, carapace damage, talon strike, tendon raycast, sensory creep expiry, hunger recovery, dimension transfer, clone, wheel and Ledger route. Build and gameplay checks are not yet claimed passed.

## Artifact provenance
Source commit history is preserved in GitHub. No release artifact exists until compiled and checksummed.

## Rollback / removal
Revert the cohesive feature commits and verify all listed integration paths. Existing saves storing simbiote in primary Calling need an explicit safe reset/migration; do not silently destroy saved player data.

## Follow-up safety review

On 2026-11-16 the tick hook was adjusted to skip non-Simbiote players before deserializing Calling state, and clone / cleanup now avoid writing Simbiote data onto unrelated Callings. The branch remains unmerged pending compilation and in-world checks.
