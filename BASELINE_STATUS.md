# Realmforge baseline import tracker

**Baseline selected:** `Realmforge_NeoForge_1.21.1_Clean_With_1000_Cycle_Analysis.zip`  
**Minecraft:** 1.21.1 — NeoForge  
**Snapshot code date:** November 3, 2026 territory-and-fortifications preview  
**Analysis date:** November 4, 2026, documented in ZIP and repository  
**Files in local ZIP:** 620  
**Uncompressed total:** 19,660,620 bytes  
**SHA-256 (whole ZIP):** `ea5416f67f51a7fc3a2c309234d7849d83b536682efc8ac4ddc446bd2a99ff1f`

## Import status

**SOURCE IMPORTED — verified November 6, 2026.** The initial source was pushed to the `main` branch in commit [`0966e51`](https://github.com/bradleybogdan-rgb/Realmforge/commit/0966e510f7e8eb2eb2bc3b9ce1ef3c26115924ae). After auditing the complete Git tree against the baseline archive, two small regiment testing stubs inadvertently excluded by a `world/` ignore rule were restored, and the ignore rule was corrected.

The repository now contains the complete imported source inventory: `src/main/java`, `src/main/resources`, `src/audit`, `gradle`, `tools`, `verification`, the full simulation analysis and tactical screenshots. This is a **source baseline**, not yet a verified build.

## Version boundary and validation

The included source predates the 1,000-cycle simulation. Its later findings are **analysis and proposed work, not verified implemented gameplay fixes**. Consult `docs/simulations/2026-11-04_1000_cycles/IMPLEMENTATION_STATUS.md`.

A full NeoForge compilation, Minecraft runtime test, and comparison against any newer local working branch remain outstanding.

## Future changes

Use the GitHub repository as the starting point for future Realmforge revisions. Commit and push updates explicitly; local folders do not automatically sync with GitHub.
