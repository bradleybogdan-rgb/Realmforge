# Realmforge source archive cleanup — 2026-11-06

**Scope:** Packaging and repository housekeeping only. No Java source, gameplay code, resources, textures, structure templates, Gradle build logic, or audit/test files were removed or modified.

## Findings

- Original Realmforge archive: 650 files, approximately 19.50 MB uncompressed.
- Byte-for-byte duplicate content: 0 duplicate file groups.
- No cached Gradle build directories, IDE metadata directories, log files, compiled class output, or other obvious generated build artifacts were present in the source archive.
- The `gradle/wrapper/gradle-wrapper.jar` file **must be kept**. It is a Gradle bootstrap dependency, not a stale compiled mod JAR.
- The multiple GUI soldier texture resolutions are intentional LOD assets, not redundant duplicates.
- Different culture/tiers of NBT structures were retained; similar names or sizes are not grounds for deleting gameplay assets.

## What was cleaned

- Replaced the long, mixed-version root README (a historical development log) with a concise getting-started README.
- Moved the newest territory-and-fortifications status summary into `docs/CURRENT_SOURCE_STATUS.md`.
- Removed older phase/preview documentation and obsolete build launchers from **this clean ZIP**; they remain in the separately provided legacy documentation archive.
- Removed an old experiment metadata JSON file from this clean ZIP; archived it alongside the historical notes.
- Strengthened `.gitignore` to prevent accidental commits of generated JARs, ZIPs, local output, and transient files while keeping `gradle-wrapper.jar` tracked.

## Removed from clean source (available in the separate legacy archive)

- `BUILD_SOVEREIGN_LEDGER_WINDOWS.bat`
- `BUILD_WEBGUI2_WINDOWS.bat`
- `ECONOMY_FOUNDATION_PREVIEW.md`
- `LOD_SPRITE_QUALITY_README.txt`
- `PERFORMANCE_PROFILER_PHASE1.md`
- `PHASE10_CONSTRUCTION_AND_COUNTERPLAY.md`
- `PHASE11_PROGRESSIVE_HOLD_CONSTRUCTION.md`
- `PHASE12_HOLDING_DISCOVERY_MAP.md`
- `PHASE13_CONSTRUCTION_BADGE.md`
- `PHASE14_ADMIN_CYCLE_CONSTRUCTION_SYNC.md`
- `PHASE15_PLAYER_HOLDING_GARRISON_PARITY.md`
- `PHASE16_1_MILITARY_CONSOLIDATION_GARRISON_PARITY.md`
- `PHASE16_2_GUARDIAN_HOTFIX.md`
- `PHASE16_2_KINGDOM_STABILITY_MILITARY_ECONOMY.md`
- `PHASE16_3_FORMAL_POLITICS_PERSONALITY_INTELLIGENCE.md`
- `PHASE16_4_HOLDING_INFRASTRUCTURE_RELEASE.md`
- `PHASE16_4_NEOFORGE_COMPILE_HOTFIX.md`
- `PHASE16_MOVING_BATTLEFIELDS_DISORGANIZED.md`
- `PHASE2_TEMPORAL_LOD_README.md`
- `PHASE3_1_BENCHMARK_WORKLOAD_VALIDATION.md`
- `PHASE3_BENCHMARK_PROFILER_README.md`
- `PHASE4_REGIMENT_ONLY_NO_VOXY.md`
- `PHASE5_FOV_FAR_GROUP_LOD.md`
- `PHASE6_CACHE_FIRST_BENCHMARK.md`
- `PHASE7_ALL_MOB_SPRITE_LIBRARY.md`
- `PHASE8_BUILD_FIX_README.md`
- `PHASE8_PERSONAL_DEEDS_KINGDOM_TITLES.md`
- `PHASE9_ADMIN_WEB_DISPATCH_FIX.md`
- `PHASE9_CREATIVE_TAB.md`
- `PHASE9_QUICKSTART_WEB_FIX.md`
- `REGIMENT_ANGLE_VOXY_COMPAT_README.txt`
- `REGIMENT_PERSISTENT_LOD_README.md`
- `REMOTE_REGIMENT_LOD_UPDATE.txt`
- `TERRITORY_AND_FORTIFICATIONS_PREVIEW.md`
- `VIRTUAL_LOD_IMPLEMENTATION_NOTES.txt`
- `experiments/faction_warfare/verified_mods.json`
- Original long-form `README.md` (archived as `LEGACY_BANNER_CLAIMS_README.md`).

## Verification and limitations

All game source code and resource files in this clean ZIP are byte-identical to the pre-cleanup Realmforge ZIP. No Java, asset, or structure file was inferred to be unused merely from lack of a direct static reference: resources can be loaded dynamically. **A full NeoForge compile and in-game regression test have not been completed for this cleanup.**
