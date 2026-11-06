# Realmforge baseline import tracker

**Baseline selected:** `Realmforge_NeoForge_1.21.1_Clean_With_1000_Cycle_Analysis.zip`  
**Minecraft:** 1.21.1 — NeoForge  
**Snapshot code date:** November 3, 2026 territory-and-fortifications preview  
**Analysis date:** November 4, 2026, documented in ZIP and repository  
**Files in local ZIP:** 620  
**Uncompressed total:** 19,660,620 bytes  
**SHA-256 (whole ZIP):** `ea5416f67f51a7fc3a2c309234d7849d83b536682efc8ac4ddc446bd2a99ff1f`

## Import status

**PARTIAL / NOT SOURCE-COMPLETE** as of November 6, 2026. The GitHub integration has committed the baseline tracking information and 1,000-cycle analysis text, **not the mod's entire Java/asset tree or bundled tactical screenshots**. A source import is still required. Do not use this repository as a buildable baseline yet.

## Complete the import (Windows)

Download and extract the ZIP linked in the ChatGPT conversation and run from the extracted source root:

```powershell
powershell -ExecutionPolicy Bypass -File .\scripts\upload_to_github.ps1
```

The script requires Git for Windows and an authenticated GitHub session. It clones this private repository, copies all source files, commits and pushes them. It preserves pre-existing repository files not in the ZIP. After a successful push, check for `src/main/java`, `src/main/resources`, and `build.gradle` and update this status to **SOURCE IMPORTED**.

Do not mistake the preserved simulation analysis for verified post-simulation gameplay fixes. Full NeoForge compilation and in-game validation remain unverified.
