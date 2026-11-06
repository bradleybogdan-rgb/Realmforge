# Realmforge artifacts located — 2026-11-06

**Status: INVENTORIED LOCALLY. Full binary files are NOT uploaded to GitHub unless a verified release upload is completed.**

This inventory records filenames, byte counts and SHA-256 fingerprints for the 16 project source/build/simulation archives present in the current work environment. Files named `source` are source projects; `build` refers to a compiled mod JAR; `simulation` is an archived simulation. The date in each simulation filename is its recorded filename timestamp, not an independently verified run timestamp.

| Kind | File | Size (MiB) | SHA-256 | Notes |
|---|---|---:|---|---|
| source | `BannerClaims_Phase16_4_Spy_Audit_Compile_Hotfix_Full_Source.zip` | 4.63 | `211120d1474989f47f9c2af4ac12d7a85111035f56b62c3f6f7662f0cef7cef3` | Prior Phase 16.4 full source |
| source | `BannerClaims_Territory_and_Fortifications_Preview_Source.zip` | 4.69 | `bbee7027f4e9ac627a4db534288120865c0da8705e4dcedf715bb5ccc9d2da0f` | November 3 territory and fortifications baseline |
| source | `Realmforge_NeoForge_1.21.1_Full_Source.zip` | 4.64 | `624ca5ae224a90385993dfd87a9ba1d8de154a41b2ebefd86517d28442aa3f20` | Early rebranded full source |
| source | `Realmforge_NeoForge_1.21.1_Clean_GitHub_Source.zip` | 4.54 | `4046a559f6a3193e595cda157db6e9cf949264b3fc9d7f6d586d8c2b3a4f823d` | November 6 clean GitHub source packaging |
| source | `Realmforge_NeoForge_1.21.1_Clean_With_1000_Cycle_Analysis.zip` | 4.83 | `ea5416f67f51a7fc3a2c309234d7849d83b536682efc8ac4ddc446bd2a99ff1f` | Clean source packaged with November 4 simulation analysis |
| source | `Realmforge_GitHub_Baseline_Fresh.zip` | 4.83 | `ea5416f67f51a7fc3a2c309234d7849d83b536682efc8ac4ddc446bd2a99ff1f` | Fresh GitHub baseline export |
| source | `Realmforge_Adaptive_Infrastructure_And_Roster_Parity_Source_2026-11-06.zip` | 4.84 | `122f44a327893e9b9b422d38df996e4e451d4aa10f1486fbf5614c482c830ce3` | Adaptive infrastructure and regiment–garrison roster parity source; paired with 08:16 simulation |
| source | `Realmforge_Strategic_Recovery_Audit_Source_2026-11-06.zip` | 4.86 | `9f8560438d9ed21e591c2d1b46effb6c1e3417ed9e462519126b25028d9fc310` | Strategic recovery and balance audit source |
| source | `Realmforge_Consolidated_Recovery_Source_2026-11-06.zip` | 4.88 | `2e4ebf74f89e72ba5c1dbfd12c8833fe2e3c4be05e398bbdcadc54ccbef2baf0` | Consolidated recovery source; pre hero audit fix |
| source | `Realmforge_Consolidated_Recovery_Hero_Audit_Fix_2026-11-06.zip` | 4.89 | `fd62ff5fc3209f0373b2aea8ad25130d6c4f382266e2ab08a49e57813231676b` | Consolidated recovery hero audit fix; paired with 09:53 simulation |
| source | `Realmforge_1.6.2_Stabilization_Source_2026-11-06.zip` | 4.90 | `8e0cdfc2877648d63b1825a4e86b9b2a382f6f71ac54a609a38fa24dc5175cf3` | 1.6.2 stabilization source; paired with 14:10 simulation |
| build | `bannerclaim-1.6.0-heroes-and-command.2-coherence.jar` | 5.43 | `6cf13c888d22736bea2a1b73ad6698c884c829accf7db23341ccff9e5cabfd2d` | Compiled heroes and command coherence JAR |
| build | `bannerclaim-1.6.0-heroes-and-command.2-recovery.1.jar` | 5.44 | `9b80d66b6bcbe5b7a1272df1f542ecc6de10acb2a7a2ea2781f2825812a3d4e2` | Compiled heroes and command recovery.1 JAR |
| simulation | `2026-11-06_08-16-38_8caa3ebe.rar` | 21.36 | `f58438c2b83ed66e82ec078bdb52b86e7ac26954eb703bb151cca9d2a948b9a5` | 1,000-cycle Adaptive Infrastructure and Roster Parity simulation |
| simulation | `2026-11-06_09-53-55_0a82c485.rar` | 37.04 | `99e53a509f9b80c653a5dd11b5c44ee338d8f388c510b30b13efeb784feb57f8` | 1,000-cycle Consolidated Recovery + Hero Audit Fix simulation |
| simulation | `2026-11-06_14-10-10_98d7cc23.rar` | 36.63 | `86d4b1b0d09702f53122a3f589ec6d914a8effe66928292e6e9eb33a6332f49e` | 1,000-cycle 1.6.2 Stabilization simulation |

## Simulation ↔ source pairing

- `08-16-38` simulation: `Realmforge_Adaptive_Infrastructure_And_Roster_Parity_Source_2026-11-06.zip` (as reported during its analysis).
- `09-53-55` simulation: `Realmforge_Consolidated_Recovery_Hero_Audit_Fix_2026-11-06.zip` (as reported during its analysis).
- `14-10-10` simulation: `Realmforge_1.6.2_Stabilization_Source_2026-11-06.zip` (as reported during its analysis).
- Historical November 4 1,000-cycle `.rar` is referenced in conversations but its original binary archive is **not present** in this manifest.
- The compiled JAR generated from 1.6.2 is also **not present** among currently accessible files; source ZIP exists.

*Source pairing is based on contemporaneous conversation descriptions, not an embedded source checksum in the simulation.*