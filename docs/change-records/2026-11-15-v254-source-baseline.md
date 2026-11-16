# Adopt the Realmforge v25.4 source baseline

- **Date:** November 15, 2026
- **Status:** Recovered source and packaged artifact verified locally. Minecraft gameplay verification remains open.
- **Platform:** Java 21, Minecraft 1.21.1, NeoForge 21.1.248

## Intent / requested behavior

Use the supplied Realmforge v25.4 Riverstone Holds L1–L4 / Castle Surface test JAR as the baseline for future development. Make GitHub `main` the shared source for the mod, preserve earlier patches, and make future changes and rollbacks traceable across tools.

## Before and after

The prior `main` at `3c57e598640f772bd850741790df4c3f0313d7aa` was a Lich-era build with Riverstone and Dragonborn recovery work in progress. The active source tree now follows the supplied v25.4 binary. The earlier work remains accessible at that commit and through its patch records and archives. The four universal Riverstone template names in the prior source port give way to the culture-specific aliases packaged by the supplied JAR.

## Files and systems touched

- `src/main/java`: 437 Java files, using local Dragonborn source plus bytecode recovery where later source was missing. The runtime inventory includes Dragonborn gameplay and breath effects, command-wheel and regiment targeting, map interaction, optional integration mixins, and hold placement. A few cross-class access declarations were widened to let the recovered patch code compile.
- `src/main/resources`: all 1,378 packaged resources, including the 107 NBT structures, resolved NeoForge metadata, mixin configuration, Web Ledger, Faction Workshop, audio and textures.
- `src/audit`, `tools`, `build.gradle`, `gradle.properties`: the matching recovered project's build and audits. The prior recovery-only helper implementations and their audits remain in the previous Git tree.
- `.github/workflows/source-build-and-traceability.yml` and `tools/fetch_build_dependencies.py`: use pinned build actions and fetch the exact DragonSurvival, GeckoLib and LambDynamicLights compile APIs by checksum.
- `AGENTS.md` and `docs/REALMFORGE_SOURCE_OF_TRUTH.md`: shared instructions for future source updates and release records.

## Save and network compatibility

The mod and resource namespace remain `bannerclaim` and the packaged mod version is `1.6.2-dragonborn.18`. The recovered sources carry the v25.4 route mode, patrol and target profile persistence and its packet handlers. Test clients and servers should use the same JAR. Existing-world migration, optional integration behavior, and multiplayer gameplay still need runtime verification. The source import does not deploy a mod or edit a world save.

## Tests and results

Gradle assembly and the configured `check` audits passed on Java 21 using the cached NeoForge 21.1.248 development artifacts. The packaged JAR matched all 885 class paths and all 1,378 resource paths from the supplied JAR. All resources matched byte for byte, including the 107 NBT files. Recompiled class files can differ in method layout and debug metadata. No Minecraft client or server was launched during this import.

## Artifact provenance

The [v25.4 release archive](https://github.com/bradleybogdan-rgb/Realmforge/releases/tag/v25.4-riverstone-baseline) ties artifacts to the source baseline tag. The supplied `Realmforge-v25.4-Riverstone-Holds-L1-L4-Castle-Surface-TEST.jar` has SHA-256 `57dd2e2a1ea3c53b31f9ca330f9dff3f482b3cd7f81847620b9dbf2dbe59f82a`. The Gradle rebuild has SHA-256 `b5e02358e9875e01d01926de5e2970cb88e64c3c864b2077079009a8bb485240` and is archived as `Realmforge-v25.4-Riverstone-Holds-L1-L4-Castle-Surface-SOURCE-BUILD.jar`. Earlier developer patch sources and binary evidence remain indexed in [recovery archives](../RECOVERY_ARCHIVES_2026-11-15.md).

## Rollback / removal

Revert the PR merge using its first parent to restore the earlier source tree and retain the v25.4 commit and release in history. The pre-import source is pinned at `3c57e598640f772bd850741790df4c3f0313d7aa`. Reverting source and rolling back an existing world are separate operations. Restore a matching world backup when reverting a world that has already been saved under a different build.
