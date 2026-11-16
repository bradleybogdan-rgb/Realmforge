# Realmforge

Realmforge is a Minecraft **1.21.1 / NeoForge 21.1.248** mod for kingdoms, territory, military regiments, villages, holdings, and playable Callings. The active development baseline on GitHub `main` is **v25.4 Riverstone Holds L1–L4 / Castle Surface**. The registered mod version is `1.6.2-dragonborn.18`.

The [v25.4 change record](docs/change-records/2026-11-15-v254-source-baseline.md) documents the reconstruction, verification, and rollback. The [v25.4 release archive](https://github.com/bradleybogdan-rgb/Realmforge/releases/tag/v25.4-riverstone-baseline) stores the supplied test JAR and source-built JAR with distinct filenames and checksums.

## Build

Install **JDK 21 and Python 3**. From the repository root, build using the wrapper:

~~~powershell
.\gradlew.bat build
~~~

The `compileJava` task now automatically runs `tools/fetch_build_dependencies.py` first to populate `libs/` with the checksum-verified Dragon Survival, GeckoLib, and LambDynamicLights compile APIs. The script skips valid existing JARs. If Python is installed under another executable name, specify it with `-PpythonExecutable=py` or the correct Python command.

For an explicit dependency check before the build, run `python tools/fetch_build_dependencies.py` manually. When supplying **all three** custom JAR paths via `-PdragonSurvivalJar`, `-PgeckoLibJar`, and `-PlambDynamicLightsApiJar`, the automatic default fetch is skipped.

On Linux or macOS, use `python3` and `./gradlew build`. The build writes the mod to `build/libs/`. Existing local dependency files can be supplied with the Gradle properties `dragonSurvivalJar`, `geckoLibJar`, and `lambDynamicLightsApiJar`.

## Updating main

Start every change from GitHub `main`. Add a [dated change record](docs/change-records/TEMPLATE.md) and link it from the pull request. Verify the merge on GitHub and attach important test and running JARs to releases tied to their source commits. See the [source and release workflow](docs/REALMFORGE_SOURCE_OF_TRUTH.md).

## Technical identity and save compatibility

The visible name is **Realmforge**, but the **internal mod ID is still `bannerclaim`**. That includes the registry namespace, Java package (`com.bannerclaim`), commands, and saved-data identifiers. This is deliberate: globally replacing these names would risk breaking existing world saves. See [REALMFORGE_MIGRATION.md](REALMFORGE_MIGRATION.md) for details.

## Source tree

- `src/main/java/`: mod/gameplay/client code and optional integration hooks.
- `src/main/resources/`: resource packs, structure templates, textures and metadata.
- `src/main/resources/META-INF/neoforge.mods.toml`: active NeoForge metadata. Update its mod version with `gradle.properties` when changing the release version.
- `src/audit/`: standalone Java audits invoked by Gradle `check` tasks.
- `tools/` and `verification/`: engineering and regression tools. Do not delete them assuming they are runtime dead code.
- `gradle/`, `gradlew`, `gradlew.bat`: the required Gradle wrapper and build tooling.
- `docs/CURRENT_SOURCE_STATUS.md`: status of the earlier Lich-era snapshot.
- `docs/CLEANUP_REPORT.md`: audit of exclusions made to this archive.

## Automated checks

`gradlew.bat build` compiles the mod and runs checks configured by the Gradle build. Some standalone testing utilities under `tools/` and `verification/` are run manually. Complete in-world behavior and compatibility require testing with the installed modpack.

## GitHub source baseline

The original cleaned November 3 source snapshot and historical 1,000-cycle analysis were imported into this private [Realmforge repository](https://github.com/bradleybogdan-rgb/Realmforge) on `main`. On November 7, the tested K3 strategic recovery source became the new development baseline. The **previous `main`** is preserved as [`baseline/realmforge-pre-k3-2026-11-07`](https://github.com/bradleybogdan-rgb/Realmforge/tree/baseline/realmforge-pre-k3-2026-11-07).

See [the current K3 baseline and five-run evidence](docs/STRATEGIC_DEVELOPMENT_BASELINE_K3_2026-11-07.md) for exact source identity, outcomes, and remaining risks. [BASELINE_STATUS.md](BASELINE_STATUS.md) describes the **historical import baseline**, not the latest strategic implementation. Future work still requires explicit commits; no general background auto-sync is enabled.

## Historical development notes

This cleaned release excludes older phase-by-phase notes, outdated Windows build launchers, and an experiment record. Those are preserved in the **separate** `Realmforge_Legacy_Development_Docs_Archive.zip`, not deleted from the original source snapshot. All original Java files, game resources, audits and tests are retained.

## 1,000-cycle battlefield simulation follow-up

The November 4 simulation analysis, implementation-status notes, and tactical screenshots remain preserved in [`docs/simulations/2026-11-04_1000_cycles/`](docs/simulations/2026-11-04_1000_cycles/). They are **historical reference evidence**; later November 7 K3 changes were verified independently using five real headless NeoForge 360-cycle runs. The separate November 5 `1.6.0` compiled-JAR lineage has not been claimed fully equivalent to this source, especially for optional native map/troop UI.
