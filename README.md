# Realmforge

**Realmforge** (formerly **Banner Claims**) is a Minecraft **1.21.1 / NeoForge** source project for kingdom management, political territories, military regiments, villages and holdings.

This repository is a **source preview**, not a proven binary release. Its source snapshot is the November 3, 2026 territory-and-fortifications preview. It has not been verified by a full NeoForge compilation or in-game test during the rebrand/cleanup.

## Quick start

Install **Java 21** and build from this directory:

```powershell
.\gradlew.bat clean build
```

The generated mod JAR will be in `build/libs/` and use the **realmforge** filename. Keep **only one** Realmforge / old Banner Claims mod JAR in the Minecraft `mods` folder. Back up world saves before testing an updated mod.

## Technical identity and save compatibility

The visible name is **Realmforge**, but the **internal mod ID is still `bannerclaim`**. That includes the registry namespace, Java package (`com.bannerclaim`), commands, and saved-data identifiers. This is deliberate: globally replacing these names would risk breaking existing world saves. See [REALMFORGE_MIGRATION.md](REALMFORGE_MIGRATION.md) for details.

## Source tree

- `src/main/java/`: mod/gameplay/client code and optional integration hooks.
- `src/main/resources/`: resource packs, structure templates, textures and metadata.
- `src/main/templates/`: generated NeoForge metadata template.
- `src/audit/`: standalone Java audits invoked by Gradle `check` tasks.
- `tools/` and `verification/`: engineering and regression tools. Do not delete them assuming they are runtime dead code.
- `gradle/`, `gradlew`, `gradlew.bat`: the required Gradle wrapper and build tooling.
- `docs/CURRENT_SOURCE_STATUS.md`: status, limitations and scope of the source snapshot.
- `docs/CLEANUP_REPORT.md`: audit of exclusions made to this archive.

## Automated checks

`gradlew.bat build` compiles the mod and runs checks configured by the Gradle build. Some standalone testing utilities under `tools/` and `verification/` are run manually. Complete in-world behavior and compatibility require testing with the installed modpack.

## GitHub migration

This ZIP is ready to import into the private [Realmforge repository](https://github.com/bradleybogdan-rgb/Realmforge). After extracting the ZIP on Windows (with Git for Windows installed and GitHub authentication configured), run:

```powershell
powershell -ExecutionPolicy Bypass -File .\scripts\upload_to_github.ps1
```

The script clones the current repository, imports these files, commits, and pushes to `main`. Once source is on GitHub, future updates made via the GitHub connection can be committed on request. Local changes must still be committed and pushed; no background autosync is enabled.

## Historical development notes

This cleaned release excludes older phase-by-phase notes, outdated Windows build launchers, and an experiment record. Those are preserved in the **separate** `Realmforge_Legacy_Development_Docs_Archive.zip`, not deleted from the original source snapshot. All original Java files, game resources, audits and tests are retained.

## 1,000-cycle battlefield simulation follow-up

The later November 4 strategic simulation was reviewed **after** this source snapshot was created. Its analysis, implementation-status notes, and tactical screenshots are preserved in [`docs/simulations/2026-11-04_1000_cycles/`](docs/simulations/2026-11-04_1000_cycles/). **This is documentary evidence only:** the simulation-derived gameplay fixes are not verified as applied to this November 3 codebase. Do not treat this package as the most up-to-date patched build without comparing the user's working source.
