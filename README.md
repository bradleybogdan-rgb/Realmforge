# Realmforge

**Realmforge** (formerly **Banner Claims**) is a Minecraft **1.21.1 / NeoForge** source project for kingdom management, political territories, military regiments, villages and holdings.

This repository's current **strategic development baseline is K3 (November 7, 2026)**, promoted from pinned gameplay source `b6ce325aba8cb4039ba0e3684b1fbc66627ae832`. Five isolated real NeoForge CI runs compiled the tested source and completed 360 strategic cycles apiece. This is a **tested development baseline, not a fully validated binary release**; player/client behavior, save migration and longer regression gates remain open. See [K3 strategic development baseline](docs/STRATEGIC_DEVELOPMENT_BASELINE_K3_2026-11-07.md).

**Current source build:** `1.6.2-lich.5`, including Lycanthrope and Lich. See [build provenance and verification](docs/builds/realmforge-1.6.2-lich.5_binary_reference.md).

> **November 15, 2026 — v25.4 compiled JAR is newer than this source.** A user-provided `1.6.2-dragonborn.18` / v25.4 test JAR contains additional Dragonborn, command-wheel, map and mixin Java classes **not yet recovered into GitHub**. The four Riverstone hold NBT assets on `main` match that JAR exactly, but **building this repository does not reproduce the v25.4 JAR**. Do not rename the resulting source build as v25.4 or replace a tested binary with it without feature and save-migration checks. See [verified v25.4 reconciliation inventory](docs/V254_BINARY_SOURCE_RECONCILIATION_2026-11-15.md) and the [read-only parity gate](tools/audit_v254_source_reconciliation.py).


**Permanent source and reversible update policy:** An update to the "main mod" must include authored Java/assets/tests in GitHub `main`, a dated [change record](docs/change-records/TEMPLATE.md), and a source-backed build; a patched test JAR alone does not satisfy this requirement. See [source-of-truth rules](docs/REALMFORGE_SOURCE_OF_TRUTH.md) and the [v25.4 recovery archive](docs/RECOVERY_ARCHIVES_2026-11-15.md). The recovery archives are historical evidence and are **not yet fully integrated into playable source**.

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

## GitHub source baseline

The original cleaned November 3 source snapshot and historical 1,000-cycle analysis were imported into this private [Realmforge repository](https://github.com/bradleybogdan-rgb/Realmforge) on `main`. On November 7, the tested K3 strategic recovery source became the new development baseline. The **previous `main`** is preserved as [`baseline/realmforge-pre-k3-2026-11-07`](https://github.com/bradleybogdan-rgb/Realmforge/tree/baseline/realmforge-pre-k3-2026-11-07).

See [the current K3 baseline and five-run evidence](docs/STRATEGIC_DEVELOPMENT_BASELINE_K3_2026-11-07.md) for exact source identity, outcomes, and remaining risks. [BASELINE_STATUS.md](BASELINE_STATUS.md) describes the **historical import baseline**, not the latest strategic implementation. Future work still requires explicit commits; no general background auto-sync is enabled.

## Historical development notes

This cleaned release excludes older phase-by-phase notes, outdated Windows build launchers, and an experiment record. Those are preserved in the **separate** `Realmforge_Legacy_Development_Docs_Archive.zip`, not deleted from the original source snapshot. All original Java files, game resources, audits and tests are retained.

## 1,000-cycle battlefield simulation follow-up

The November 4 simulation analysis, implementation-status notes, and tactical screenshots remain preserved in [`docs/simulations/2026-11-04_1000_cycles/`](docs/simulations/2026-11-04_1000_cycles/). They are **historical reference evidence**; later November 7 K3 changes were verified independently using five real headless NeoForge 360-cycle runs. The separate November 5 `1.6.0` compiled-JAR lineage has not been claimed fully equivalent to this source, especially for optional native map/troop UI.
