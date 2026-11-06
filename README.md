# Realmforge

**Realmforge** is the new name for the Banner Claims Minecraft **1.21.1 / NeoForge** mod.

## Baseline source import — pending

The selected baseline is `Realmforge_NeoForge_1.21.1_Clean_With_1000_Cycle_Analysis.zip` (620 files, ZIP SHA-256 `ea5416f67f51a7fc3a2c309234d7849d83b536682efc8ac4ddc446bd2a99ff1f`).

**This repository does not yet contain the full source tree.** The analysis and version records have been committed, but the connected GitHub interface could not import the entire local ZIP archive and its 106 binary Minecraft structure templates. See [BASELINE_STATUS.md](BASELINE_STATUS.md).

To finish: extract the ZIP from the ChatGPT conversation on Windows with Git installed; then from the extracted project root run:

```powershell
powershell -ExecutionPolicy Bypass -File .\scripts\upload_to_github.ps1
```

That script clones this repository, imports all project files, commits and pushes them to `main`.

## Analysis preserved on GitHub

- [1,000-cycle battlefield deep dive](docs/simulations/2026-11-04_1000_cycles/Battlefield_Deep_Dive_1000_Cycles.md)
- [Findings and implementation status](docs/simulations/2026-11-04_1000_cycles/IMPLEMENTATION_STATUS.md)

The source is the November 3, 2026 territory-and-fortifications preview; the simulation was analyzed afterward. **The suggested simulation fixes have not been verified as implemented.**

The visible mod name is **Realmforge**, but the internal NeoForge mod ID remains `bannerclaim` to protect saved-game compatibility. A full build/in-game check has not been verified after the rename.
